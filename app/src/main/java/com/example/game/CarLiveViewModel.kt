package com.example.game

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.HighScoreRepository
import com.example.data.HighScoreStore
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.random.Random
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface CarLiveHapticEvent {
  data object LaneShift : CarLiveHapticEvent
  data object Crash : CarLiveHapticEvent
  data object Start : CarLiveHapticEvent
}

class CarLiveViewModel(
  private val repository: HighScoreStore,
  private val random: Random = Random.Default,
) : ViewModel() {

  private val _uiState = MutableStateFlow(CarLiveUiState())
  val uiState: StateFlow<CarLiveUiState> = _uiState.asStateFlow()

  private val _hapticEvents = Channel<CarLiveHapticEvent>(Channel.BUFFERED)
  val hapticEvents = _hapticEvents.receiveAsFlow()

  private var rawTicks = 0f
  private var spawnAccumulator = 0f
  private var nextCarId = 1L

  init {
    viewModelScope.launch {
      repository.preferencesFlow.collect { prefs ->
        _uiState.update { current ->
          current.copy(
            bestScore = maxOf(current.bestScore, prefs.bestScore),
            hapticsEnabled = prefs.hapticsEnabled,
          )
        }
      }
    }
  }

  fun startOrRestartGame() {
    rawTicks = 0f
    spawnAccumulator = 24f // First oncoming car appears promptly after start
    _uiState.update { current ->
      current.copy(
        phase = GamePhase.RUNNING,
        score = 0,
        isNewBest = false,
        playerLane = 1,
        visualPlayerX = CarLiveWorld.LANES[1],
        playerTiltDegrees = 0f,
        traffic = emptyList(),
        roadOffset = 0f,
        speedMultiplier = 1.0f,
        crashImpactX = null,
        crashImpactY = null,
      )
    }
    emitHaptic(CarLiveHapticEvent.Start)
  }

  fun pauseGame() {
    if (_uiState.value.phase == GamePhase.RUNNING) {
      _uiState.update { it.copy(phase = GamePhase.PAUSED, playerTiltDegrees = 0f) }
    }
  }

  fun resumeGame() {
    if (_uiState.value.phase == GamePhase.PAUSED) {
      _uiState.update { it.copy(phase = GamePhase.RUNNING) }
      emitHaptic(CarLiveHapticEvent.Start)
    }
  }

  fun moveLeft() {
    moveLane(-1)
  }

  fun moveRight() {
    moveLane(1)
  }

  fun toggleHaptics() {
    val nextValue = !_uiState.value.hapticsEnabled
    _uiState.update { it.copy(hapticsEnabled = nextValue) }
    viewModelScope.launch { repository.setHapticsEnabled(nextValue) }
  }

  private fun moveLane(delta: Int) {
    val current = _uiState.value
    if (current.phase != GamePhase.RUNNING) return
    val targetLane = (current.playerLane + delta).coerceIn(0, CarLiveWorld.LANES.lastIndex)
    if (targetLane != current.playerLane) {
      _uiState.update { it.copy(playerLane = targetLane) }
      emitHaptic(CarLiveHapticEvent.LaneShift)
    }
  }

  fun onFrame(deltaSeconds: Float) {
    val state = _uiState.value
    if (state.phase != GamePhase.RUNNING) return

    // Normalize physics to 60 FPS ticks so speed matches across 60/90/120Hz displays
    val dtTicks = (deltaSeconds * 60f).coerceIn(0f, 2.5f)
    if (dtTicks <= 0f) return

    rawTicks += dtTicks
    spawnAccumulator += dtTicks

    val speedBoost = min(rawTicks / 120f, 5f)
    val trafficSpeed = 4f + speedBoost
    val speedMultiplier = trafficSpeed / 4f
    val newRoadOffset =
      (state.roadOffset + 5f * dtTicks * speedMultiplier.coerceAtMost(1.85f)) %
        CarLiveWorld.DASH_CYCLE

    // Smooth visual steering glide toward target lane center
    val targetX = CarLiveWorld.LANES[state.playerLane]
    val smoothAlpha = (1f - exp(-20f * deltaSeconds)).coerceIn(0f, 1f)
    val newVisualX = state.visualPlayerX + (targetX - state.visualPlayerX) * smoothAlpha
    val tiltDegrees = ((targetX - newVisualX) / 105f * 13f).coerceIn(-12f, 12f)

    // Move existing traffic and prune off-screen cars
    val movedTraffic =
      state.traffic
        .map { car -> car.copy(y = car.y + trafficSpeed * dtTicks) }
        .filter { car -> car.y < CarLiveWorld.HEIGHT + 90f }
        .toMutableList()

    // Fair traffic spawning: never block all 3 lanes simultaneously near the top
    val spawnIntervalTicks = (48f - speedBoost * 3.5f).coerceAtLeast(28f)
    if (spawnAccumulator >= spawnIntervalTicks) {
      spawnAccumulator -= spawnIntervalTicks
      val blockedTopLanes =
        movedTraffic.filter { it.y < 115f }.map { it.lane }.toSet()
      val candidateLanes =
        if (blockedTopLanes.size >= 2) {
          (0..2).filter { it !in blockedTopLanes }
        } else {
          listOf(0, 1, 2)
        }
      if (candidateLanes.isNotEmpty()) {
        val chosenLane = candidateLanes[random.nextInt(candidateLanes.size)]
        movedTraffic.add(
          TrafficCar(
            id = nextCarId++,
            lane = chosenLane,
            x = CarLiveWorld.LANES[chosenLane],
            y = -80f,
            colorIndex = random.nextInt(3),
          )
        )
      }
    }

    val newScore = (rawTicks / 5f).toInt()

    // Collision detection faithful to original bounding box
    val collidedCar =
      movedTraffic.firstOrNull { car ->
        abs(car.x - newVisualX) < 38f &&
          car.y + 65f > CarLiveWorld.PLAYER_Y + 8f &&
          car.y < CarLiveWorld.PLAYER_Y + 65f
      }

    if (collidedCar != null) {
      val isNewBest = newScore > state.bestScore
      val updatedBest = maxOf(state.bestScore, newScore)
      _uiState.update {
        it.copy(
          phase = GamePhase.GAME_OVER,
          score = newScore,
          bestScore = updatedBest,
          isNewBest = isNewBest,
          visualPlayerX = newVisualX,
          playerTiltDegrees = 0f,
          traffic = movedTraffic,
          roadOffset = newRoadOffset,
          speedMultiplier = speedMultiplier,
          crashImpactX = (newVisualX + collidedCar.x) / 2f,
          crashImpactY = (CarLiveWorld.PLAYER_Y + collidedCar.y + CarLiveWorld.CAR_HEIGHT) / 2f,
        )
      }
      if (isNewBest) {
        viewModelScope.launch { repository.saveBestScoreIfHigher(newScore) }
      }
      emitHaptic(CarLiveHapticEvent.Crash)
    } else {
      _uiState.update {
        it.copy(
          score = newScore,
          visualPlayerX = newVisualX,
          playerTiltDegrees = tiltDegrees,
          traffic = movedTraffic,
          roadOffset = newRoadOffset,
          speedMultiplier = speedMultiplier,
        )
      }
    }
  }

  private fun emitHaptic(event: CarLiveHapticEvent) {
    if (_uiState.value.hapticsEnabled) {
      _hapticEvents.trySend(event)
    }
  }

  companion object {
    fun factory(context: Context): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          return CarLiveViewModel(HighScoreRepository(context.applicationContext)) as T
        }
      }
  }
}
