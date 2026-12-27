package com.hyperdial.app.ui.details

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hyperdial.app.data.model.CallHistoryEntry
import com.hyperdial.app.data.model.ConnectedAppInfo
import com.hyperdial.app.data.model.ContactDetail
import com.hyperdial.app.data.model.VoicemailStatusInfo
import com.hyperdial.app.data.repository.BlockOperationResult
import com.hyperdial.app.data.repository.CallLogRepository
import com.hyperdial.app.data.repository.ContactsRepository
import com.hyperdial.app.data.util.QrCodeGenerator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ContactDetailsUiState(
    val detail: ContactDetail? = null,
    val callHistory: List<CallHistoryEntry> = emptyList(),
    val showAllHistory: Boolean = false,
    val isBlocked: Boolean = false,
    val isLoading: Boolean = true,
    val isUpdatingPhoto: Boolean = false,
    val isUpdatingWallpaper: Boolean = false,
    val voicemailStatus: VoicemailStatusInfo? = null,
    val showVoicemailDialog: Boolean = false,
    val showDeleteDialog: Boolean = false,
    val showQrDialog: Boolean = false,
    val qrVCardPayload: String = "",
    val snackbarMessage: String? = null,
    val pendingShareIntent: Intent? = null,
    val shouldNavigateBack: Boolean = false
)

