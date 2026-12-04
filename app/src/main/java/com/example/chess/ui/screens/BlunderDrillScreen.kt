package com.example.chess.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.chess.engine.BlunderDrillManager
import com.example.chess.engine.DrillAttemptGrade
import com.example.chess.engine.DrillQueueAction
import com.example.chess.model.BlunderCategory
import com.example.chess.model.BlunderDrillCard
import com.example.chess.model.BotDifficulty
import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.DesignLanguage
import com.example.chess.model.DrillCardProgress
import com.example.chess.model.MoveRecord
import com.example.chess.model.RatingScale
import com.example.chess.ui.components.BoardArrow
import com.example.chess.ui.components.ChessBoardView
import com.example.chess.ui.components.ChessPieceIcon
import com.example.chess.ui.components.KnightLabBackdrop
import com.example.chess.ui.components.PieceColor
import com.example.chess.ui.components.PieceType
import com.example.chess.ui.components.ThemedLcdWell
import com.example.chess.ui.components.ThemedPanel
import com.example.chess.ui.components.ThemedPrimaryButton
import com.example.chess.ui.components.UiPiece
import com.example.chess.ui.components.themedChipShape
import com.example.chess.ui.components.themedControlShape
import com.example.chess.ui.components.themedPanelShape
import com.example.ui.theme.KnightLabTheme
import com.example.ui.theme.contrastInkOn

enum class DrillCardPhase {
  ATTEMPTING,
  EVALUATING,
  RESOLVED_PASS,
  RESOLVED_HINT,
  RESOLVED_FAIL,
}

data class BlunderDrillUiState(
  val scopedGameId: String? = null,
  val scopedTitle: String? = null,
  val queue: List<BlunderDrillCard> = emptyList(),
  val initialQueueCount: Int = 0,
  val completedCleanCount: Int = 0,
  val hintSolvedCount: Int = 0,
  val failedCount: Int = 0,
  val skippedCount: Int = 0,
  val totalMasteredInDeck: Int = 0,
  val totalCardsInDeck: Int = 0,
  val nextDueAtMillis: Long? = null,
  val currentProgress: DrillCardProgress? = null,
  val phase: DrillCardPhase = DrillCardPhase.ATTEMPTING,
  val hintTier: Int = 0,
  val usedHintOnCurrentCard: Boolean = false,
  val hasPassedCurrentCard: Boolean = false,
  val lastGrade: DrillAttemptGrade? = null,
  val pendingQueueAction: DrillQueueAction? = null,
  val opponentBotLevel: BotDifficulty = BotDifficultyCatalog.defaultLevel,
  val isOpponentEloFromGame: Boolean = false,
  val isAttemptPositionTerminal: Boolean = false,
  val isPlayingOutWithBot: Boolean = false,
  val isBotThinking: Boolean = false,
  val playOutBaseFen: String? = null,
  val playOutStatusNote: String? = null,
  val sandboxMoves: List<MoveRecord> = emptyList(),
  val flipped: Boolean = false,
  val displayPieces: Map<Int, UiPiece> = emptyMap(),
  val selectedSquare: Int? = null,
  val legalTargets: Set<Int> = emptySet(),
  val lastMoveFrom: Int? = null,
  val lastMoveTo: Int? = null,
  val checkSquare: Int? = null,
  val arrows: List<BoardArrow> = emptyList(),
  val pendingPromotion: PendingPromotion? = null,
) {
  val currentCard: BlunderDrillCard?
    get() = queue.firstOrNull()

  val isSessionComplete: Boolean
    get() = queue.isEmpty()

  val canRevealHint: Boolean
    get() = phase == DrillCardPhase.ATTEMPTING && hintTier < 2

  val isResolved: Boolean
    get() = phase == DrillCardPhase.RESOLVED_PASS ||
      phase == DrillCardPhase.RESOLVED_HINT ||
      phase == DrillCardPhase.RESOLVED_FAIL
}

