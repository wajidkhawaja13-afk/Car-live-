package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.CarLiveUiState
import com.example.game.CarLiveWorld
import com.example.game.GamePhase
import com.example.ui.theme.AmberCar
import com.example.ui.theme.AsphaltSurface
import com.example.ui.theme.AsphaltTrack
import com.example.ui.theme.CrashRingColor
import com.example.ui.theme.CrimsonCar
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HeadlightGlow
import com.example.ui.theme.RearWindowDark
import com.example.ui.theme.RoadDashLine
import com.example.ui.theme.RoadShoulderWhite
import com.example.ui.theme.RoadTurf
import com.example.ui.theme.RoadTurfStripe
import com.example.ui.theme.TaillightRed
import com.example.ui.theme.TireRubber
import com.example.ui.theme.VioletCar
import com.example.ui.theme.WindshieldTint

@Composable
fun CarLiveCanvas(
  uiState: CarLiveUiState,
  onSteerLeft: () -> Unit,
  onSteerRight: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val roadDescription = stringResource(R.string.cd_game_road)
  val borderColor =
    if (uiState.phase == GamePhase.GAME_OVER) {
      MaterialTheme.colorScheme.error
    } else {
      MaterialTheme.colorScheme.primary
    }
  val shape = MaterialTheme.shapes.large

  var dragAccumulator by remember { mutableFloatStateOf(0f) }
  var swipeTriggered by remember { mutableStateOf(false) }

  Box(
    modifier =
      modifier
        .aspectRatio(CarLiveWorld.WIDTH / CarLiveWorld.HEIGHT)
        .clip(shape)
        .border(width = 2.5.dp, color = borderColor, shape = shape)
        .semantics { contentDescription = roadDescription }
        .testTag("game_canvas")
        .pointerInput(uiState.phase) {
          detectHorizontalDragGestures(
            onDragStart = {
              dragAccumulator = 0f
              swipeTriggered = false
            },
            onHorizontalDrag = { _, dragAmount ->
              if (uiState.phase != GamePhase.RUNNING) return@detectHorizontalDragGestures
              dragAccumulator += dragAmount
              val thresholdPx = size.width * 0.085f
              if (!swipeTriggered && dragAccumulator <= -thresholdPx) {
                swipeTriggered = true
                onSteerLeft()
              } else if (!swipeTriggered && dragAccumulator >= thresholdPx) {
                swipeTriggered = true
                onSteerRight()
              }
            },
            onDragEnd = {
              dragAccumulator = 0f
              swipeTriggered = false
            },
            onDragCancel = {
              dragAccumulator = 0f
              swipeTriggered = false
            },
          )
        }
        .pointerInput(uiState.phase) {
          detectTapGestures { offset ->
            if (uiState.phase == GamePhase.RUNNING) {
              if (offset.x < size.width / 2f) {
                onSteerLeft()
              } else {
                onSteerRight()
              }
            }
          }
        }
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val scaleX = size.width / CarLiveWorld.WIDTH
      val scaleY = size.height / CarLiveWorld.HEIGHT

      scale(scaleX = scaleX, scaleY = scaleY, pivot = Offset.Zero) {
        drawHighwayRoad(roadOffset = uiState.roadOffset)

        // Traffic cars
        uiState.traffic.forEach { car ->
          val bodyColor =
            when (car.colorIndex) {
              0 -> AmberCar
              1 -> CrimsonCar
              else -> VioletCar
            }
          drawArcadeCar(
            centerX = car.x,
            topY = car.y,
            bodyColor = bodyColor,
            isPlayer = false,
            tiltDegrees = 0f,
          )
        }

        // Player car
        drawArcadeCar(
          centerX = uiState.visualPlayerX,
          topY = CarLiveWorld.PLAYER_Y,
          bodyColor = ElectricCyan,
          isPlayer = true,
          tiltDegrees = uiState.playerTiltDegrees,
        )

        // Crash impact burst when game over
        if (
          uiState.phase == GamePhase.GAME_OVER &&
            uiState.crashImpactX != null &&
            uiState.crashImpactY != null
        ) {
          val impactCenter = Offset(uiState.crashImpactX, uiState.crashImpactY)
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(HeadlightGlow.copy(alpha = 0.85f), CrashRingColor.copy(alpha = 0f)),
                center = impactCenter,
                radius = 58f,
              ),
            radius = 58f,
            center = impactCenter,
          )
          drawCircle(
            color = CrashRingColor,
            radius = 34f,
            center = impactCenter,
            style = Stroke(width = 4f),
          )
        }
      }
    }
  }
}

