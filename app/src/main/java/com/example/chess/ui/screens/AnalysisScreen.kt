package com.example.chess.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.chess.model.AnalyzedMove
import com.example.chess.model.MoveQuality
import com.example.chess.model.MoveRecord
import com.example.chess.ui.components.BoardArrow
import com.example.chess.ui.components.ChessBoardView
import com.example.chess.ui.components.EvaluationGraph
import com.example.chess.ui.components.MoveHistoryStrip
import com.example.chess.ui.components.UiPiece
import com.example.ui.theme.EvalBestGreen
import com.example.ui.theme.EvalBlunderRed
import com.example.ui.theme.EvalInaccuracyBlue
import com.example.ui.theme.EvalMistakeOrange
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LichessBg
import com.example.ui.theme.LichessGold
import com.example.ui.theme.LichessGreen
import com.example.ui.theme.LichessGreenBright
import com.example.ui.theme.LichessOutline
import com.example.ui.theme.LichessSurface
import com.example.ui.theme.LichessSurfaceElevated
import com.example.ui.theme.LichessTextMuted
import com.example.ui.theme.LichessTextPrimary
import com.example.ui.theme.LichessTextSecondary
import java.util.Locale
import kotlin.math.abs

data class AnalysisUiState(
  val gameId: String = "",
  val title: String = "Game Analysis",
  val resultSummary: String = "",
  val moves: List<MoveRecord> = emptyList(),
  val analyzedMoves: List<AnalyzedMove> = emptyList(),
  val isAnalyzing: Boolean = false,
  val progressCompleted: Int = 0,
  val progressTotal: Int = 1,
  val selectedPly: Int = 0,
  val refutationStep: Int = 0,
  val flipped: Boolean = false,
  val displayPieces: Map<Int, UiPiece> = emptyMap(),
  val lastMoveFrom: Int? = null,
  val lastMoveTo: Int? = null,
  val checkSquare: Int? = null,
  val arrows: List<BoardArrow> = emptyList(),
)

