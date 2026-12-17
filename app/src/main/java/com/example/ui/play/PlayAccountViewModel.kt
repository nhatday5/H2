package com.example.ui.play

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.LinkedGameProfile
import com.example.data.firebase.OperationType
import com.example.data.firebase.PlayAccountProfile
import com.example.data.firebase.PlayAccountRepository
import com.example.data.firebase.handleFirestoreError
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface PlayAccountUiState {
  data object Loading : PlayAccountUiState
  data class Ready(
    val profile: PlayAccountProfile?,
    val linkedGames: List<LinkedGameProfile>,
    val isBusy: Boolean
  ) : PlayAccountUiState
  data class Error(val message: String) : PlayAccountUiState
}

class PlayAccountViewModel(
  private val uid: String,
  private val displayName: String,
  private val email: String,
  private val repository: PlayAccountRepository
) : ViewModel() {

  private val busyFlow = MutableStateFlow(false)

  private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 12)
  val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

  val uiState: StateFlow<PlayAccountUiState> = combine(
    repository.observeProfile(uid),
    repository.observeLinkedGames(uid),
    busyFlow
  ) { profile, games, isBusy ->
    PlayAccountUiState.Ready(
      profile = profile,
      linkedGames = games,
      isBusy = isBusy
    ) as PlayAccountUiState
  }
    .catch { e ->
      if (e is CancellationException) throw e
      val wrapped = handleFirestoreError(e, OperationType.LIST, "users/$uid/gameLinks")
      val friendly = when ((e as? FirebaseFirestoreException)?.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
          "Không có quyền truy cập hồ sơ CH Play. Vui lòng đăng nhập lại tài khoản Google."
        FirebaseFirestoreException.Code.UNAVAILABLE ->
          "Không thể kết nối máy chủ đám mây. Kiểm tra kết nối mạng."
        else ->
          e.localizedMessage ?: wrapped.message ?: "Lỗi đồng bộ dữ liệu CH Play."
      }
      emit(PlayAccountUiState.Error(friendly))
    }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = PlayAccountUiState.Loading
    )

  init {
    viewModelScope.launch {
      val fallbackTag = displayName.ifBlank {
        email.substringBefore('@').ifBlank { "GemN Player" }
      }
      repository.ensureProfile(
        uid = uid,
        defaultGamerTag = fallbackTag,
        email = email
      ).onFailure { err ->
        _toastMessages.tryEmit("Không thể khởi tạo hồ sơ CH Play: ${err.message ?: "Lỗi kết nối"}")
      }
    }
  }

  fun updateGamerProfile(
    gamerTag: String,
    autoConnectGames: Boolean,
    syncCloudSaves: Boolean
  ) {
    val cleanTag = gamerTag.trim()
    if (cleanTag.length < 2) {
      _toastMessages.tryEmit("Tên người chơi (Gamer Tag) cần tối thiểu 2 ký tự.")
      return
    }
    viewModelScope.launch {
      busyFlow.value = true
      repository.updateProfile(
        uid = uid,
        gamerTag = cleanTag,
        email = email,
        autoConnectGames = autoConnectGames,
        syncCloudSaves = syncCloudSaves
      ).onSuccess {
        _toastMessages.tryEmit("Đã lưu cài đặt tài khoản CH Play")
      }.onFailure {
        _toastMessages.tryEmit("Không thể cập nhật hồ sơ CH Play. Vui lòng thử lại.")
      }
      busyFlow.value = false
    }
  }

  fun linkGame(
    gameName: String,
    packageName: String,
    notes: String = "",
    autoLinkEnabled: Boolean = true
  ) {
    viewModelScope.launch {
      busyFlow.value = true
      repository.linkGame(
        uid = uid,
        gameName = gameName,
        packageName = packageName,
        notes = notes,
        autoLinkEnabled = autoLinkEnabled
      ).onSuccess {
        _toastMessages.tryEmit("Đã liên kết $gameName với tài khoản CH Play")
      }.onFailure { err ->
        _toastMessages.tryEmit(err.message ?: "Không thể liên kết game với CH Play.")
      }
      busyFlow.value = false
    }
  }

  fun toggleGameConnectionStatus(game: LinkedGameProfile) {
    val nextStatus = if (game.status == LinkedGameProfile.STATUS_CONNECTED) {
      LinkedGameProfile.STATUS_PAUSED
    } else {
      LinkedGameProfile.STATUS_CONNECTED
    }
    viewModelScope.launch {
      repository.updateGameLink(
        uid = uid,
        linkId = game.id,
        status = nextStatus
      ).onSuccess {
        val statusLabel = if (nextStatus == LinkedGameProfile.STATUS_CONNECTED) "đang kết nối" else "tạm ngắt"
        _toastMessages.tryEmit("${game.gameName}: chuyển trạng thái $statusLabel CH Play")
      }.onFailure {
        _toastMessages.tryEmit("Không thể cập nhật trạng thái kết nối game.")
      }
    }
  }

  fun toggleGameAutoLink(game: LinkedGameProfile, enabled: Boolean) {
    viewModelScope.launch {
      repository.updateGameLink(
        uid = uid,
        linkId = game.id,
        autoLinkEnabled = enabled
      ).onFailure {
        _toastMessages.tryEmit("Không thể thay đổi tùy chọn tự động kết nối.")
      }
    }
  }

  fun recordSessionForPackageIfLinked(packageName: String): Boolean {
    val state = uiState.value as? PlayAccountUiState.Ready ?: return false
    val profile = state.profile
    val linked = state.linkedGames.firstOrNull {
      it.packageName.equals(packageName, ignoreCase = true)
    } ?: return false
    if (linked.status != LinkedGameProfile.STATUS_CONNECTED) return false
    val shouldAutoSync = (profile?.autoConnectGames ?: true) && linked.autoLinkEnabled
    if (!shouldAutoSync) return false

    viewModelScope.launch {
      repository.recordGameSession(uid, linked.id).onSuccess {
        _toastMessages.tryEmit(
          "CH Play (${profile?.gamerTag ?: "Google"}) đã tự động kết nối khi vào ${linked.gameName}"
        )
      }
    }
    return true
  }

  fun recordManualGameSession(game: LinkedGameProfile) {
    viewModelScope.launch {
      repository.recordGameSession(uid, game.id).onSuccess {
        _toastMessages.tryEmit("Đã đồng bộ phiên chơi CH Play cho ${game.gameName}")
      }.onFailure {
        _toastMessages.tryEmit("Không thể ghi nhận phiên chơi lên đám mây.")
      }
    }
  }

  fun unlinkGame(game: LinkedGameProfile) {
    viewModelScope.launch {
      busyFlow.value = true
      repository.unlinkGame(uid, game.id).onSuccess {
        _toastMessages.tryEmit("Đã hủy liên kết CH Play cho ${game.gameName}")
      }.onFailure {
        _toastMessages.tryEmit("Không thể xóa liên kết game.")
      }
      busyFlow.value = false
    }
  }
}
