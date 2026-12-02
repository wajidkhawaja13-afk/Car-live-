package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.carLiveDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "car_live_prefs")

data class CarLivePreferences(
  val bestScore: Int = 0,
  val hapticsEnabled: Boolean = true,
)

interface HighScoreStore {
  val preferencesFlow: Flow<CarLivePreferences>
  suspend fun saveBestScoreIfHigher(score: Int)
  suspend fun setHapticsEnabled(enabled: Boolean)
}

class HighScoreRepository(private val context: Context) : HighScoreStore {

  private object Keys {
    val BEST_SCORE = intPreferencesKey("car_live_best_score")
    val HAPTICS_ENABLED = booleanPreferencesKey("car_live_haptics_enabled")
  }

  override val preferencesFlow: Flow<CarLivePreferences> =
    context.carLiveDataStore.data.map { prefs ->
      CarLivePreferences(
        bestScore = prefs[Keys.BEST_SCORE] ?: 0,
        hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
      )
    }

  override suspend fun saveBestScoreIfHigher(score: Int) {
    context.carLiveDataStore.edit { prefs ->
      val current = prefs[Keys.BEST_SCORE] ?: 0
      if (score > current) {
        prefs[Keys.BEST_SCORE] = score
      }
    }
  }

  override suspend fun setHapticsEnabled(enabled: Boolean) {
    context.carLiveDataStore.edit { prefs ->
      prefs[Keys.HAPTICS_ENABLED] = enabled
    }
  }
}