@Composable
fun AnalysisScreen(
  state: AnalysisUiState,
  onNavigateBack: () -> Unit,
  onFlipBoard: () -> Unit,
  onSelectPly: (Int) -> Unit,
  onPrevBlunder: () -> Unit,
  onNextBlunder: () -> Unit,
  onPlayRefutationStep: () -> Unit,
  onResetRefutation: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onNavigateBack)

  val selectedAnalyzed = state.analyzedMoves.firstOrNull { it.ply == state.selectedPly }
  val blunderOrMistakePlies = state.analyzedMoves.filter {
    it.quality == MoveQuality.BLUNDER || it.quality == MoveQuality.MISTAKE
  }.map { it.ply }
  val hasPrevBlunder = blunderOrMistakePlies.any { it < state.selectedPly }
  val hasNextBlunder = blunderOrMistakePlies.any { it > state.selectedPly }

  val evalText = selectedAnalyzed?.let { formatEvalCp(it.evalAfterWhiteCp) }
    ?: state.analyzedMoves.firstOrNull()?.let { formatEvalCp(it.evalBeforeWhiteCp) }
    ?: "0.0"

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(LichessBg)
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 600.dp)
        .fillMaxSize(),
    ) {
      // Top Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onNavigateBack,
          modifier = Modifier.testTag("analysis_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = "Back",
            tint = LichessTextPrimary,
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = state.title,
            style = MaterialTheme.typography.titleMedium,
            color = LichessTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = state.resultSummary,
            style = MaterialTheme.typography.bodyMedium,
            color = LichessGold,
          )
        }
        Surface(
          color = LichessSurfaceElevated,
          shape = RoundedCornerShape(8.dp),
        ) {
          Text(
            text = evalText,
            style = MaterialTheme.typography.titleMedium.copy(
              fontFamily = JetBrainsMonoFamily,
              fontWeight = FontWeight.Bold,
            ),
            color = LichessTextPrimary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }
        IconButton(
          onClick = onFlipBoard,
          modifier = Modifier.testTag("analysis_flip_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.SwapVert,
            contentDescription = "Flip Board",
            tint = LichessTextSecondary,
          )
        }
      }

      if (state.isAnalyzing) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          val fraction = (state.progressCompleted.toFloat() / state.progressTotal.coerceAtLeast(1)).coerceIn(0f, 1f)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Analyzing game offline...",
              style = MaterialTheme.typography.labelMedium,
              color = LichessGold,
            )
            Text(
              text = "${(fraction * 100).toInt()}%",
              style = MaterialTheme.typography.labelMedium,
              color = LichessTextSecondary,
            )
          }
          LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
              .fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(3.dp)),
            color = LichessGreenBright,
            trackColor = LichessSurfaceElevated,
          )
        }
      }

      Column(
        modifier = Modifier
          .weight(1f)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // SAN Move Strip with quality badges
        MoveHistoryStrip(
          moves = state.moves,
          selectedPly = state.selectedPly,
          qualitiesByPly = state.analyzedMoves.associate { it.ply to it.quality },
          onSelectPly = onSelectPly,
        )

        // Chessboard with Red (Blunder) + Green (Best) + Amber (Refutation) Arrows
        ChessBoardView(
          pieces = state.displayPieces,
          flipped = state.flipped,
          selectedSquare = null,
          legalTargets = emptySet(),
          lastMoveFrom = state.lastMoveFrom,
          lastMoveTo = state.lastMoveTo,
          checkSquare = state.checkSquare,
          arrows = state.arrows,
          interactive = false,
        )

        // Step & Blunder Navigation Bar
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(LichessSurface)
            .border(1.dp, LichessOutline.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = { onSelectPly(0) },
              enabled = state.selectedPly > 0,
              modifier = Modifier.testTag("analysis_first_ply"),
            ) {
              Icon(
                Icons.Outlined.SkipPrevious,
                contentDescription = "Start",
                tint = if (state.selectedPly > 0) LichessTextPrimary else LichessTextMuted.copy(alpha = 0.4f),
              )
            }
            IconButton(
              onClick = { onSelectPly((state.selectedPly - 1).coerceAtLeast(0)) },
              enabled = state.selectedPly > 0,
              modifier = Modifier.testTag("analysis_prev_ply"),
            ) {
              Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                contentDescription = "Previous Move",
                tint = if (state.selectedPly > 0) LichessTextPrimary else LichessTextMuted.copy(alpha = 0.4f),
              )
            }
            IconButton(
              onClick = { onSelectPly((state.selectedPly + 1).coerceAtMost(state.moves.size)) },
              enabled = state.selectedPly < state.moves.size,
              modifier = Modifier.testTag("analysis_next_ply"),
            ) {
              Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = "Next Move",
                tint = if (state.selectedPly < state.moves.size) LichessTextPrimary else LichessTextMuted.copy(alpha = 0.4f),
              )
            }
            IconButton(
              onClick = { onSelectPly(state.moves.size) },
              enabled = state.selectedPly < state.moves.size,
              modifier = Modifier.testTag("analysis_last_ply"),
            ) {
              Icon(
                Icons.Outlined.SkipNext,
                contentDescription = "End",
                tint = if (state.selectedPly < state.moves.size) LichessTextPrimary else LichessTextMuted.copy(alpha = 0.4f),
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = onPrevBlunder,
              enabled = hasPrevBlunder,
              shape = RoundedCornerShape(8.dp),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
              modifier = Modifier
                .weight(1f)
                .testTag("prev_blunder_button"),
            ) {
              Icon(Icons.Outlined.FastRewind, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "Prev Blunder",
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false,
              )
            }
            OutlinedButton(
              onClick = onNextBlunder,
              enabled = hasNextBlunder,
              shape = RoundedCornerShape(8.dp),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
              modifier = Modifier
                .weight(1f)
                .testTag("next_blunder_button"),
            ) {
              Text(
                text = "Next Blunder",
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false,
              )
              Spacer(modifier = Modifier.width(6.dp))
              Icon(Icons.Outlined.FastForward, contentDescription = null, modifier = Modifier.size(16.dp))
            }
          }
        }

        // Plain-English "Why" Explainer & Play Refutation Card
        if (selectedAnalyzed != null) {
          AnalysisExplainerCard(
            move = selectedAnalyzed,
            refutationStep = state.refutationStep,
            onPlayRefutationStep = onPlayRefutationStep,
            onResetRefutation = onResetRefutation,
          )
        } else {
          Surface(
            color = LichessSurface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, LichessOutline.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
          ) {
            Text(
              text = if (state.isAnalyzing) {
                "Running engine evaluation over every ply..."
              } else {
                "Starting position. Tap any move, marker on the advantage chart, or Next ?? to inspect blunders."
              },
              style = MaterialTheme.typography.bodyMedium,
              color = LichessTextSecondary,
              modifier = Modifier.padding(14.dp),
            )
          }
        }

        // Clickable Advantage Chart
        EvaluationGraph(
          analyzedMoves = state.analyzedMoves,
          selectedPly = state.selectedPly,
          onSelectPly = onSelectPly,
        )

        Spacer(modifier = Modifier.height(8.dp))
      }
    }
  }
}

