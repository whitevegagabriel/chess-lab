import CryptoKit
import Foundation

private enum IosStockfishError: LocalizedError {
  case missingNnueAsset(String)
  case nnueChecksumMismatch(filename: String, expected: String, actual: String)

  var errorDescription: String? {
    switch self {
    case .missingNnueAsset(let name):
      return "Missing bundled NNUE network: \(name)."
    case .nnueChecksumMismatch(let filename, let expected, let actual):
      return "NNUE checksum mismatch for \(filename) (expected \(expected.prefix(12))..., got \(actual.prefix(12))...)."
    }
  }
}

/// Synchronous C/C++ bridge for the in-process static Stockfish 17.1 dual-net NNUE library
/// consumed by the shared KMP `IosChessEngine` / `BaseNativeStockfishEngine` via `IosHostBridge`.
enum IosStockfishEngine {
  private static let requiredNnues: [(name: String, sha256: String)] = [
    ("nn-1c0000000000.nnue", "1c0000000000a67d629999d932d0c373f7450ce43cd12d0562868f4eaf9ae2ad"),
    ("nn-37f18f62d772.nnue", "37f18f62d772f3107e1d6aaca3898c130c3c86f2ab63e6555fbbca20635a899d"),
  ]

  private static let syncInitLock = NSLock()
  private static var syncInitialized = false

  static func ensureInitializedBlocking() -> Bool {
    syncInitLock.lock()
    defer { syncInitLock.unlock() }
    if syncInitialized { return true }

    do {
      let targetDir = IosStorage.appSupportDirectory.appendingPathComponent("nnue", isDirectory: true)
      try FileManager.default.createDirectory(at: targetDir, withIntermediateDirectories: true)

      for entry in requiredNnues {
        let destURL = targetDir.appendingPathComponent(entry.name)
        let needsCopy: Bool
        if FileManager.default.fileExists(atPath: destURL.path) {
          needsCopy = (try? sha256Hex(of: destURL)) != entry.sha256
        } else {
          needsCopy = true
        }
        if needsCopy {
          let baseName = (entry.name as NSString).deletingPathExtension
          let ext = (entry.name as NSString).pathExtension
          guard let bundledURL = Bundle.main.url(forResource: baseName, withExtension: ext)
            ?? Bundle.main.url(forResource: baseName, withExtension: ext, subdirectory: "nnue")
          else {
            throw IosStockfishError.missingNnueAsset(entry.name)
          }
          try? FileManager.default.removeItem(at: destURL)
          try FileManager.default.copyItem(at: bundledURL, to: destURL)
        }
        let actual = try sha256Hex(of: destURL)
        if actual != entry.sha256 {
          throw IosStockfishError.nnueChecksumMismatch(
            filename: entry.name,
            expected: entry.sha256,
            actual: actual
          )
        }
      }

      let ok = targetDir.path.withCString { knightlab_sf_init($0) }
      if !ok {
        IosPlatformLogger.shared.logError(
          tag: "IosStockfish",
          message: "knightlab_sf_init returned false for \(targetDir.path)"
        )
        return false
      }
      syncInitialized = true
      return true
    } catch {
      IosPlatformLogger.shared.logError(
        tag: "IosStockfish",
        message: "Failed preparing dual-net NNUE files for iOS",
        error: error
      )
      return false
    }
  }

  static func newGameBlocking() {
    syncInitLock.lock()
    let ready = syncInitialized
    syncInitLock.unlock()
    if ready {
      knightlab_sf_new_game()
    }
  }

  static func stopNonBlocking() {
    knightlab_sf_stop()
  }

  static func searchRawBlocking(
    fen: String,
    depth: Int32,
    nodes: Int64,
    movetimeMs: Int32,
    multiPv: Int32,
    limitStrength: Bool,
    uciElo: Int32,
    skillLevel: Int32,
    searchMoves: String?,
    clearHash: Bool
  ) -> String {
    let rawPtr: UnsafeMutablePointer<CChar>? = fen.withCString { fenPtr in
      if let searchMoves, !searchMoves.isEmpty {
        return searchMoves.withCString { movesPtr in
          knightlab_sf_search(
            fenPtr, depth, nodes, movetimeMs, multiPv,
            limitStrength, uciElo, skillLevel, movesPtr, clearHash
          )
        }
      } else {
        return knightlab_sf_search(
          fenPtr, depth, nodes, movetimeMs, multiPv,
          limitStrength, uciElo, skillLevel, nil, clearHash
        )
      }
    }
    guard let rawPtr else { return "" }
    defer { knightlab_sf_free_string(rawPtr) }
    return String(cString: rawPtr)
  }

  private static func sha256Hex(of url: URL) throws -> String {
    let handle = try FileHandle(forReadingFrom: url)
    defer { try? handle.close() }
    var hasher = SHA256()
    while true {
      let chunk = try handle.read(upToCount: 1_048_576) ?? Data()
      if chunk.isEmpty { break }
      hasher.update(data: chunk)
    }
    return hasher.finalize().map { String(format: "%02x", $0) }.joined()
  }
}
