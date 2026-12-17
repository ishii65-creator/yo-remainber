package com.ishii.geminiyo.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ishii.geminiyo.GeminiYoApp
import com.ishii.geminiyo.data.AddFriendResult
import com.ishii.geminiyo.data.Friend
import com.ishii.geminiyo.data.InviteCodeCodec
import com.ishii.geminiyo.data.UserProfile
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class FriendSendPhase {
    IDLE,
    SENDING,
    SENT_COOLDOWN
}

data class MainUiState(
    val isLoaded: Boolean = false,
    val profile: UserProfile = UserProfile(displayName = "", topicId = "", hasCompletedSetup = false),
    val friends: List<Friend> = emptyList(),
    val friendPhases: Map<String, FriendSendPhase> = emptyMap()
)

sealed interface UiEvent {
    data class ShowMessage(val text: String) : UiEvent
    data class YoSentHaptic(val friendName: String) : UiEvent
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as GeminiYoApp
    private val repo = app.userRepository
    private val ntfyClient = app.ntfyClient

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            // Ensure a unique receive topic ID exists immediately on first launch
            repo.ensureTopicId()
        }
        viewModelScope.launch {
            combine(repo.userProfileFlow, repo.friendsFlow) { profile, friends ->
                profile to friends
            }.collect { (profile, friends) ->
                _uiState.update { state ->
                    state.copy(
                        isLoaded = true,
                        profile = profile,
                        friends = friends
                    )
                }
            }
        }
    }

    fun saveDisplayName(name: String, isInitialSetup: Boolean) {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            repo.saveDisplayName(cleaned, markSetupComplete = true)
            if (!isInitialSetup) {
                _events.tryEmit(UiEvent.ShowMessage("表示名を「$cleaned」に変更しました"))
            }
        }
    }

    fun sendYo(friend: Friend) {
        val currentPhase = _uiState.value.friendPhases[friend.topicId] ?: FriendSendPhase.IDLE
        if (currentPhase != FriendSendPhase.IDLE) return

        val senderName = _uiState.value.profile.displayName.ifBlank { "gemini-yo" }
        setFriendPhase(friend.topicId, FriendSendPhase.SENDING)

        viewModelScope.launch {
            val result = ntfyClient.sendYo(
                targetTopicId = friend.topicId,
                senderName = senderName
            )
            if (result.isSuccess) {
                setFriendPhase(friend.topicId, FriendSendPhase.SENT_COOLDOWN)
                _events.tryEmit(UiEvent.YoSentHaptic(friend.name))
                delay(COOLDOWN_MS)
                setFriendPhase(friend.topicId, FriendSendPhase.IDLE)
            } else {
                setFriendPhase(friend.topicId, FriendSendPhase.IDLE)
                _events.tryEmit(
                    UiEvent.ShowMessage("送信できませんでした。通信状況を確認してください")
                )
            }
        }
    }

    fun addFriendFromRawInput(rawInput: String, onSuccess: () -> Unit = {}) {
        val parsed = InviteCodeCodec.parse(rawInput)
        if (parsed == null) {
            _events.tryEmit(UiEvent.ShowMessage("招待コードを読み取れませんでした"))
            return
        }
        viewModelScope.launch {
            when (val res = repo.addOrUpdateFriend(parsed.name, parsed.topicId)) {
                is AddFriendResult.Added -> {
                    _events.tryEmit(UiEvent.ShowMessage("「${res.friend.name}」を追加しました！"))
                    onSuccess()
                }
                is AddFriendResult.Updated -> {
                    _events.tryEmit(UiEvent.ShowMessage("「${res.friend.name}」の情報を更新しました"))
                    onSuccess()
                }
                AddFriendResult.SelfNotAllowed -> {
                    _events.tryEmit(UiEvent.ShowMessage("自分自身のコードは追加できません"))
                }
                AddFriendResult.Invalid -> {
                    _events.tryEmit(UiEvent.ShowMessage("招待コードの形式が正しくありません"))
                }
            }
        }
    }

    fun renameFriend(topicId: String, newName: String) {
        val cleaned = newName.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            repo.renameFriend(topicId, cleaned)
            _events.tryEmit(UiEvent.ShowMessage("名前を「$cleaned」に変更しました"))
        }
    }

    fun removeFriend(friend: Friend) {
        viewModelScope.launch {
            repo.removeFriend(friend.topicId)
            _events.tryEmit(UiEvent.ShowMessage("「${friend.name}」を削除しました"))
        }
    }

    private fun setFriendPhase(topicId: String, phase: FriendSendPhase) {
        _uiState.update { state ->
            val updated = state.friendPhases.toMutableMap()
            if (phase == FriendSendPhase.IDLE) {
                updated.remove(topicId)
            } else {
                updated[topicId] = phase
            }
            state.copy(friendPhases = updated)
        }
    }

    companion object {
        private const val COOLDOWN_MS = 2_500L
    }
}