private fun DrawScope.drawHighwayRoad(roadOffset: Float) {
  // Roadside emerald turf
  drawRect(
    color = RoadTurf,
    topLeft = Offset.Zero,
    size = Size(CarLiveWorld.WIDTH, CarLiveWorld.HEIGHT),
  )

  // Subtle scrolling turf stripes for velocity sense
  val stripeStep = 52f
  var stripeY = -stripeStep + roadOffset
  while (stripeY < CarLiveWorld.HEIGHT) {
    drawRect(
      color = RoadTurfStripe,
      topLeft = Offset(0f, stripeY),
      size = Size(CarLiveWorld.ROAD_LEFT, 24f),
    )
    drawRect(
      color = RoadTurfStripe,
      topLeft = Offset(CarLiveWorld.ROAD_LEFT + CarLiveWorld.ROAD_WIDTH, stripeY),
      size = Size(CarLiveWorld.WIDTH - (CarLiveWorld.ROAD_LEFT + CarLiveWorld.ROAD_WIDTH), 24f),
    )
    stripeY += stripeStep
  }

  // Main asphalt surface
  drawRect(
    color = AsphaltSurface,
    topLeft = Offset(CarLiveWorld.ROAD_LEFT, 0f),
    size = Size(CarLiveWorld.ROAD_WIDTH, CarLiveWorld.HEIGHT),
  )

  // Subtle darker tire-track shading in each lane
  CarLiveWorld.LANES.forEach { laneX ->
    drawRect(
      color = AsphaltTrack,
      topLeft = Offset(laneX - 24f, 0f),
      size = Size(48f, CarLiveWorld.HEIGHT),
    )
  }

  // Crisp shoulder lines
  drawRect(
    color = RoadShoulderWhite,
    topLeft = Offset(CarLiveWorld.ROAD_LEFT, 0f),
    size = Size(5f, CarLiveWorld.HEIGHT),
  )
  drawRect(
    color = RoadShoulderWhite,
    topLeft = Offset(CarLiveWorld.ROAD_LEFT + CarLiveWorld.ROAD_WIDTH - 5f, 0f),
    size = Size(5f, CarLiveWorld.HEIGHT),
  )

  // Animated dashed lane dividers
  val dashEffect =
    PathEffect.dashPathEffect(
      intervals = floatArrayOf(28f, 24f),
      phase = -roadOffset,
    )
  drawLine(
    color = RoadDashLine,
    start = Offset(127f, 0f),
    end = Offset(127f, CarLiveWorld.HEIGHT),
    strokeWidth = 4f,
    pathEffect = dashEffect,
  )
  drawLine(
    color = RoadDashLine,
    start = Offset(232f, 0f),
    end = Offset(232f, CarLiveWorld.HEIGHT),
    strokeWidth = 4f,
    pathEffect = dashEffect,
  )
}

private fun DrawScope.drawArcadeCar(
  centerX: Float,
  topY: Float,
  bodyColor: Color,
  isPlayer: Boolean,
  tiltDegrees: Float,
) {
  val pivot = Offset(centerX, topY + CarLiveWorld.CAR_HEIGHT / 2f)
  rotate(degrees = tiltDegrees, pivot = pivot) {
    // Drop shadow
    drawRoundRect(
      color = Color.Black.copy(alpha = 0.35f),
      topLeft = Offset(centerX - 19f, topY + 4f),
      size = Size(42f, 72f),
      cornerRadius = CornerRadius(10f, 10f),
    )

    // Four tires
    val tireWidth = 5f
    val tireHeight = 15f
    drawRoundRect(TireRubber, Offset(centerX - 24f, topY + 13f), Size(tireWidth, tireHeight), CornerRadius(2f, 2f))
    drawRoundRect(TireRubber, Offset(centerX + 19f, topY + 13f), Size(tireWidth, tireHeight), CornerRadius(2f, 2f))
    drawRoundRect(TireRubber, Offset(centerX - 24f, topY + 47f), Size(tireWidth, tireHeight), CornerRadius(2f, 2f))
    drawRoundRect(TireRubber, Offset(centerX + 19f, topY + 47f), Size(tireWidth, tireHeight), CornerRadius(2f, 2f))

    // Main car chassis
    drawRoundRect(
      color = bodyColor,
      topLeft = Offset(centerX - 21f, topY),
      size = Size(CarLiveWorld.CAR_WIDTH, CarLiveWorld.CAR_HEIGHT),
      cornerRadius = CornerRadius(9f, 9f),
    )

    // Racing stripe accent on player car
    if (isPlayer) {
      drawRect(
        color = Color.White.copy(alpha = 0.25f),
        topLeft = Offset(centerX - 2.5f, topY + 2f),
        size = Size(5f, CarLiveWorld.CAR_HEIGHT - 4f),
      )
    }

    // Windshield & rear glass
    drawRoundRect(
      color = WindshieldTint,
      topLeft = Offset(centerX - 15f, topY + 10f),
      size = Size(30f, 18f),
      cornerRadius = CornerRadius(5f, 5f),
    )
    drawRoundRect(
      color = RearWindowDark,
      topLeft = Offset(centerX - 15f, topY + 43f),
      size = Size(30f, 15f),
      cornerRadius = CornerRadius(4f, 4f),
    )

    // Headlights (front) and brake lights (rear for player)
    if (isPlayer) {
      drawRect(HeadlightGlow, Offset(centerX - 17f, topY + 3f), Size(8f, 5f))
      drawRect(HeadlightGlow, Offset(centerX + 9f, topY + 3f), Size(8f, 5f))
      drawRect(TaillightRed, Offset(centerX - 17f, topY + 65f), Size(8f, 4f))
      drawRect(TaillightRed, Offset(centerX + 9f, topY + 65f), Size(8f, 4f))
    } else {
      // Oncoming traffic faces downward: warm headlights on bottom edge
      drawRect(HeadlightGlow, Offset(centerX - 17f, topY + 64f), Size(8f, 5f))
      drawRect(HeadlightGlow, Offset(centerX + 9f, topY + 64f), Size(8f, 5f))
      drawRect(TaillightRed, Offset(centerX - 17f, topY + 3f), Size(8f, 4f))
      drawRect(TaillightRed, Offset(centerX + 9f, topY + 3f), Size(8f, 4f))
    }
  }
}