@Composable
private fun AnalysisExplainerCard(
  move: AnalyzedMove,
  refutationStep: Int,
  onPlayRefutationStep: () -> Unit,
  onResetRefutation: () -> Unit,
) {
  val qualityColor = when (move.quality) {
    MoveQuality.BLUNDER -> EvalBlunderRed
    MoveQuality.MISTAKE -> EvalMistakeOrange
    MoveQuality.INACCURACY -> EvalInaccuracyBlue
    MoveQuality.BEST -> EvalBestGreen
    MoveQuality.GOOD -> LichessTextSecondary
  }
  val moveNum = (move.ply + 1) / 2
  val movePrefix = if (move.isWhiteMove) "$moveNum. " else "$moveNum... "
  val hasRefutation = move.refutationPvUci.isNotEmpty() &&
    (move.quality == MoveQuality.BLUNDER || move.quality == MoveQuality.MISTAKE || move.quality == MoveQuality.INACCURACY)

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(LichessSurface)
      .border(1.dp, qualityColor.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
      .padding(14.dp)
      .testTag("analysis_explainer_card"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "$movePrefix${move.san}${move.quality.symbol}",
          style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
          color = LichessTextPrimary,
        )
        Surface(
          color = qualityColor.copy(alpha = 0.18f),
          shape = RoundedCornerShape(6.dp),
        ) {
          Text(
            text = buildString {
              append(move.quality.label)
              if (move.category != null) {
                append(" • ")
                append(move.category.label)
              }
            },
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = qualityColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      Text(
        text = "${formatEvalCp(move.evalBeforeWhiteCp)} → ${formatEvalCp(move.evalAfterWhiteCp)}",
        style = MaterialTheme.typography.labelMedium,
        color = LichessTextSecondary,
      )
    }

    Text(
      text = move.explanation,
      style = MaterialTheme.typography.bodyLarge,
      color = LichessTextPrimary,
    )

    if (move.bestMoveSan != null && move.quality != MoveQuality.BEST && move.quality != MoveQuality.GOOD) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Surface(
          color = EvalBestGreen.copy(alpha = 0.18f),
          shape = RoundedCornerShape(6.dp),
        ) {
          Text(
            text = "Best: ${move.bestMoveSan}",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = LichessGreenBright,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
        if (move.bestPvSan.size > 1) {
          Text(
            text = move.bestPvSan.joinToString(" "),
            style = MaterialTheme.typography.labelSmall,
            color = LichessTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    if (hasRefutation) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (move.refutationPvSan.isNotEmpty()) {
          Text(
            text = "Refutation: ${move.refutationPvSan.joinToString(" ")}",
            style = MaterialTheme.typography.labelMedium,
            color = LichessGold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val atEnd = refutationStep >= move.refutationPvUci.size
          Button(
            onClick = if (atEnd) onResetRefutation else onPlayRefutationStep,
            colors = ButtonDefaults.buttonColors(
              containerColor = if (atEnd) LichessSurfaceElevated else LichessGreen,
              contentColor = Color.White,
            ),
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier.testTag("play_refutation_button"),
          ) {
            Icon(
              imageVector = if (atEnd) Icons.Outlined.Replay else Icons.Outlined.PlayArrow,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = when {
                refutationStep == 0 -> "Play Refutation"
                atEnd -> "Reset Line"
                else -> "Next PV ($refutationStep/${move.refutationPvUci.size})"
              },
              style = MaterialTheme.typography.labelLarge,
              maxLines = 1,
              softWrap = false,
            )
          }

          if (refutationStep > 0 && !atEnd) {
            OutlinedButton(
              onClick = onResetRefutation,
              shape = RoundedCornerShape(8.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
              modifier = Modifier.testTag("reset_refutation_button"),
            ) {
              Text(
                text = "Reset",
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false,
              )
            }
          }
        }
      }
    }
  }
}

private fun formatEvalCp(cp: Int): String {
  if (abs(cp) >= 9000) {
    val plies = (10000 - abs(cp)).coerceAtLeast(1)
    val moves = (plies + 1) / 2
    return if (cp > 0) "+M$moves" else "-M$moves"
  }
  val pawns = cp / 100.0
  return if (cp >= 0) {
    String.format(Locale.US, "+%.1f", pawns)
  } else {
    String.format(Locale.US, "%.1f", pawns)
  }
}
