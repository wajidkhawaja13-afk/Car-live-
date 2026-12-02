package com.example.game

enum class GamePhase {
  READY,
  RUNNING,
  PAUSED,
  GAME_OVER,
}

data class TrafficCar(
  val id: Long,
  val lane: Int,
  val x: Float,
  val y: Float,
  val colorIndex: Int,
)

data class CarLiveUiState(
  val phase: GamePhase = GamePhase.READY,
  val score: Int = 0,
  val bestScore: Int = 0,
  val isNewBest: Boolean = false,
  val playerLane: Int = 1,
  val visualPlayerX: Float = CarLiveWorld.LANES[1],
  val playerTiltDegrees: Float = 0f,
  val traffic: List<TrafficCar> = emptyList(),
  val roadOffset: Float = 0f,
  val speedMultiplier: Float = 1.0f,
  val hapticsEnabled: Boolean = true,
  val crashImpactX: Float? = null,
  val crashImpactY: Float? = null,
)

object CarLiveWorld {
  const val WIDTH = 360f
  const val HEIGHT = 560f
  val LANES = floatArrayOf(75f, 180f, 285f)
  const val PLAYER_Y = 455f
  const val CAR_WIDTH = 42f
  const val CAR_HEIGHT = 72f
  const val ROAD_LEFT = 25f
  const val ROAD_WIDTH = 310f
  const val DASH_CYCLE = 52f
}