class ContactDetailsViewModel(
    private val initialContactId: Long?,
    private val initialPhoneNumber: String?,
    private val contactsRepository: ContactsRepository,
    private val callLogRepository: CallLogRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ContactDetailsUiState())
    val uiState: StateFlow<ContactDetailsUiState> = _uiState.asStateFlow()

    private var photoVersionCounter = 0L

    init {
        loadAll()
    }

    fun loadAll() {
        viewModelScope.launch {
            val detail = contactsRepository.getContactDetail(
                contactId = initialContactId,
                fallbackNumber = initialPhoneNumber,
                photoVersion = photoVersionCounter
            )
            val numbers = detail.phoneNumbers.map { it.number }
                .ifEmpty { listOfNotNull(initialPhoneNumber) }
            val history = callLogRepository.getHistoryForNumbers(numbers)
            val blocked = contactsRepository.isAnyNumberBlocked(numbers)
            val vcard = QrCodeGenerator.buildVCard3(detail)

            _uiState.update { state ->
                state.copy(
                    detail = detail,
                    callHistory = history,
                    isBlocked = blocked,
                    isLoading = false,
                    qrVCardPayload = vcard
                )
            }
        }
    }

    fun toggleFavorite() {
        val current = _uiState.value.detail ?: return
        val contactId = current.id ?: run {
            postMessage("Save this contact first to add to Favorites")
            return
        }
        val newValue = !current.isStarred
        viewModelScope.launch {
            val updated = contactsRepository.setStarred(contactId, newValue)
            if (updated) {
                _uiState.update { state ->
                    state.copy(
                        detail = state.detail?.copy(isStarred = newValue),
                        snackbarMessage = if (newValue) "Added to Favorites" else "Removed from Favorites"
                    )
                }
            } else {
                postMessage("Couldn't update favorite status")
            }
        }
    }

    fun updatePhoto(imageUri: Uri) {
        val current = _uiState.value.detail ?: return
        val contactId = current.id ?: run {
            postMessage("Save this number as a contact to set a photo")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingPhoto = true) }
            val ok = contactsRepository.updateContactPhoto(contactId, imageUri)
            if (ok) {
                photoVersionCounter++
                loadAll()
                _uiState.update {
                    it.copy(
                        isUpdatingPhoto = false,
                        snackbarMessage = "Contact photo updated"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isUpdatingPhoto = false,
                        snackbarMessage = "Unable to update contact photo"
                    )
                }
            }
        }
    }

    fun updateRingtone(ringtoneUri: Uri?) {
        val current = _uiState.value.detail ?: return
        val contactId = current.id ?: run {
            postMessage("Save this contact first to set a custom ringtone")
            return
        }
        viewModelScope.launch {
            val newTitle = contactsRepository.updateCustomRingtone(contactId, ringtoneUri)
            if (newTitle != null) {
                _uiState.update { state ->
                    state.copy(
                        detail = state.detail?.copy(
                            customRingtoneUri = ringtoneUri?.toString(),
                            customRingtoneTitle = newTitle
                        ),
                        snackbarMessage = "Ringtone set to $newTitle"
                    )
                }
            } else {
                postMessage("Couldn't save ringtone")
            }
        }
    }

    fun updateCallingWallpaper(imageUri: Uri) {
        val current = _uiState.value.detail ?: return
        val contactId = current.id ?: run {
            postMessage("Save this contact first to set a calling wallpaper")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingWallpaper = true) }
            contactsRepository.updateCallingWallpaper(contactId, imageUri)
                .onSuccess { uriString ->
                    _uiState.update { state ->
                        state.copy(
                            isUpdatingWallpaper = false,
                            detail = state.detail?.copy(callingWallpaperUri = uriString),
                            snackbarMessage = "Calling wallpaper updated"
                        )
                    }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(
                            isUpdatingWallpaper = false,
                            snackbarMessage = "Unable to set calling wallpaper"
                        )
                    }
                }
        }
    }

    fun removeCallingWallpaper() {
        val current = _uiState.value.detail ?: return
        val contactId = current.id ?: return
        viewModelScope.launch {
            contactsRepository.removeCallingWallpaper(contactId)
            _uiState.update { state ->
                state.copy(
                    detail = state.detail?.copy(callingWallpaperUri = null, blurCallingWallpaper = false),
                    snackbarMessage = "Calling wallpaper removed"
                )
            }
        }
    }

    fun setCallingWallpaperBlur(enabled: Boolean) {
        val current = _uiState.value.detail ?: return
        val contactId = current.id ?: return
        contactsRepository.setCallingWallpaperBlur(contactId, enabled)
        _uiState.update { state ->
            state.copy(detail = state.detail?.copy(blurCallingWallpaper = enabled))
        }
    }

    fun toggleShowAllHistory() {
        _uiState.update { it.copy(showAllHistory = !it.showAllHistory) }
    }

    fun openConnectedApp(appInfo: ConnectedAppInfo, launcherContext: android.content.Context? = null) {
        val launched = if (launcherContext != null) {
            contactsRepository.launchConnectedApp(appInfo, launcherContext)
        } else {
            contactsRepository.launchConnectedApp(appInfo)
        }
        if (!launched) {
            postMessage("Couldn't open ${appInfo.appName} (${appInfo.actionLabel})")
        }
    }

    fun toggleBlockContact() {
        val current = _uiState.value.detail ?: return
        val numbers = current.phoneNumbers.map { it.number }
        val targetBlock = !_uiState.value.isBlocked
        viewModelScope.launch {
            when (val result = contactsRepository.setNumbersBlocked(numbers, targetBlock)) {
                is BlockOperationResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isBlocked = result.isBlocked,
                            snackbarMessage = if (result.isBlocked) {
                                "Number blocked"
                            } else {
                                "Number unblocked"
                            }
                        )
                    }
                }
                BlockOperationResult.RequiresDefaultDialer -> {
                    postMessage("Set ChaOS Dialer as default phone app to block numbers")
                }
                is BlockOperationResult.Failure -> {
                    postMessage(result.message)
                }
            }
        }
    }

    fun requestPinShortcut() {
        val current = _uiState.value.detail ?: return
        viewModelScope.launch {
            contactsRepository.pinContactShortcut(current)
                .onSuccess { postMessage("Shortcut added to Home screen") }
                .onFailure { err -> postMessage(err.message ?: "Shortcut unavailable") }
        }
    }

    fun openVoicemailDialog() {
        viewModelScope.launch {
            val status = contactsRepository.getVoicemailStatus()
            _uiState.update {
                it.copy(
                    voicemailStatus = status,
                    showVoicemailDialog = true
                )
            }
        }
    }

    fun dismissVoicemailDialog() {
        _uiState.update { it.copy(showVoicemailDialog = false) }
    }

    fun openDeleteDialog() {
        _uiState.update { it.copy(showDeleteDialog = true) }
    }

    fun dismissDeleteDialog() {
        _uiState.update { it.copy(showDeleteDialog = false) }
    }

    fun confirmDeleteContact() {
        val current = _uiState.value.detail ?: return
        val contactId = current.id ?: return
        viewModelScope.launch {
            val deleted = contactsRepository.deleteContact(contactId, current.lookupKey)
            if (deleted) {
                _uiState.update {
                    it.copy(
                        showDeleteDialog = false,
                        shouldNavigateBack = true
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        showDeleteDialog = false,
                        snackbarMessage = "Unable to delete contact"
                    )
                }
            }
        }
    }

    fun openQrDialog() {
        val current = _uiState.value.detail ?: return
        _uiState.update {
            it.copy(
                qrVCardPayload = QrCodeGenerator.buildVCard3(current),
                showQrDialog = true
            )
        }
    }

    fun dismissQrDialog() {
        _uiState.update { it.copy(showQrDialog = false) }
    }

    fun shareContactVCard() {
        val current = _uiState.value.detail ?: return
        viewModelScope.launch {
            val intent = contactsRepository.createVCardShareIntent(current)
            if (intent != null) {
                _uiState.update { it.copy(pendingShareIntent = intent) }
            } else {
                postMessage("Unable to export contact vCard")
            }
        }
    }

    fun consumeShareIntent() {
        _uiState.update { it.copy(pendingShareIntent = null) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun consumeNavigateBack() {
        _uiState.update { it.copy(shouldNavigateBack = false) }
    }

    private fun postMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    class Factory(
        private val contactId: Long?,
        private val phoneNumber: String?,
        private val contactsRepository: ContactsRepository,
        private val callLogRepository: CallLogRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ContactDetailsViewModel(
                initialContactId = contactId,
                initialPhoneNumber = phoneNumber,
                contactsRepository = contactsRepository,
                callLogRepository = callLogRepository
            ) as T
        }
    }
}
