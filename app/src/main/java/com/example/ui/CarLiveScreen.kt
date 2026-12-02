package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ai.ChallengeUiState
import com.example.ai.PitCoachViewModel
import com.example.ai.PitDebriefUiState
import com.example.game.CarLiveHapticEvent
import com.example.game.CarLiveUiState
import com.example.game.CarLiveViewModel
import com.example.game.GamePhase

@Composable
fun CarLiveScreen(modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val gameViewModel: CarLiveViewModel = viewModel(factory = CarLiveViewModel.factory(context))
  val pitCoachViewModel: PitCoachViewModel = viewModel()

  val uiState by gameViewModel.uiState.collectAsStateWithLifecycle()
  val debriefState by pitCoachViewModel.debriefState.collectAsStateWithLifecycle()
  val challengeState by pitCoachViewModel.challengeState.collectAsStateWithLifecycle()
  val chatState by pitCoachViewModel.chatState.collectAsStateWithLifecycle()

  var showPitRadio by rememberSaveable { mutableStateOf(false) }

  val hapticFeedback = LocalHapticFeedback.current
  val focusRequester = remember { FocusRequester() }

  LaunchedEffect(uiState.phase) {
    if (uiState.phase == GamePhase.RUNNING) {
      var lastNanos = 0L
      while (true) {
        withFrameNanos { frameNanos ->
          if (lastNanos != 0L) {
            val deltaSeconds = (frameNanos - lastNanos) / 1_000_000_000f
            gameViewModel.onFrame(deltaSeconds)
          }
          lastNanos = frameNanos
        }
      }
    }
  }

  LaunchedEffect(gameViewModel) {
    gameViewModel.hapticEvents.collect { event ->
      when (event) {
        CarLiveHapticEvent.LaneShift,
        CarLiveHapticEvent.Start ->
          hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        CarLiveHapticEvent.Crash ->
          hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
      }
    }
  }

  LaunchedEffect(Unit) { focusRequester.requestFocus() }

  val startOrRestartWithAiReset: () -> Unit = {
    pitCoachViewModel.clearDebrief()
    gameViewModel.startOrRestartGame()
  }

  val openPitRadio: () -> Unit = {
    gameViewModel.pauseGame()
    showPitRadio = true
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors =
              listOf(
                MaterialTheme.colorScheme.background,
                MaterialTheme.colorScheme.surface,
                MaterialTheme.colorScheme.background,
              )
          )
        )
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .focusRequester(focusRequester)
        .focusable()
        .onPreviewKeyEvent { keyEvent ->
          if (keyEvent.type == KeyEventType.KeyDown && !showPitRadio) {
            when (keyEvent.key) {
              Key.DirectionLeft,
              Key.A -> {
                gameViewModel.moveLeft()
                true
              }
              Key.DirectionRight,
              Key.D -> {
                gameViewModel.moveRight()
                true
              }
              Key.Enter,
              Key.Spacebar -> {
                when (uiState.phase) {
                  GamePhase.PAUSED -> {
                    gameViewModel.resumeGame()
                    true
                  }
                  GamePhase.READY,
                  GamePhase.GAME_OVER -> {
                    startOrRestartWithAiReset()
                    true
                  }
                  GamePhase.RUNNING -> false
                }
              }
              else -> false
            }
          } else {
            false
          }
        }
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val isWideLayout = maxWidth >= 600.dp && maxWidth > maxHeight
      if (isWideLayout) {
        WideCarLiveLayout(
          uiState = uiState,
          debriefState = debriefState,
          challengeState = challengeState,
          onSteerLeft = gameViewModel::moveLeft,
          onSteerRight = gameViewModel::moveRight,
          onStartOrRestart = startOrRestartWithAiReset,
          onResume = gameViewModel::resumeGame,
          onToggleHaptics = gameViewModel::toggleHaptics,
          onOpenPitRadio = openPitRadio,
          onRequestDebrief = {
            pitCoachViewModel.requestPostRunDebrief(
              score = uiState.score,
              bestScore = uiState.bestScore,
              speedMultiplier = uiState.speedMultiplier,
              crashLane = uiState.playerLane,
              isNewBest = uiState.isNewBest,
            )
          },
        )
      } else {
        PortraitCarLiveLayout(
          uiState = uiState,
          debriefState = debriefState,
          challengeState = challengeState,
          onSteerLeft = gameViewModel::moveLeft,
          onSteerRight = gameViewModel::moveRight,
          onStartOrRestart = startOrRestartWithAiReset,
          onResume = gameViewModel::resumeGame,
          onToggleHaptics = gameViewModel::toggleHaptics,
          onOpenPitRadio = openPitRadio,
          onRequestDebrief = {
            pitCoachViewModel.requestPostRunDebrief(
              score = uiState.score,
              bestScore = uiState.bestScore,
              speedMultiplier = uiState.speedMultiplier,
              crashLane = uiState.playerLane,
              isNewBest = uiState.isNewBest,
            )
          },
        )
      }
    }

    if (showPitRadio) {
      PitRadioSheet(
        challengeState = challengeState,
        chatState = chatState,
        currentScore = uiState.score,
        bestScore = uiState.bestScore,
        speedMultiplier = uiState.speedMultiplier,
        onGenerateChallenge = { pitCoachViewModel.generateDailyChallenge(uiState.bestScore) },
        onSendMessage = { message ->
          pitCoachViewModel.sendPitRadioMessage(
            userMessage = message,
            currentScore = uiState.score,
            bestScore = uiState.bestScore,
            speedMultiplier = uiState.speedMultiplier,
          )
        },
        onDismiss = { showPitRadio = false },
      )
    }
  }
}

