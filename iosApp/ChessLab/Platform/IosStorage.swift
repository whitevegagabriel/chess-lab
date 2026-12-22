import Foundation

/// Persistent text/JSON storage under iOS Application Support (`NSFileManager`) plus
/// `UserDefaults` preferences, fulfilling the iOS `PlatformTextStore` and preference contracts.
final class IosStorage: @unchecked Sendable {
  static let shared = IosStorage()

  static var appSupportDirectory: URL {
    let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
      ?? FileManager.default.temporaryDirectory
    let dir = base.appendingPathComponent("ChessLab", isDirectory: true)
    try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
    return dir
  }

  private let defaults = UserDefaults.standard
  private let ioQueue = DispatchQueue(label: "com.aistudio.chess.knightlab.storage")

  private init() {}

  // MARK: - PlatformTextStore

  private func resolveURL(relativePath: String) -> URL {
    let cleaned = relativePath.trimmingCharacters(in: CharacterSet(charactersIn: "/"))
    let url = Self.appSupportDirectory.appendingPathComponent(cleaned)
    try? FileManager.default.createDirectory(
      at: url.deletingLastPathComponent(),
      withIntermediateDirectories: true
    )
    return url
  }

  func readText(relativePath: String) -> String? {
    ioQueue.sync {
      let url = resolveURL(relativePath: relativePath)
      return try? String(contentsOf: url, encoding: .utf8)
    }
  }

  func writeText(relativePath: String, content: String) throws {
    try ioQueue.sync {
      let url = resolveURL(relativePath: relativePath)
      try content.write(to: url, atomically: true, encoding: .utf8)
    }
  }

  @discardableResult
  func delete(relativePath: String) -> Bool {
    ioQueue.sync {
      let url = resolveURL(relativePath: relativePath)
      guard FileManager.default.fileExists(atPath: url.path) else { return false }
      return (try? FileManager.default.removeItem(at: url)) != nil
    }
  }

  // MARK: - Saved PGN Library & Directory Listing

  func listRelativePaths(directory: String, extension ext: String) -> [String] {
    ioQueue.sync {
      let cleanedDir = directory.trimmingCharacters(in: CharacterSet(charactersIn: "/"))
      let dirURL = Self.appSupportDirectory.appendingPathComponent(cleanedDir, isDirectory: true)
      guard let urls = try? FileManager.default.contentsOfDirectory(
        at: dirURL,
        includingPropertiesForKeys: [.isRegularFileKey],
        options: .skipsHiddenFiles
      ) else {
        return []
      }
      let targetExt = ext.lowercased()
      return urls
        .filter { url in
          let isFile = (try? url.resourceValues(forKeys: [.isRegularFileKey]).isRegularFile) ?? true
          return isFile && url.pathExtension.lowercased() == targetExt
        }
        .map { "\(cleanedDir)/\($0.lastPathComponent)" }
        .sorted()
    }
  }

  func savePgn(name: String, content: String) throws {
    let safeName = name
      .replacingOccurrences(of: "/", with: "_")
      .replacingOccurrences(of: "\\", with: "_")
    let fileName = safeName.lowercased().hasSuffix(".pgn") ? safeName : "\(safeName).pgn"
    try writeText(relativePath: "saved_games/\(fileName)", content: content)
  }

  func listSavedPgns() -> [URL] {
    ioQueue.sync {
      let gamesDir = Self.appSupportDirectory.appendingPathComponent("saved_games", isDirectory: true)
      guard let urls = try? FileManager.default.contentsOfDirectory(
        at: gamesDir,
        includingPropertiesForKeys: [.contentModificationDateKey],
        options: .skipsHiddenFiles
      ) else {
        return []
      }
      return urls
        .filter { $0.pathExtension.lowercased() == "pgn" }
        .sorted { $0.lastPathComponent < $1.lastPathComponent }
    }
  }

  // MARK: - Preferences (UserDefaults)

  func getPreferenceString(key: String) -> String? {
    defaults.string(forKey: key)
  }

  func putPreferenceString(key: String, value: String) {
    defaults.set(value, forKey: key)
  }

  var hapticsEnabled: Bool {
    get { defaults.object(forKey: "haptics_enabled") as? Bool ?? true }
    set { defaults.set(newValue, forKey: "haptics_enabled") }
  }

  var showBestLines: Bool {
    get { defaults.object(forKey: "show_best_lines") as? Bool ?? true }
    set { defaults.set(newValue, forKey: "show_best_lines") }
  }

  var showMoveRatings: Bool {
    get { defaults.object(forKey: "show_move_ratings") as? Bool ?? true }
    set { defaults.set(newValue, forKey: "show_move_ratings") }
  }

  var ratingScale: String {
    get { defaults.string(forKey: "rating_scale") ?? "CHESS_COM" }
    set { defaults.set(newValue, forKey: "rating_scale") }
  }

  var selectedBotBaseElo: Int {
    get { defaults.object(forKey: "bot_base_elo") as? Int ?? 1200 }
    set { defaults.set(newValue, forKey: "bot_base_elo") }
  }
}
