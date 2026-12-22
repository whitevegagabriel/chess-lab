import UIKit

enum IosChessHaptic: String, CaseIterable {
  case pickup = "PICKUP"
  case move = "MOVE"
  case capture = "CAPTURE"
  case castle = "CASTLE"
  case check = "CHECK"
  case checkmate = "CHECKMATE"
  case gameEnd = "GAME_END"
  case step = "STEP"
  case illegal = "ILLEGAL"
  case notableGood = "NOTABLE_GOOD"
  case notableWarn = "NOTABLE_WARN"
}

/// Real UIKit feedback engine for iPhone matching all 11 shared ChessHaptic cues.
@MainActor
final class IosHaptics {
  static let shared = IosHaptics()

  private let selectionGenerator = UISelectionFeedbackGenerator()
  private let lightImpact = UIImpactFeedbackGenerator(style: .light)
  private let mediumImpact = UIImpactFeedbackGenerator(style: .medium)
  private let rigidImpact = UIImpactFeedbackGenerator(style: .rigid)
  private let notificationGenerator = UINotificationFeedbackGenerator()

  private init() {}

  func playTap() {
    lightImpact.prepare()
    lightImpact.impactOccurred(intensity: 0.55)
  }

  func playTick() {
    selectionGenerator.prepare()
    selectionGenerator.selectionChanged()
  }

  func play(cueName: String, enabled: Bool) {
    guard enabled, let cue = IosChessHaptic(rawValue: cueName) else { return }
    play(cue, enabled: true)
  }

  func play(_ type: IosChessHaptic, enabled: Bool = IosStorage.shared.hapticsEnabled) {
    guard enabled else { return }
    switch type {
    case .pickup:
      lightImpact.prepare()
      lightImpact.impactOccurred(intensity: 0.45)
    case .step:
      selectionGenerator.prepare()
      selectionGenerator.selectionChanged()
    case .move:
      lightImpact.prepare()
      lightImpact.impactOccurred(intensity: 0.72)
    case .capture, .castle:
      mediumImpact.prepare()
      mediumImpact.impactOccurred(intensity: 0.92)
    case .check:
      rigidImpact.prepare()
      rigidImpact.impactOccurred(intensity: 1.0)
    case .checkmate, .gameEnd, .notableGood:
      notificationGenerator.prepare()
      notificationGenerator.notificationOccurred(.success)
    case .illegal:
      notificationGenerator.prepare()
      notificationGenerator.notificationOccurred(.error)
    case .notableWarn:
      notificationGenerator.prepare()
      notificationGenerator.notificationOccurred(.warning)
    }
  }
}
