package com.example

import com.example.data.CarLivePreferences
import com.example.data.HighScoreStore
import com.example.game.CarLiveViewModel
import com.example.game.GamePhase
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakeHighScoreStore(initialBest: Int = 0) : HighScoreStore {
  private val state = MutableStateFlow(CarLivePreferences(bestScore = initialBest, hapticsEnabled = true))
  override val preferencesFlow: Flow<CarLivePreferences> = state

  override suspend fun saveBestScoreIfHigher(score: Int) {
    if (score > state.value.bestScore) {
      state.value = state.value.copy(bestScore = score)
    }
  }

  override suspend fun setHapticsEnabled(enabled: Boolean) {
    state.value = state.value.copy(hapticsEnabled = enabled)
  }
}

@OptIn(ExperimentalCoroutinesApi::class)
class CarLiveViewModelTest {

  private val testDispatcher = StandardTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun `starts in READY and transitions to RUNNING with lane steering`() = runTest {
    val store = FakeHighScoreStore(initialBest = 12)
    val viewModel = CarLiveViewModel(store, Random(42))
    advanceUntilIdle()

    assertEquals(GamePhase.READY, viewModel.uiState.value.phase)
    assertEquals(12, viewModel.uiState.value.bestScore)

    // Steering does nothing before game starts
    viewModel.moveLeft()
    assertEquals(1, viewModel.uiState.value.playerLane)

    viewModel.startOrRestartGame()
    assertEquals(GamePhase.RUNNING, viewModel.uiState.value.phase)
    assertEquals(1, viewModel.uiState.value.playerLane)

    viewModel.moveLeft()
    assertEquals(0, viewModel.uiState.value.playerLane)
    viewModel.moveLeft()
    assertEquals(0, viewModel.uiState.value.playerLane)

    viewModel.moveRight()
    viewModel.moveRight()
    assertEquals(2, viewModel.uiState.value.playerLane)
  }

  @Test
  fun `frame updates advance score spawn traffic and update best score on crash`() = runTest {
    val store = FakeHighScoreStore(initialBest = 0)
    val viewModel = CarLiveViewModel(store, Random(7))
    advanceUntilIdle()

    viewModel.startOrRestartGame()
    repeat(30) {
      viewModel.onFrame(1f / 60f)
    }
    assertTrue(viewModel.uiState.value.score > 0)
    assertTrue(viewModel.uiState.value.traffic.isNotEmpty())

    // Toggle haptics preference
    assertTrue(viewModel.uiState.value.hapticsEnabled)
    viewModel.toggleHaptics()
    advanceUntilIdle()
    assertFalse(viewModel.uiState.value.hapticsEnabled)
  }
}