@Composable
fun BlunderDrillScreen(
  state: BlunderDrillUiState,
  ratingScale: RatingScale = RatingScale.CHESS_COM,
  onNavigateBack: () -> Unit,
  onFlipBoard: () -> Unit,
  onSquareTap: (Int) -> Unit,
  onDragMove: (Int, Int) -> Unit,
  onChoosePromotion: (PieceType) -> Unit,
  onCancelPromotion: () -> Unit,
  onRevealHint: () -> Unit,
  onSkipCard: () -> Unit,
  onRetryCard: () -> Unit = {},
  onStartOpponentPlayOut: () -> Unit = {},
  onStopOpponentPlayOut: () -> Unit = {},
  onUndoSandboxMove: () -> Unit = {},
  onNextCard: () -> Unit,
  onResetSandbox: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onNavigateBack)
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val currentCard = state.currentCard

  KnightLabBackdrop(
    modifier = modifier
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars),
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 600.dp)
        .fillMaxSize()
        .align(Alignment.TopCenter),
    ) {
      // Top Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onNavigateBack,
          modifier = Modifier.testTag("drill_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = "Back",
            tint = style.textPrimary,
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = state.scopedTitle ?: "Blunder Drill",
            style = MaterialTheme.typography.titleMedium,
            color = style.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          val subtitle = when {
            state.isSessionComplete -> "Session complete"
            state.queue.size == 1 -> "1 card left in stack"
            else -> "${state.queue.size} cards left • ${state.completedCleanCount} clean"
          }
          Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = style.textSecondary,
            maxLines = 1,
          )
        }
        if (currentCard != null) {
          ThemedLcdWell(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
            val streak = state.currentProgress?.cleanStreak ?: 0
            Text(
              text = "${streak.coerceAtMost(DrillCardProgress.MASTERY_STREAK_TARGET)}/${DrillCardProgress.MASTERY_STREAK_TARGET}",
              style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFamily = style.monoFontFamily,
                fontFeatureSettings = "tnum",
              ),
              color = style.lcdText,
              modifier = Modifier.testTag("drill_card_streak"),
            )
          }
          IconButton(
            onClick = onFlipBoard,
            modifier = Modifier.testTag("drill_flip_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.SwapVert,
              contentDescription = "Flip Board",
              tint = style.textSecondary,
            )
          }
        }
      }

      val progressFraction = if (state.initialQueueCount > 0) {
        (state.completedCleanCount.toFloat() / state.initialQueueCount.toFloat()).coerceIn(0f, 1f)
      } else {
        1f
      }
      LinearProgressIndicator(
        progress = { progressFraction },
        modifier = Modifier
          .fillMaxWidth()
          .height(3.dp),
        color = style.accentSecondary,
        trackColor = style.surfaceRecessed,
      )

      if (currentCard == null) {
        DrillSessionCompleteView(
          state = state,
          onNavigateBack = onNavigateBack,
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        )
      } else {
        BoxWithConstraints(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        ) {
          val availWidth = maxWidth
          val availHeight = maxHeight
          val showPlayOutCtaInFooter = state.isResolved &&
            !state.isPlayingOutWithBot &&
            !state.isAttemptPositionTerminal
          val footerHeightReserve = if (showPlayOutCtaInFooter) 114.dp else 56.dp
          val verticalOverhead = 32.dp
          val boardSize = minOf(
            (availWidth - 24.dp).coerceAtLeast(180.dp),
            (availHeight - footerHeightReserve - verticalOverhead) * 0.62f,
            430.dp,
          ).coerceAtLeast(180.dp)
          val cardMaxHeight = (availHeight - boardSize - footerHeightReserve - verticalOverhead)
            .coerceAtLeast(96.dp)

          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            // Stacked situation card header
            StackedScenarioCard(
              card = currentCard,
              state = state,
              ratingScale = ratingScale,
              onStopOpponentPlayOut = onStopOpponentPlayOut,
              onUndoSandboxMove = onUndoSandboxMove,
              onResetSandbox = onResetSandbox,
              modifier = Modifier.heightIn(max = cardMaxHeight),
            )

            // Interactive board at fenBefore / attempt outcome / play-out sandbox
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(boardSize),
              contentAlignment = Alignment.Center,
            ) {
              val isBoardInteractive = state.phase != DrillCardPhase.EVALUATING &&
                !state.isBotThinking &&
                !(state.phase == DrillCardPhase.RESOLVED_FAIL && !state.isPlayingOutWithBot)

              ChessBoardView(
                pieces = state.displayPieces,
                flipped = state.flipped,
                selectedSquare = state.selectedSquare,
                legalTargets = state.legalTargets,
                lastMoveFrom = state.lastMoveFrom,
                lastMoveTo = state.lastMoveTo,
                checkSquare = state.checkSquare,
                arrows = state.arrows,
                interactive = isBoardInteractive,
                isCheckmate = state.checkSquare != null && (
                  state.playOutStatusNote?.contains("Checkmate", ignoreCase = true) == true ||
                    state.sandboxMoves.lastOrNull()?.san?.endsWith("#") == true
                  ),
                onSquareTap = onSquareTap,
                onDragMove = onDragMove,
                modifier = Modifier.fillMaxSize(),
              )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Bottom action controls
            DrillActionFooter(
              state = state,
              ratingScale = ratingScale,
              isM3 = isM3,
              onRevealHint = onRevealHint,
              onSkipCard = onSkipCard,
              onRetryCard = onRetryCard,
              onStartOpponentPlayOut = onStartOpponentPlayOut,
              onNextCard = onNextCard,
            )
          }
        }
      }
    }
  }

  val promo = state.pendingPromotion
  if (promo != null) {
    val tileShape = themedControlShape(style, isM3)
    AlertDialog(
      onDismissRequest = onCancelPromotion,
      containerColor = style.dialogSurface,
      shape = themedPanelShape(style),
      title = {
        Text(
          text = "Promote Pawn",
          style = MaterialTheme.typography.titleLarge,
          color = style.textPrimary,
        )
      },
      text = {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
          listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT).forEach { type ->
            Box(
              modifier = Modifier
                .size(60.dp)
                .clip(tileShape)
                .background(style.surfaceElevated)
                .border(1.dp, style.outline, tileShape)
                .clickable { onChoosePromotion(type) }
                .testTag("drill_promote_${type.name.lowercase()}"),
              contentAlignment = Alignment.Center,
            ) {
              ChessPieceIcon(
                piece = UiPiece(type, promo.color),
                modifier = Modifier.size(46.dp),
              )
            }
          }
        }
      },
      confirmButton = {},
      dismissButton = {
        TextButton(onClick = onCancelPromotion) {
          Text("Cancel", color = style.textSecondary)
        }
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StackedScenarioCard(
  card: BlunderDrillCard,
  state: BlunderDrillUiState,
  ratingScale: RatingScale,
  onStopOpponentPlayOut: () -> Unit,
  onUndoSandboxMove: () -> Unit,
  onResetSandbox: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val isWizard = style.language == DesignLanguage.WIZARD_CHESS
  val chipShape = themedChipShape(style, isM3)
  val peekShape = themedPanelShape(style)
  val botLabel = "${state.opponentBotLevel.tierTitle} (${ratingScale.formatRating(state.opponentBotLevel.baseRating)})"

  val borderTint = when {
    state.isPlayingOutWithBot -> style.accentPrimary.copy(alpha = 0.75f)
    state.phase == DrillCardPhase.RESOLVED_PASS -> style.evalBest.copy(alpha = 0.75f)
    state.phase == DrillCardPhase.RESOLVED_HINT -> style.evalMistake.copy(alpha = 0.75f)
    state.phase == DrillCardPhase.RESOLVED_FAIL -> style.evalBlunder.copy(alpha = 0.75f)
    else -> null
  }

  Box(modifier = modifier.fillMaxWidth()) {
    // Subtle stacked-card deck backing layer when more cards await in the stack
    if (state.queue.size > 1) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp)
          .padding(top = 6.dp)
          .height(22.dp)
          .align(Alignment.BottomCenter)
          .clip(peekShape)
          .background(style.surfaceRecessed)
          .border(0.75.dp, if (isWizard) style.accentPrimary.copy(alpha = 0.4f) else style.hairline, peekShape),
      )
    }

    ThemedPanel(
      elevated = state.isResolved,
      borderColor = borderTint,
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = if (state.queue.size > 1) 5.dp else 0.dp)
        .testTag("drill_scenario_card"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(12.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        // Header chips row
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Surface(
            color = style.surfaceRecessed,
            shape = chipShape,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
              ChessPieceIcon(
                piece = UiPiece(
                  PieceType.KING,
                  if (card.isWhiteToMove) PieceColor.WHITE else PieceColor.BLACK,
                ),
                modifier = Modifier.size(13.dp),
              )
              Text(
                text = if (card.isWhiteToMove) "White to move" else "Black to move",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = style.textPrimary,
              )
            }
          }

          val severityColor = if (card.quality.name == "BLUNDER") style.evalBlunder else style.evalMistake
          Surface(
            color = severityColor.copy(alpha = 0.16f),
            shape = chipShape,
          ) {
            Text(
              text = card.gameContextLabel,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
              color = severityColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }

          if (state.hasPassedCurrentCard && state.phase != DrillCardPhase.RESOLVED_PASS) {
            Surface(
              color = style.evalBest.copy(alpha = 0.16f),
              shape = chipShape,
              modifier = Modifier.testTag("drill_pass_locked_badge"),
            ) {
              Text(
                text = "First pass saved",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = style.evalBest,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
          }

          if (state.usedHintOnCurrentCard && !state.isResolved && !state.hasPassedCurrentCard) {
            Surface(
              color = style.evalMistake.copy(alpha = 0.18f),
              shape = chipShape,
              modifier = Modifier.testTag("drill_hint_no_pass_badge"),
            ) {
              Text(
                text = "Hint used • No pass",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = style.evalMistake,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
          }
        }

        AnimatedContent(
          targetState = Triple(state.phase, state.hintTier, state.isPlayingOutWithBot),
          transitionSpec = { fadeIn() togetherWith fadeOut() },
          label = "drillCardBody",
        ) { (phase, hintTier, isPlayingOutWithBot) ->
          val grade = state.lastGrade
          when {
            isPlayingOutWithBot && grade != null -> {
              val hasUserSandboxMove = state.sandboxMoves.any { it.isWhiteMove == card.isWhiteToMove }
              val baseMoveText = "${card.moveNumber}${if (card.isWhiteToMove) "." else "..."} ${grade.playedSan}"
              val continuationText = state.sandboxMoves.joinToString(" ") { it.san }
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.SmartToy,
                    contentDescription = null,
                    tint = style.accentPrimary,
                    modifier = Modifier.size(17.dp),
                  )
                  Text(
                    text = "Playing out vs $botLabel",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = style.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                      .weight(1f)
                      .testTag("drill_playout_header"),
                  )
                  if (state.isOpponentEloFromGame) {
                    Surface(
                      color = style.accentPrimary.copy(alpha = 0.14f),
                      shape = chipShape,
                    ) {
                      Text(
                        text = "Same rating",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = style.accentPrimary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                      )
                    }
                  }
                }

                if (state.isBotThinking) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(14.dp),
                      strokeWidth = 2.dp,
                      color = style.accentPrimary,
                    )
                    Text(
                      text = "Opponent calculating...",
                      style = MaterialTheme.typography.bodySmall,
                      color = style.textSecondary,
                    )
                  }
                } else if (state.playOutStatusNote != null) {
                  Text(
                    text = state.playOutStatusNote,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = style.accentPrimary,
                    modifier = Modifier.testTag("drill_playout_status"),
                  )
                }

                Text(
                  text = if (continuationText.isNotEmpty()) {
                    "Line: $baseMoveText $continuationText"
                  } else {
                    "Starting after $baseMoveText"
                  },
                  style = MaterialTheme.typography.labelSmall.copy(fontFamily = style.monoFontFamily),
                  color = style.textSecondary,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  PlayOutMiniChip(
                    label = "Undo",
                    icon = Icons.AutoMirrored.Outlined.Undo,
                    enabled = !state.isBotThinking && hasUserSandboxMove,
                    onClick = onUndoSandboxMove,
                    chipShape = chipShape,
                    modifier = Modifier.testTag("drill_playout_undo_button"),
                  )
                  PlayOutMiniChip(
                    label = "Restart",
                    icon = Icons.Outlined.Replay,
                    enabled = !state.isBotThinking && state.sandboxMoves.isNotEmpty(),
                    onClick = onResetSandbox,
                    chipShape = chipShape,
                    modifier = Modifier.testTag("drill_reset_sandbox_button"),
                  )
                  Spacer(modifier = Modifier.weight(1f))
                  PlayOutMiniChip(
                    label = "Summary",
                    icon = Icons.Outlined.Close,
                    enabled = true,
                    onClick = onStopOpponentPlayOut,
                    chipShape = chipShape,
                    modifier = Modifier.testTag("drill_stop_playout_button"),
                  )
                }

                Text(
                  text = "Ephemeral scenario — moves here do not add blunders to your stack.",
                  style = MaterialTheme.typography.labelSmall,
                  color = style.textMuted,
                )
              }
            }

            phase == DrillCardPhase.ATTEMPTING -> {
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val promptText = when {
                  card.opponentLastMoveSan != null ->
                    "Opponent played ${card.opponentLastMoveSan}. Avoid your ${card.quality.label.lowercase()} — find a sound move."
                  else ->
                    "Avoid your ${card.quality.label.lowercase()} — play a sound move."
                }
                Text(
                  text = promptText,
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                  color = style.textPrimary,
                )
                if (hintTier >= 1) {
                  val categoryHint = hintPromptForCategory(card.category)
                  val pieceSq = card.bestMoveUci.take(2)
                  val hintLine = if (hintTier >= 2) {
                    "$categoryHint Look at the piece on $pieceSq."
                  } else {
                    categoryHint
                  }
                  Text(
                    text = hintLine,
                    style = MaterialTheme.typography.labelMedium,
                    color = style.evalMistake,
                    modifier = Modifier.testTag("drill_hint_text"),
                  )
                }
              }
            }

            phase == DrillCardPhase.EVALUATING -> {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 4.dp),
              ) {
                CircularProgressIndicator(
                  modifier = Modifier.size(16.dp),
                  strokeWidth = 2.dp,
                  color = style.accentPrimary,
                )
                Text(
                  text = "Checking your move...",
                  style = MaterialTheme.typography.bodyMedium,
                  color = style.textSecondary,
                )
              }
            }

            phase == DrillCardPhase.RESOLVED_PASS ||
              phase == DrillCardPhase.RESOLVED_HINT ||
              phase == DrillCardPhase.RESOLVED_FAIL -> {
              val statusColor = when (phase) {
                DrillCardPhase.RESOLVED_PASS -> style.evalBest
                DrillCardPhase.RESOLVED_HINT -> style.evalMistake
                else -> style.evalBlunder
              }
              val statusIcon = when (phase) {
                DrillCardPhase.RESOLVED_PASS -> Icons.Outlined.CheckCircle
                DrillCardPhase.RESOLVED_HINT -> Icons.Outlined.Lightbulb
                else -> Icons.Outlined.ErrorOutline
              }
              Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = grade?.feedbackHeadline ?: "",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = statusColor,
                    modifier = Modifier
                      .weight(1f)
                      .testTag("drill_feedback_headline"),
                  )
                  if (state.sandboxMoves.isNotEmpty()) {
                    Text(
                      text = "Reset board",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      color = style.accentPrimary,
                      modifier = Modifier
                        .clip(chipShape)
                        .clickable(onClick = onResetSandbox)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("drill_reset_sandbox_button"),
                    )
                  }
                }
                if (grade != null) {
                  Text(
                    text = grade.feedbackDetail,
                    style = MaterialTheme.typography.bodySmall,
                    color = style.textPrimary,
                  )
                }
                Row(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "In game: ${card.playerMovedSan}${card.quality.symbol}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = style.monoFontFamily),
                    color = style.evalBlunder,
                  )
                  Text(
                    text = "•",
                    style = MaterialTheme.typography.labelSmall,
                    color = style.textMuted,
                  )
                  Text(
                    text = "Best: ${card.bestMoveSan}",
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontFamily = style.monoFontFamily,
                      fontWeight = FontWeight.Bold,
                    ),
                    color = style.evalBest,
                  )
                  if (phase == DrillCardPhase.RESOLVED_PASS && state.currentProgress != null) {
                    val streak = state.currentProgress.cleanStreak
                    val reviewTag = when {
                      state.currentProgress.isMastered -> "Mastered"
                      streak == 1 -> "Next: 1d"
                      else -> "Next: 3d"
                    }
                    Text(
                      text = "• $reviewTag",
                      style = MaterialTheme.typography.labelSmall,
                      color = style.textSecondary,
                    )
                  }
                }

                if (state.sandboxMoves.isNotEmpty()) {
                  Text(
                    text = "Try-out line (${state.sandboxMoves.size} moves) — does not add to stack",
                    style = MaterialTheme.typography.labelSmall,
                    color = style.textMuted,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PlayOutMiniChip(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  enabled: Boolean,
  onClick: () -> Unit,
  chipShape: androidx.compose.ui.graphics.Shape,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  Surface(
    color = style.surfaceRecessed,
    shape = chipShape,
    modifier = modifier
      .clip(chipShape)
      .border(0.75.dp, if (enabled) style.outline else style.hairline, chipShape)
      .clickable(enabled = enabled, onClick = onClick),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (enabled) style.textPrimary else style.textMuted.copy(alpha = 0.5f),
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
        color = if (enabled) style.textPrimary else style.textMuted.copy(alpha = 0.5f),
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun DrillActionFooter(
  state: BlunderDrillUiState,
  ratingScale: RatingScale,
  isM3: Boolean,
  onRevealHint: () -> Unit,
  onSkipCard: () -> Unit,
  onRetryCard: () -> Unit,
  onStartOpponentPlayOut: () -> Unit,
  onNextCard: () -> Unit,
) {
  val style = KnightLabTheme.style
  val buttonShape = themedControlShape(style, isM3)

  if (state.isResolved) {
    val ctaColor = when (state.phase) {
      DrillCardPhase.RESOLVED_PASS -> style.accentSecondary
      DrillCardPhase.RESOLVED_HINT -> style.accentPrimary
      else -> style.accentPrimary
    }
    val ctaInk = contrastInkOn(ctaColor)
    val willComplete = state.pendingQueueAction == DrillQueueAction.CLEAN_PASS && state.queue.size <= 1
    val canStartPlayOut = !state.isPlayingOutWithBot && !state.isAttemptPositionTerminal
    val botRatingText = ratingScale.formatRating(state.opponentBotLevel.baseRating)
    val playOutLabel = if (state.phase == DrillCardPhase.RESOLVED_FAIL) {
      "Keep playing vs ${state.opponentBotLevel.tierTitle} ($botRatingText)"
    } else {
      "Play out vs ${state.opponentBotLevel.tierTitle} ($botRatingText)"
    }

    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (canStartPlayOut) {
        if (isM3) {
          FilledTonalButton(
            onClick = onStartOpponentPlayOut,
            shape = buttonShape,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("drill_play_out_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.SmartToy,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = playOutLabel,
              style = MaterialTheme.typography.labelLarge,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        } else {
          OutlinedButton(
            onClick = onStartOpponentPlayOut,
            shape = buttonShape,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = style.accentPrimary),
            border = BorderStroke(1.dp, style.accentPrimary.copy(alpha = 0.72f)),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("drill_play_out_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.SmartToy,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = playOutLabel,
              style = MaterialTheme.typography.labelLarge,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      val showRetry = state.phase == DrillCardPhase.RESOLVED_FAIL ||
        state.phase == DrillCardPhase.RESOLVED_PASS ||
        state.hasPassedCurrentCard
      val nextLabel = when {
        state.phase == DrillCardPhase.RESOLVED_FAIL && !state.hasPassedCurrentCard -> "Next Card"
        willComplete -> "Finish Session"
        else -> "Next Card"
      }

      if (showRetry) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (isM3) {
            FilledTonalButton(
              onClick = onRetryCard,
              shape = buttonShape,
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("drill_retry_button"),
            ) {
              Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Retry", style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
          } else {
            OutlinedButton(
              onClick = onRetryCard,
              shape = buttonShape,
              colors = ButtonDefaults.outlinedButtonColors(contentColor = style.textPrimary),
              border = BorderStroke(1.dp, style.outline),
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("drill_retry_button"),
            ) {
              Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Retry", style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
          }

          ThemedPrimaryButton(
            onClick = onNextCard,
            accentColor = ctaColor,
            modifier = Modifier
              .weight(1f)
              .testTag("drill_next_button"),
          ) {
            Text(
              text = nextLabel,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = ctaInk,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
              contentDescription = null,
              tint = ctaInk,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      } else {
        ThemedPrimaryButton(
          onClick = onNextCard,
          accentColor = ctaColor,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("drill_next_button"),
        ) {
          Text(
            text = nextLabel,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = ctaInk,
          )
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
            contentDescription = null,
            tint = ctaInk,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  } else {
    val isEvaluating = state.phase == DrillCardPhase.EVALUATING
    val leftActionOnClick = if (state.hasPassedCurrentCard) onNextCard else onSkipCard
    val leftActionLabel = if (state.hasPassedCurrentCard) "Next Card" else "Skip for now"
    val leftActionIcon = if (state.hasPassedCurrentCard) {
      Icons.AutoMirrored.Outlined.ArrowForward
    } else {
      Icons.Outlined.SkipNext
    }
    val leftActionTag = if (state.hasPassedCurrentCard) "drill_next_button" else "drill_skip_button"

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (isM3) {
        FilledTonalButton(
          onClick = leftActionOnClick,
          enabled = !isEvaluating,
          shape = buttonShape,
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag(leftActionTag),
        ) {
          Icon(leftActionIcon, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(leftActionLabel, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }

        val hintLabel = when (state.hintTier) {
          0 -> "Hint"
          1 -> "Show Piece"
          else -> "Hint Used"
        }
        FilledTonalButton(
          onClick = onRevealHint,
          enabled = !isEvaluating && state.canRevealHint,
          shape = buttonShape,
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("drill_hint_button"),
        ) {
          Icon(Icons.Outlined.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(hintLabel, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
      } else {
        OutlinedButton(
          onClick = leftActionOnClick,
          enabled = !isEvaluating,
          shape = buttonShape,
          colors = ButtonDefaults.outlinedButtonColors(contentColor = style.textPrimary),
          border = BorderStroke(1.dp, style.outline),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag(leftActionTag),
        ) {
          Icon(leftActionIcon, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(leftActionLabel, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }

        val hintLabel = when (state.hintTier) {
          0 -> "Hint"
          1 -> "Show Piece"
          else -> "Hint Used"
        }
        OutlinedButton(
          onClick = onRevealHint,
          enabled = !isEvaluating && state.canRevealHint,
          shape = buttonShape,
          colors = ButtonDefaults.outlinedButtonColors(
            contentColor = style.evalMistake,
            disabledContentColor = style.textMuted.copy(alpha = 0.5f),
          ),
          border = BorderStroke(1.dp, if (state.canRevealHint) style.evalMistake else style.hairline),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("drill_hint_button"),
        ) {
          Icon(Icons.Outlined.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(hintLabel, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
      }
    }
  }
}

@Composable
private fun DrillSessionCompleteView(
  state: BlunderDrillUiState,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val hasAttemptedAnything =
    state.completedCleanCount > 0 || state.hintSolvedCount > 0 || state.failedCount > 0 || state.skippedCount > 0
  val nextReviewWait = state.nextDueAtMillis?.let {
    BlunderDrillManager.formatRemainingTime(it, System.currentTimeMillis())
  }

  Column(
    modifier = modifier
      .padding(16.dp)
      .verticalScroll(rememberScrollState()),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    ThemedPanel(
      elevated = true,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("drill_complete_card"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.School,
          contentDescription = null,
          tint = style.accentPrimary,
          modifier = Modifier.size(38.dp),
        )
        Text(
          text = when {
            state.totalCardsInDeck == 0 -> "No blunder cards yet"
            hasAttemptedAnything -> "Drill session complete"
            else -> "All caught up!"
          },
          style = MaterialTheme.typography.headlineSmall,
          color = style.textPrimary,
          textAlign = TextAlign.Center,
        )
        Text(
          text = when {
            state.totalCardsInDeck == 0 ->
              "Analyze any finished or imported game to build your blunder review stack."
            state.totalMasteredInDeck >= state.totalCardsInDeck ->
              "All ${state.totalCardsInDeck} situations mastered."
            nextReviewWait != null ->
              "Cleared for now (${state.totalMasteredInDeck}/${state.totalCardsInDeck} mastered). Next review returns in $nextReviewWait."
            hasAttemptedAnything ->
              "Mastered ${state.totalMasteredInDeck} of ${state.totalCardsInDeck} situations."
            else ->
              "No cards are due right now (${state.totalMasteredInDeck}/${state.totalCardsInDeck} mastered)."
          },
          style = MaterialTheme.typography.bodyMedium,
          color = style.textSecondary,
          textAlign = TextAlign.Center,
        )

        if (hasAttemptedAnything) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            DrillStatChip(
              label = "Clean Pass",
              value = state.completedCleanCount.toString(),
              accent = style.evalBest,
              modifier = Modifier.weight(1f),
            )
            DrillStatChip(
              label = "With Hint",
              value = state.hintSolvedCount.toString(),
              accent = style.evalMistake,
              modifier = Modifier.weight(1f),
            )
            DrillStatChip(
              label = "Retries",
              value = state.failedCount.toString(),
              accent = style.evalBlunder,
              modifier = Modifier.weight(1f),
            )
          }
        }

        if (isM3) {
          FilledTonalButton(
            onClick = onNavigateBack,
            shape = CircleShape,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("drill_finish_back_button"),
          ) {
            Text("Back", style = MaterialTheme.typography.labelLarge)
          }
        } else {
          OutlinedButton(
            onClick = onNavigateBack,
            shape = themedControlShape(style, isM3 = false),
            border = BorderStroke(1.dp, style.outline),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("drill_finish_back_button"),
          ) {
            Text("Back", style = MaterialTheme.typography.labelLarge, color = style.textPrimary)
          }
        }
      }
    }
  }
}

@Composable
private fun DrillStatChip(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val chipShape = themedControlShape(style, isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE)
  Column(
    modifier = modifier
      .clip(chipShape)
      .background(style.surfaceRecessed)
      .then(
        if (style.language == DesignLanguage.WIZARD_CHESS) {
          Modifier.border(0.75.dp, style.outline.copy(alpha = 0.65f), chipShape)
        } else {
          Modifier
        },
      )
      .padding(vertical = 8.dp, horizontal = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium.copy(
        fontWeight = FontWeight.Bold,
        fontFamily = style.monoFontFamily,
      ),
      color = accent,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = style.textSecondary,
      maxLines = 1,
    )
  }
}

private fun hintPromptForCategory(category: BlunderCategory?): String = when (category) {
  BlunderCategory.HUNG_PIECE -> "Hint: Check undefended pieces before moving."
  BlunderCategory.BAD_TRADE -> "Hint: Count attackers and defenders carefully."
  BlunderCategory.FORK_OR_PIN -> "Hint: Watch out for forks or pins on your key pieces."
  BlunderCategory.MATE_OR_KING_SAFETY -> "Hint: Guard your king safety first."
  BlunderCategory.MISSED_TACTIC -> "Hint: Look for a sharp forcing move."
  BlunderCategory.POSITIONAL, null -> "Hint: Find a solid, safe continuation."
}
