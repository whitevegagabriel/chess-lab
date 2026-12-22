import Foundation
import OSLog

/// Structured diagnostic logger for iOS backed by Apple os.Logger and a persistent
/// failure log file under Application Support (matching Android AppErrorLogger and
/// Desktop DesktopPlatformUi formats).
final class IosPlatformLogger: @unchecked Sendable {
  static let shared = IosPlatformLogger()

  private let logger = Logger(subsystem: "com.aistudio.chess.knightlab.qzxvrm", category: "ChessLab")
  private let queue = DispatchQueue(label: "com.aistudio.chess.knightlab.logger")
  private let maxLogBytes = 512_000
  private let retainedBytes = 256_000
  private let timestampFormatter: DateFormatter = {
    let f = DateFormatter()
    f.locale = Locale(identifier: "en_US_POSIX")
    f.dateFormat = "yyyy-MM-dd HH:mm:ss.SSS"
    return f
  }()

  private var logURL: URL {
    let dir = IosStorage.appSupportDirectory
    return dir.appendingPathComponent("failure_logs.txt")
  }

  private init() {}

  func logError(tag: String, message: String, error: Error? = nil) {
    let detail = error.map { "\n\($0.localizedDescription)" } ?? ""
    logger.error("[\(tag, privacy: .public)] \(message, privacy: .public)\(detail, privacy: .public)")

    queue.sync {
      let ts = timestampFormatter.string(from: Date())
      let entry = "=== \(ts) [\(tag)] ===\n\(message)\(detail)\n\n"
      guard let data = entry.data(using: .utf8) else { return }

      let url = logURL
      if let attrs = try? FileManager.default.attributesOfItem(atPath: url.path),
         let size = attrs[.size] as? Int,
         size > maxLogBytes,
         let existing = try? Data(contentsOf: url) {
        let trimmed = existing.suffix(retainedBytes)
        var next = Data(trimmed)
        next.append(data)
        try? next.write(to: url, options: .atomic)
      } else if FileManager.default.fileExists(atPath: url.path),
                let handle = try? FileHandle(forWritingTo: url) {
        defer { try? handle.close() }
        handle.seekToEndOfFile()
        handle.write(data)
      } else {
        try? data.write(to: url, options: .atomic)
      }
    }
  }

  func readLogs() -> String {
    queue.sync {
      (try? String(contentsOf: logURL, encoding: .utf8)) ?? ""
    }
  }

  func clearLogs() {
    queue.sync {
      try? "".write(to: logURL, atomically: true, encoding: .utf8)
    }
  }

  func countEntries(_ rawText: String? = nil) -> Int {
    let text = rawText ?? readLogs()
    if text.isEmpty { return 0 }
    return text
      .split(separator: "\n")
      .filter { $0.hasPrefix("=== ") && $0.hasSuffix(" ===") }
      .count
  }
}