@Composable
private fun PortraitCarLiveLayout(
  uiState: CarLiveUiState,
  debriefState: PitDebriefUiState,
  challengeState: ChallengeUiState,
  onSteerLeft: () -> Unit,
  onSteerRight: () -> Unit,
  onStartOrRestart: () -> Unit,
  onResume: () -> Unit,
  onToggleHaptics: () -> Unit,
  onOpenPitRadio: () -> Unit,
  onRequestDebrief: () -> Unit,
) {
  Column(
    modifier =
      Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp).navigationBarsPadding(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    ArcadeHeaderBar(
      uiState = uiState,
      challengeState = challengeState,
      onToggleHaptics = onToggleHaptics,
      onOpenPitRadio = onOpenPitRadio,
      modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
    )

    Spacer(modifier = Modifier.height(10.dp))

    Box(
      modifier = Modifier.weight(1f).widthIn(max = 520.dp).fillMaxWidth(),
      contentAlignment = Alignment.Center,
    ) {
      CarLiveCanvas(
        uiState = uiState,
        onSteerLeft = onSteerLeft,
        onSteerRight = onSteerRight,
        modifier = Modifier.fillMaxHeight(),
      )

      GameOverlayCard(
        uiState = uiState,
        debriefState = debriefState,
        onStartOrRestart = onStartOrRestart,
        onResume = onResume,
        onRequestDebrief = onRequestDebrief,
        onOpenPitRadio = onOpenPitRadio,
      )
    }

    Spacer(modifier = Modifier.height(12.dp))

    SteeringControlsDeck(
      uiState = uiState,
      onSteerLeft = onSteerLeft,
      onSteerRight = onSteerRight,
      onStartOrRestart = onStartOrRestart,
      modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
    )
  }
}

