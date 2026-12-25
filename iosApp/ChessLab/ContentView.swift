import ChessLabShared
import SwiftUI
import UIKit
import UniformTypeIdentifiers

struct ContentView: View {
  var body: some View {
    SharedComposeHost()
      .ignoresSafeArea(.all)
      .onOpenURL { url in
        let accessed = url.startAccessingSecurityScopedResource()
        defer {
          if accessed { url.stopAccessingSecurityScopedResource() }
        }
        guard let text = try? String(contentsOf: url, encoding: .utf8) else { return }
        MainViewControllerKt.importExternalPgn(rawPgn: text)
      }
  }
}

private struct SharedComposeHost: UIViewControllerRepresentable {
  func makeUIViewController(context: Context) -> UIViewController {
    MainViewControllerKt.createChessLabViewController(host: SwiftIosHostBridge.shared)
  }

  func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

/// Real native iOS implementation of [IosHostBridge] connecting the shared Compose UI /
/// :chess-domain framework to static Stockfish 17.1 NNUE, Application Support storage,
/// UserDefaults, os.Logger, UIKit haptics, document picker, and share sheet.
final class SwiftIosHostBridge: NSObject, IosHostBridge, UIDocumentPickerDelegate {
  static let shared = SwiftIosHostBridge()

  private var pendingPgnCallback: ((String?) -> Void)?

  private override init() {
    super.init()
  }

  // MARK: - Engine

  func engineInit() -> Bool {
    IosStockfishEngine.ensureInitializedBlocking()
  }

  func engineNewGame() {
    IosStockfishEngine.newGameBlocking()
  }

  func engineStop() {
    IosStockfishEngine.stopNonBlocking()
  }

  func engineSearchBlocking(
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
    IosStockfishEngine.searchRawBlocking(
      fen: fen,
      depth: depth,
      nodes: nodes,
      movetimeMs: movetimeMs,
      multiPv: multiPv,
      limitStrength: limitStrength,
      uciElo: uciElo,
      skillLevel: skillLevel,
      searchMoves: searchMoves,
      clearHash: clearHash
    )
  }

  func engineInitSlot(slot: Int32) -> Bool {
    IosStockfishEngine.ensureInitializedBlocking(slot: slot)
  }

  func engineNewGameSlot(slot: Int32) {
    IosStockfishEngine.newGameBlocking(slot: slot)
  }

  func engineStopSlot(slot: Int32) {
    IosStockfishEngine.stopNonBlocking(slot: slot)
  }

  func engineCloseSlot(slot: Int32) {
    IosStockfishEngine.closeSlotBlocking(slot: slot)
  }

  func engineSearchSlotBlocking(
    slot: Int32,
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
    IosStockfishEngine.searchRawBlocking(
      slot: slot,
      fen: fen,
      depth: depth,
      nodes: nodes,
      movetimeMs: movetimeMs,
      multiPv: multiPv,
      limitStrength: limitStrength,
      uciElo: uciElo,
      skillLevel: skillLevel,
      searchMoves: searchMoves,
      clearHash: clearHash
    )
  }

  // MARK: - Persistent Text Store

  func readText(relativePath: String) -> String? {
    IosStorage.shared.readText(relativePath: relativePath)
  }

  func writeText(relativePath: String, content: String) {
    do {
      try IosStorage.shared.writeText(relativePath: relativePath, content: content)
    } catch {
      IosPlatformLogger.shared.logError(
        tag: "IosStorage",
        message: "writeText failed for \(relativePath)",
        error: error
      )
    }
  }

  func deleteFile(relativePath: String) -> Bool {
    IosStorage.shared.delete(relativePath: relativePath)
  }

  func listRelativePaths(directory: String, fileExtension: String) -> [String] {
    IosStorage.shared.listRelativePaths(directory: directory, extension: fileExtension)
  }

  // MARK: - Preferences

  func getPreferenceString(key: String) -> String? {
    IosStorage.shared.getPreferenceString(key: key)
  }

  func putPreferenceString(key: String, value: String) {
    IosStorage.shared.putPreferenceString(key: key, value: value)
  }

  // MARK: - Logging

  func logError(tag: String, message: String, detail: String?) {
    let combined = detail.map { "\($0)" }.flatMap { $0.isEmpty ? nil : "\(message)\n\($0)" } ?? message
    IosPlatformLogger.shared.logError(tag: tag, message: combined)
  }

  func readFailureLogs() -> String {
    IosPlatformLogger.shared.readLogs()
  }

  func clearFailureLogs() {
    IosPlatformLogger.shared.clearLogs()
  }

  func countFailureLogEntries(rawText: String) -> Int32 {
    Int32(IosPlatformLogger.shared.countEntries(rawText))
  }

  // MARK: - Haptics

  func playHaptic(cueName: String, enabled: Bool) {
    DispatchQueue.main.async {
      IosHaptics.shared.play(cueName: cueName, enabled: enabled)
    }
  }

  func playTapHaptic() {
    DispatchQueue.main.async {
      IosHaptics.shared.playTap()
    }
  }

  func playTickHaptic() {
    DispatchQueue.main.async {
      IosHaptics.shared.playTick()
    }
  }

  // MARK: - Share Sheet & PGN Picker

  func shareText(subject: String, text: String) {
    DispatchQueue.main.async {
      guard let presenter = Self.topViewController() else { return }
      let activity = UIActivityViewController(activityItems: [text], applicationActivities: nil)
      activity.setValue(subject, forKey: "subject")
      if let popover = activity.popoverPresentationController {
        popover.sourceView = presenter.view
        popover.sourceRect = CGRect(
          x: presenter.view.bounds.midX,
          y: presenter.view.bounds.midY,
          width: 0,
          height: 0
        )
        popover.permittedArrowDirections = []
      }
      presenter.present(activity, animated: true)
    }
  }

  func pickPgnFile(onResult: @escaping (String?) -> Void) {
    DispatchQueue.main.async {
      guard let presenter = Self.topViewController() else {
        onResult(nil)
        return
      }
      self.pendingPgnCallback = onResult
      let pgnType = UTType(filenameExtension: "pgn") ?? .plainText
      let picker = UIDocumentPickerViewController(
        forOpeningContentTypes: [pgnType, .plainText],
        asCopy: true
      )
      picker.delegate = self
      picker.allowsMultipleSelection = false
      presenter.present(picker, animated: true)
    }
  }

  func documentPicker(_ controller: UIDocumentPickerViewController, didPickDocumentsAt urls: [URL]) {
    let cb = pendingPgnCallback
    pendingPgnCallback = nil
    guard let url = urls.first else {
      cb?(nil)
      return
    }
    let text = try? String(contentsOf: url, encoding: .utf8)
    cb?(text)
  }

  func documentPickerWasCancelled(_ controller: UIDocumentPickerViewController) {
    let cb = pendingPgnCallback
    pendingPgnCallback = nil
    cb?(nil)
  }

  private static func topViewController() -> UIViewController? {
    let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
    let root = scenes.first(where: { $0.activationState == .foregroundActive })?.windows.first(where: \.isKeyWindow)?.rootViewController
      ?? scenes.first?.windows.first?.rootViewController
    var current = root
    while let presented = current?.presentedViewController {
      current = presented
    }
    return current
  }
}
