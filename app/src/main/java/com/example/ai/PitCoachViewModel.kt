package com.example.ai

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "PitCoachViewModel"
private const val MODEL_ID = "gemini-3.8-flash"
private const val AI_TIMEOUT_MS = 60_000L

class PitCoachViewModel : ViewModel() {

  private val textModel by lazy {
    Firebase.ai.generativeModel(
      modelName = MODEL_ID,
      systemInstruction =
        content {
          text(
            "You are the energetic Pit Crew Race Engineer for 'Car Live', a 3-lane arcade highway dodging game " +
              "(Left lane 0, Center lane 1, Right lane 2; player car is electric cyan, oncoming cars speed up from 1.0x to 2.25x). " +
              "Keep every response concise, practical, and punchy in plain text without markdown code blocks."
          )
        },
    )
  }

  private val challengeSchema =
    Schema.obj(
      properties =
        mapOf(
          "title" to Schema.string(description = "Short punchy arcade challenge name (3 to 5 words)"),
          "targetScore" to Schema.integer(description = "Realistic target score higher than the player's current best or at least 25"),
          "strategyTip" to Schema.string(description = "One concrete 1-sentence tip for hitting the target score"),
        ),
    )

  private val structuredChallengeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = MODEL_ID,
      generationConfig =
        generationConfig {
          responseMimeType = "application/json"
          responseSchema = challengeSchema
        },
    )
  }

  private val chatSession by lazy {
    textModel.startChat(
      history =
        listOf(
          content("user") {
            text("Hey Pit Engineer, I'm driving in Car Live on the 3-lane highway.")
          },
          content("model") {
            text(
              "Copy that, Driver! Radio check loud and clear. Watch the upper lane gaps early and stay ready to snap back to center. What do you need?"
            )
          },
        )
    )
  }

  private val _debriefState = MutableStateFlow<PitDebriefUiState>(PitDebriefUiState.Idle)
  val debriefState: StateFlow<PitDebriefUiState> = _debriefState.asStateFlow()

  private val _challengeState = MutableStateFlow<ChallengeUiState>(ChallengeUiState.Idle)
  val challengeState: StateFlow<ChallengeUiState> = _challengeState.asStateFlow()

  private val _chatState = MutableStateFlow(PitChatUiState())
  val chatState: StateFlow<PitChatUiState> = _chatState.asStateFlow()

  private var debriefJob: Job? = null
  private var challengeJob: Job? = null
  private var chatJob: Job? = null
  private var nextMessageId = 1L

  fun clearDebrief() {
    debriefJob?.cancel()
    _debriefState.value = PitDebriefUiState.Idle
  }

  fun requestPostRunDebrief(
    score: Int,
    bestScore: Int,
    speedMultiplier: Float,
    crashLane: Int,
    isNewBest: Boolean,
  ) {
    debriefJob?.cancel()
    debriefJob =
      viewModelScope.launch {
        _debriefState.value = PitDebriefUiState.Loading
        val laneName =
          when (crashLane) {
            0 -> "left"
            1 -> "center"
            else -> "right"
          }
        val prompt =
          "Give a sharp 2-sentence post-run pit debrief for this Car Live run: " +
            "score=$score, personalBest=$bestScore, newBest=$isNewBest, " +
            "topSpeed=${String.format("%.2f", speedMultiplier)}x, crashedInLane=$laneName. " +
            "React to the result and give one actionable dodging tip."

        val accumulated = StringBuilder()
        try {
          withTimeout(AI_TIMEOUT_MS) {
            textModel.generateContentStream(prompt).collect { chunk ->
              val piece = chunk.text.orEmpty()
              if (piece.isNotEmpty()) {
                accumulated.append(piece)
                _debriefState.value = PitDebriefUiState.Streaming(accumulated.toString())
              }
            }
          }
          val finalText = accumulated.toString().trim()
          if (finalText.isNotEmpty()) {
            _debriefState.value = PitDebriefUiState.Success(finalText)
          } else {
            _debriefState.value = PitDebriefUiState.Error("Gemini returned an empty debrief.")
          }
        } catch (e: TimeoutCancellationException) {
          Log.e(TAG, "Post-run debrief timed out", e)
          _debriefState.value =
            PitDebriefUiState.Error("Pit debrief timed out after 60 seconds. Please try again.")
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Log.e(TAG, "Post-run debrief failed", e)
          _debriefState.value =
            PitDebriefUiState.Error(e.localizedMessage ?: "Failed to connect to Gemini Pit Crew.")
        }
      }
  }

  fun generateDailyChallenge(bestScore: Int) {
    challengeJob?.cancel()
    challengeJob =
      viewModelScope.launch {
        _challengeState.value = ChallengeUiState.Loading
        val suggestedFloor = maxOf(25, bestScore + 15)
        val prompt =
          "Create a fresh 3-lane highway dodging challenge for Car Live. " +
            "The player's current best score is $bestScore. Set targetScore around $suggestedFloor to ${suggestedFloor + 35}."

        try {
          val response =
            withTimeout(AI_TIMEOUT_MS) {
              structuredChallengeModel.generateContent(prompt)
            }
          val jsonString =
            response.text ?: throw IllegalStateException("Gemini returned an empty challenge.")
          val json = JSONObject(jsonString)
          val challenge =
            DailyChallenge(
              title = json.getString("title").trim(),
              targetScore = json.getInt("targetScore").coerceAtLeast(15),
              strategyTip = json.getString("strategyTip").trim(),
            )
          _challengeState.value = ChallengeUiState.Ready(challenge)
        } catch (e: TimeoutCancellationException) {
          Log.e(TAG, "Challenge generation timed out", e)
          _challengeState.value =
            ChallengeUiState.Error("Challenge generation timed out. Please try again.")
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Log.e(TAG, "Challenge generation failed", e)
          _challengeState.value =
            ChallengeUiState.Error(e.localizedMessage ?: "Failed to generate AI challenge.")
        }
      }
  }

  fun sendPitRadioMessage(
    userMessage: String,
    currentScore: Int,
    bestScore: Int,
    speedMultiplier: Float,
  ) {
    val trimmed = userMessage.trim()
    if (trimmed.isEmpty() || _chatState.value.isGenerating) return

    chatJob?.cancel()
    val userId = nextMessageId++
    val modelId = nextMessageId++

    _chatState.update { state ->
      state.copy(
        messages =
          state.messages +
            PitChatMessage(id = userId, isUser = true, text = trimmed) +
            PitChatMessage(id = modelId, isUser = false, text = "", isStreaming = true),
        isGenerating = true,
        errorMessage = null,
      )
    }

    val contextualPrompt =
      "[Telemetry: currentScore=$currentScore, bestScore=$bestScore, speed=${String.format("%.1f", speedMultiplier)}x] " +
        trimmed

    chatJob =
      viewModelScope.launch {
        val accumulated = StringBuilder()
        try {
          withTimeout(AI_TIMEOUT_MS) {
            chatSession.sendMessageStream(contextualPrompt).collect { chunk ->
              val piece = chunk.text.orEmpty()
              if (piece.isNotEmpty()) {
                accumulated.append(piece)
                val snapshot = accumulated.toString()
                _chatState.update { state ->
                  state.copy(
                    messages =
                      state.messages.map { msg ->
                        if (msg.id == modelId) msg.copy(text = snapshot) else msg
                      }
                  )
                }
              }
            }
          }
          val finalText = accumulated.toString().trim()
          if (finalText.isNotEmpty()) {
            _chatState.update { state ->
              state.copy(
                messages =
                  state.messages.map { msg ->
                    if (msg.id == modelId) msg.copy(text = finalText, isStreaming = false) else msg
                  },
                isGenerating = false,
              )
            }
          } else {
            _chatState.update { state ->
              state.copy(
                messages = state.messages.filterNot { it.id == modelId },
                isGenerating = false,
                errorMessage = "Gemini returned an empty response.",
              )
            }
          }
        } catch (e: TimeoutCancellationException) {
          Log.e(TAG, "Pit Radio message timed out", e)
          _chatState.update { state ->
            state.copy(
              messages = state.messages.filterNot { it.id == modelId },
              isGenerating = false,
              errorMessage = "Pit Radio timed out after 60 seconds. Please try again.",
            )
          }
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Log.e(TAG, "Pit Radio message failed", e)
          _chatState.update { state ->
            state.copy(
              messages = state.messages.filterNot { it.id == modelId },
              isGenerating = false,
              errorMessage = e.localizedMessage ?: "Pit Radio failed to reach Gemini.",
            )
          }
        }
      }
  }
}