@Composable
private fun WideCarLiveLayout(
  uiState: CarLiveUiState,
  debriefState: PitDebriefUiState,
  challengeState: ChallengeUiState,
  onSteerLeft: () -> Unit,
  onSteerRight: () -> Unit,
  onStartOrRestart: () -> Unit,
  onResume: () -> Unit,
  onToggleHaptics: () -> Unit,
  onOpenPitRadio: () -> Unit,
  onRequestDebrief: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(modifier = Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
      CarLiveCanvas(
        uiState = uiState,
        onSteerLeft = onSteerLeft,
        onSteerRight = onSteerRight,
        modifier = Modifier.fillMaxHeight(),
      )

      GameOverlayCard(
        uiState = uiState,
        debriefState = debriefState,
        onStartOrRestart = onStartOrRestart,
        onResume = onResume,
        onRequestDebrief = onRequestDebrief,
        onOpenPitRadio = onOpenPitRadio,
      )
    }

    Column(
      modifier = Modifier.widthIn(max = 380.dp).fillMaxHeight(),
      verticalArrangement = Arrangement.SpaceBetween,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      ArcadeHeaderBar(
        uiState = uiState,
        challengeState = challengeState,
        onToggleHaptics = onToggleHaptics,
        onOpenPitRadio = onOpenPitRadio,
        modifier = Modifier.fillMaxWidth(),
      )

      SteeringControlsDeck(
        uiState = uiState,
        onSteerLeft = onSteerLeft,
        onSteerRight = onSteerRight,
        onStartOrRestart = onStartOrRestart,
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}

@Composable
private fun ArcadeHeaderBar(
  uiState: CarLiveUiState,
  challengeState: ChallengeUiState,
  onToggleHaptics: () -> Unit,
  onOpenPitRadio: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = MaterialTheme.shapes.small,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        ) {
          Icon(
            imageVector = Icons.Rounded.DirectionsCar,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(6.dp).size(20.dp),
          )
        }
        Text(
          text = stringResource(R.string.overlay_title_ready),
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Button(
          onClick = onOpenPitRadio,
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
          modifier = Modifier.height(48.dp).testTag("open_pit_ai_button"),
          shape = MaterialTheme.shapes.small,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
              contentColor = MaterialTheme.colorScheme.secondary,
            ),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
        ) {
          Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = stringResource(R.string.cd_open_pit_ai),
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.hud_pit_ai_button),
            style = MaterialTheme.typography.labelSmall,
          )
        }

        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = MaterialTheme.shapes.small,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Speed,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = stringResource(R.string.hud_speed_format, uiState.speedMultiplier),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.secondary,
            )
          }
        }

        IconButton(
          onClick = onToggleHaptics,
          modifier = Modifier.size(48.dp).testTag("haptics_toggle_button"),
          colors =
            IconButtonDefaults.iconButtonColors(
              containerColor =
                if (uiState.hapticsEnabled) {
                  MaterialTheme.colorScheme.primaryContainer
                } else {
                  MaterialTheme.colorScheme.surfaceVariant
                },
              contentColor =
                if (uiState.hapticsEnabled) {
                  MaterialTheme.colorScheme.primary
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
            ),
        ) {
          Icon(
            imageVector = Icons.Rounded.Vibration,
            contentDescription =
              if (uiState.hapticsEnabled) {
                stringResource(R.string.cd_toggle_haptics_on)
              } else {
                stringResource(R.string.cd_toggle_haptics_off)
              },
          )
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      HudStatCard(
        label = stringResource(R.string.hud_score_label),
        value = uiState.score.toString(),
        accentColor = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.weight(1f).testTag("score_card"),
      )
      HudStatCard(
        label = stringResource(R.string.hud_best_label),
        value = uiState.bestScore.toString(),
        accentColor = MaterialTheme.colorScheme.primary,
        leadingIcon = {
          Icon(
            imageVector = Icons.Rounded.EmojiEvents,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(18.dp),
          )
        },
        modifier = Modifier.weight(1f).testTag("best_card"),
      )
    }

    if (challengeState is ChallengeUiState.Ready) {
      val cleared = uiState.score >= challengeState.challenge.targetScore
      Surface(
        color =
          if (cleared) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
          } else {
            MaterialTheme.colorScheme.surface
          },
        shape = MaterialTheme.shapes.small,
        border =
          BorderStroke(
            1.dp,
            if (cleared) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
          ),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = challengeState.challenge.title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text =
              if (cleared) {
                stringResource(R.string.hud_challenge_cleared)
              } else {
                stringResource(R.string.hud_challenge_target, challengeState.challenge.targetScore)
              },
            style = MaterialTheme.typography.labelSmall,
            color =
              if (cleared) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
          )
        }
      }
    }
  }
}

@Composable
private fun HudStatCard(
  label: String,
  value: String,
  accentColor: Color,
  modifier: Modifier = Modifier,
  leadingIcon: (@Composable () -> Unit)? = null,
) {
  Surface(
    modifier = modifier,
    color = MaterialTheme.colorScheme.surface,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (leadingIcon != null) leadingIcon()
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge,
        color = accentColor,
      )
    }
  }
}

