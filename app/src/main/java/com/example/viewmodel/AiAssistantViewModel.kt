package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.DayFlowAiRepository
import com.example.data.ai.SuggestedScheduleItem
import com.example.data.model.UiState
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val suggestedMemory: String? = null
)

class AiAssistantViewModel(
    private val aiRepository: DayFlowAiRepository = DayFlowAiRepository()
) : ViewModel() {

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _chatState = MutableStateFlow<UiState<String>>(UiState.Success(""))
    val chatState: StateFlow<UiState<String>> = _chatState.asStateFlow()

    private val _streamingReply = MutableStateFlow<String?>(null)
    val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

    private val _scheduleState = MutableStateFlow<UiState<List<SuggestedScheduleItem>>?>(null)
    val scheduleState: StateFlow<UiState<List<SuggestedScheduleItem>>?> = _scheduleState.asStateFlow()

    private val history = mutableListOf<Content>()

    fun sendMessage(
        text: String,
        languageCode: String,
        memoryNotes: List<String>,
        memoryEnabled: Boolean
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        val userMsg = ChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = trimmed,
            suggestedMemory = detectPreferenceCandidate(trimmed)
        )
        _messages.value = _messages.value + userMsg
        _chatState.value = UiState.Loading
        _streamingReply.value = ""

        viewModelScope.launch {
            try {
                val activeMemory = if (memoryEnabled) memoryNotes else emptyList()
                val fullReply = aiRepository.streamAssistantChat(
                    history = history.toList(),
                    userMessage = trimmed,
                    languageCode = languageCode,
                    memoryNotes = activeMemory,
                    onPartialText = { partial ->
                        _streamingReply.value = partial
                    }
                )
                if (fullReply.isNotBlank()) {
                    history.add(content("user") { text(trimmed) })
                    history.add(content("model") { text(fullReply) })
                    _messages.value = _messages.value + ChatMessage(
                        id = "a_${System.currentTimeMillis()}",
                        isUser = false,
                        text = fullReply
                    )
                    _streamingReply.value = null
                    _chatState.value = UiState.Success(fullReply)
                } else {
                    _streamingReply.value = null
                    _chatState.value = UiState.Error("Assistant returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Assistant timed out", e)
                _streamingReply.value = null
                _chatState.value = UiState.Error("Request timed out. Please check connection and try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Assistant generation failed", e)
                _streamingReply.value = null
                _chatState.value = UiState.Error(e.localizedMessage ?: "Failed to reach AI assistant.")
            }
        }
    }

    fun generateSchedule(goalPrompt: String, languageCode: String) {
        if (goalPrompt.isBlank()) return
        _scheduleState.value = UiState.Loading
        viewModelScope.launch {
            try {
                val items = aiRepository.generateDailySchedule(goalPrompt, languageCode)
                _scheduleState.value = UiState.Success(items)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Schedule generation timed out", e)
                _scheduleState.value = UiState.Error("Schedule generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Schedule generation failed", e)
                _scheduleState.value = UiState.Error(e.localizedMessage ?: "Unable to generate schedule.")
            }
        }
    }

    fun clearScheduleSuggestions() {
        _scheduleState.value = null
    }

    fun clearChat() {
        history.clear()
        _messages.value = emptyList()
        _streamingReply.value = null
        _chatState.value = UiState.Success("")
    }

    private fun detectPreferenceCandidate(input: String): String? {
        val lower = input.lowercase()
        return if (
            listOf("i prefer", "i like", "remember that", "my goal is", "waxaan jeclahay", "أفضل", "هدفي")
                .any { it in lower } && input.length in 10..160
        ) {
            input.take(160)
        } else null
    }

    private companion object {
        const val TAG = "AiAssistantVM"
    }
}
