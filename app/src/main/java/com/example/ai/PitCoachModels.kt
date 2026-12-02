package com.example.ai

sealed interface PitDebriefUiState {
  data object Idle : PitDebriefUiState
  data object Loading : PitDebriefUiState
  data class Streaming(val text: String) : PitDebriefUiState
  data class Success(val text: String) : PitDebriefUiState
  data class Error(val message: String) : PitDebriefUiState
}

data class DailyChallenge(
  val title: String,
  val targetScore: Int,
  val strategyTip: String,
)

sealed interface ChallengeUiState {
  data object Idle : ChallengeUiState
  data object Loading : ChallengeUiState
  data class Ready(val challenge: DailyChallenge) : ChallengeUiState
  data class Error(val message: String) : ChallengeUiState
}

data class PitChatMessage(
  val id: Long,
  val isUser: Boolean,
  val text: String,
  val isStreaming: Boolean = false,
)

data class PitChatUiState(
  val messages: List<PitChatMessage> = emptyList(),
  val isGenerating: Boolean = false,
  val errorMessage: String? = null,
)