@Composable
private fun GameOverlayCard(
  uiState: CarLiveUiState,
  debriefState: PitDebriefUiState,
  onStartOrRestart: () -> Unit,
  onResume: () -> Unit,
  onRequestDebrief: () -> Unit,
  onOpenPitRadio: () -> Unit,
) {
  AnimatedVisibility(
    visible = uiState.phase != GamePhase.RUNNING,
    enter =
      fadeIn() +
        scaleIn(
          initialScale = 0.92f,
          animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        ),
    exit = fadeOut(),
  ) {
    Surface(
      modifier = Modifier.padding(horizontal = 20.dp).widthIn(max = 330.dp),
      color = MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
      shape = MaterialTheme.shapes.large,
      border =
        BorderStroke(
          width = 1.5.dp,
          color =
            when (uiState.phase) {
              GamePhase.GAME_OVER -> MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
              GamePhase.PAUSED -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.8f)
              else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
            },
        ),
      tonalElevation = 8.dp,
    ) {
      Column(
        modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        when (uiState.phase) {
          GamePhase.READY -> {
            Image(
              painter = painterResource(id = R.drawable.img_car_live_banner),
              contentDescription = stringResource(R.string.cd_banner_art),
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxWidth().height(104.dp).clip(MaterialTheme.shapes.medium),
            )
            Text(
              text = stringResource(R.string.overlay_title_ready),
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.primary,
              textAlign = TextAlign.Center,
            )
            Text(
              text = stringResource(R.string.overlay_subtitle_ready),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
          GamePhase.PAUSED -> {
            Text(
              text = stringResource(R.string.overlay_title_paused),
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.secondary,
              textAlign = TextAlign.Center,
            )
            Text(
              text = stringResource(R.string.overlay_score_summary, uiState.score),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          GamePhase.GAME_OVER -> {
            Text(
              text = stringResource(R.string.overlay_title_game_over),
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.error,
              textAlign = TextAlign.Center,
            )
            Text(
              text = stringResource(R.string.overlay_score_summary, uiState.score),
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.Center,
            )

            if (uiState.isNewBest) {
              Surface(
                color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f),
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
              ) {
                Text(
                  text = stringResource(R.string.overlay_new_best),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.tertiary,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
              }
            }

            // Gemini Post-Run Pit Debrief Panel
            DebriefSection(
              debriefState = debriefState,
              onRequestDebrief = onRequestDebrief,
            )
          }
          GamePhase.RUNNING -> Unit
        }

        Button(
          onClick =
            if (uiState.phase == GamePhase.PAUSED) onResume else onStartOrRestart,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("overlay_action_button"),
          shape = MaterialTheme.shapes.medium,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
          Icon(
            imageVector =
              when (uiState.phase) {
                GamePhase.READY,
                GamePhase.PAUSED -> Icons.Rounded.PlayArrow
                else -> Icons.Rounded.Refresh
              },
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text =
              when (uiState.phase) {
                GamePhase.READY -> stringResource(R.string.action_start_game)
                GamePhase.PAUSED -> stringResource(R.string.action_resume_game)
                else -> stringResource(R.string.action_restart_game)
              },
            style = MaterialTheme.typography.labelLarge,
          )
        }

        if (uiState.phase == GamePhase.READY || uiState.phase == GamePhase.PAUSED) {
          OutlinedButton(
            onClick = onOpenPitRadio,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("overlay_pit_radio_button"),
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)),
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.action_open_pit_radio),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.secondary,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DebriefSection(
  debriefState: PitDebriefUiState,
  onRequestDebrief: () -> Unit,
) {
  when (debriefState) {
    PitDebriefUiState.Idle -> {
      OutlinedButton(
        onClick = onRequestDebrief,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("get_debrief_button"),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)),
      ) {
        Icon(
          imageVector = Icons.Rounded.AutoAwesome,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.action_get_debrief),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.secondary,
        )
      }
    }
    PitDebriefUiState.Loading -> {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.secondary,
          )
          Text(
            text = stringResource(R.string.debrief_loading),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
    is PitDebriefUiState.Streaming,
    is PitDebriefUiState.Success -> {
      val text =
        when (debriefState) {
          is PitDebriefUiState.Streaming -> debriefState.text
          is PitDebriefUiState.Success -> debriefState.text
          else -> ""
        }
      Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth().heightIn(max = 140.dp).testTag("debrief_result_card"),
      ) {
        Column(
          modifier = Modifier.padding(12.dp).verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = stringResource(R.string.debrief_label),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
          )
          Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }
    is PitDebriefUiState.Error -> {
      Surface(
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth().testTag("debrief_error_card"),
      ) {
        Column(
          modifier = Modifier.padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.ErrorOutline,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = debriefState.message,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.error,
            )
          }
          OutlinedButton(
            onClick = onRequestDebrief,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
          ) {
            Text(
              text = stringResource(R.string.action_retry_debrief),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SteeringControlsDeck(
  uiState: CarLiveUiState,
  onSteerLeft: () -> Unit,
  onSteerRight: () -> Unit,
  onStartOrRestart: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Button(
        onClick = onSteerLeft,
        enabled = uiState.phase == GamePhase.RUNNING,
        modifier = Modifier.weight(1f).height(58.dp).testTag("steer_left_button"),
        shape = MaterialTheme.shapes.medium,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
          ),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = stringResource(R.string.cd_steer_left),
          modifier = Modifier.size(28.dp),
        )
      }

      Button(
        onClick = onSteerRight,
        enabled = uiState.phase == GamePhase.RUNNING,
        modifier = Modifier.weight(1f).height(58.dp).testTag("steer_right_button"),
        shape = MaterialTheme.shapes.medium,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
          ),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
          contentDescription = stringResource(R.string.cd_steer_right),
          modifier = Modifier.size(28.dp),
        )
      }
    }

    Button(
      onClick = onStartOrRestart,
      modifier = Modifier.fillMaxWidth().height(48.dp).testTag("start_restart_button"),
      shape = MaterialTheme.shapes.medium,
      colors =
        ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.surfaceVariant,
          contentColor = MaterialTheme.colorScheme.primary,
        ),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
    ) {
      Text(
        text =
          if (uiState.phase == GamePhase.READY) {
            stringResource(R.string.action_start_game)
          } else {
            stringResource(R.string.action_restart_game)
          },
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
      )
    }

    Text(
      text = stringResource(R.string.hint_controls),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}
