package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.DocType
import com.example.data.model.DocumentRecord
import com.example.data.model.FullScreenPreviewTarget
import com.example.data.model.PersonalCard
import com.example.data.model.UserProfile
import com.example.data.repository.DocumentRepository
import com.example.data.security.ChangePinResult
import com.example.data.security.LockStatus
import com.example.data.security.PinSecurityManager
import com.example.data.security.PinVerifyResult
import com.example.data.storage.ImageStorageManager
import com.example.widget.CurrencyClockWidgetProvider
import com.example.widget.SarToBdtRateFetcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AuthLockState {
    data class SetupRequired(val resetMessage: String? = null) : AuthLockState
    data class Locked(val lockStatus: LockStatus) : AuthLockState
    data object Unlocked : AuthLockState
}

class DocumentViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = DocumentRepository(application)
    private val storageManager = ImageStorageManager(application)
    private val securityManager = PinSecurityManager(application)

    val userProfile: StateFlow<UserProfile> = repository.userProfile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserProfile())

    val documents: StateFlow<Map<DocType, DocumentRecord>> = repository.documents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val personalCards: StateFlow<List<PersonalCard>> = repository.personalCards
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _authLockState = MutableStateFlow<AuthLockState>(determineInitialAuthState())
    val authLockState: StateFlow<AuthLockState> = _authLockState.asStateFlow()

    private val _pinErrorMessage = MutableStateFlow<String?>(null)
    val pinErrorMessage: StateFlow<String?> = _pinErrorMessage.asStateFlow()

    private val _fullScreenTarget = MutableStateFlow<FullScreenPreviewTarget?>(null)
    val fullScreenTarget: StateFlow<FullScreenPreviewTarget?> = _fullScreenTarget.asStateFlow()

    private val _userFeedback = MutableStateFlow<String?>(null)
    val userFeedback: StateFlow<String?> = _userFeedback.asStateFlow()

    private val _widgetRateText = MutableStateFlow(
        SarToBdtRateFetcher.formatRateText(SarToBdtRateFetcher.getCachedRate(application))
    )
    val widgetRateText: StateFlow<String> = _widgetRateText.asStateFlow()

    private val _isRefreshingWidget = MutableStateFlow(false)
    val isRefreshingWidget: StateFlow<Boolean> = _isRefreshingWidget.asStateFlow()

    private var ignoreNextBackgroundLock = false

    init {
        refreshWidgetRate(silent = true)
    }

    private fun determineInitialAuthState(): AuthLockState {
        return if (securityManager.isSetupComplete()) {
            AuthLockState.Locked(securityManager.getLockStatus())
        } else {
            AuthLockState.SetupRequired(resetMessage = null)
        }
    }

    fun suppressNextBackgroundLock() {
        ignoreNextBackgroundLock = true
    }

    fun onAppForegrounded() {
        ignoreNextBackgroundLock = false
        if (_authLockState.value is AuthLockState.Locked) {
            _authLockState.value = AuthLockState.Locked(securityManager.getLockStatus())
        }
    }

    fun onAppBackgrounded(isChangingConfigurations: Boolean) {
        if (isChangingConfigurations) return
        if (ignoreNextBackgroundLock) {
            ignoreNextBackgroundLock = false
            return
        }
        if (securityManager.isSetupComplete() && _authLockState.value is AuthLockState.Unlocked) {
            _pinErrorMessage.value = null
            _fullScreenTarget.value = null
            _authLockState.value = AuthLockState.Locked(securityManager.getLockStatus())
        }
    }

    fun completeInitialSetup(profileName: String, pin: String, confirmPin: String): String? {
        val trimmedName = profileName.trim()
        if (trimmedName.isEmpty()) {
            return "Please enter your profile name"
        }
        if (!securityManager.isValidSixDigitPin(pin)) {
            return "PIN must be exactly 6 digits"
        }
        if (pin != confirmPin) {
            return "PIN codes do not match. Please re-enter carefully."
        }

        repository.saveUserName(trimmedName)
        securityManager.completeInitialSetup(pin)
        _pinErrorMessage.value = null
        _authLockState.value = AuthLockState.Unlocked
        return null
    }

    fun submitPinAttempt(pin: String) {
        if (!securityManager.isValidSixDigitPin(pin)) {
            _pinErrorMessage.value = "Enter a 6-digit PIN"
            return
        }

        when (val result = securityManager.verifyPin(pin)) {
            is PinVerifyResult.Success -> {
                _pinErrorMessage.value = null
                _authLockState.value = AuthLockState.Unlocked
            }

            is PinVerifyResult.WrongPin -> {
                val baseMsg = "Incorrect PIN. ${result.attemptsRemaining} attempt(s) remaining."
                _pinErrorMessage.value = if (result.lockoutCount >= PinSecurityManager.MAX_LOCKOUT_CYCLES) {
                    "$baseMsg Final warning: failing this cycle resets and clears all data."
                } else {
                    baseMsg
                }
                _authLockState.value = AuthLockState.Locked(securityManager.getLockStatus())
            }

            is PinVerifyResult.LockedOut -> {
                _pinErrorMessage.value = null
                _authLockState.value = AuthLockState.Locked(securityManager.getLockStatus())
            }

            is PinVerifyResult.WipeRequired -> {
                performSecurityReset()
            }
        }
    }

    fun refreshLockStatusAfterTimer() {
        if (securityManager.isSetupComplete()) {
            _pinErrorMessage.value = null
            _authLockState.value = AuthLockState.Locked(securityManager.getLockStatus())
        }
    }

    private fun performSecurityReset() {
        viewModelScope.launch {
            storageManager.clearAllPrivateData()
            repository.wipeAllUserData()
            securityManager.clearAllSecurityData()
            _fullScreenTarget.value = null
            _pinErrorMessage.value = null
            _authLockState.value = AuthLockState.SetupRequired(
                resetMessage = "Too many incorrect PIN attempts. All local data and cache have been cleared. Set up a new profile to start fresh."
            )
        }
    }

    fun changePin(oldPin: String, newPin: String, confirmNewPin: String): String? {
        return when (securityManager.changePin(oldPin, newPin, confirmNewPin)) {
            ChangePinResult.Success -> {
                _userFeedback.value = "6-digit PIN updated successfully"
                null
            }
            ChangePinResult.InvalidOldPin -> "Current (old) PIN is incorrect"
            ChangePinResult.InvalidNewPinFormat -> "New PIN must be exactly 6 digits"
            ChangePinResult.PinMismatch -> "New PIN and Confirm PIN do not match"
        }
    }

    fun refreshWidgetRate(silent: Boolean = false) {
        viewModelScope.launch {
            _isRefreshingWidget.value = true
            val rate = withContext(Dispatchers.IO) {
                SarToBdtRateFetcher.fetchLatestRate(getApplication())
            }
            val formatted = SarToBdtRateFetcher.formatRateText(rate)
            _widgetRateText.value = formatted
            CurrencyClockWidgetProvider.updateAllWidgets(getApplication())
            _isRefreshingWidget.value = false
            if (!silent) {
                _userFeedback.value = if (rate != null) {
                    "Widget updated: $formatted"
                } else {
                    "Unable to reach exchange rate server. Check internet connection."
                }
            }
        }
    }

    fun clearFeedback() {
        _userFeedback.value = null
    }

    fun openFullScreenPreview(title: String, imagePath: String) {
        if (storageManager.doesFileExist(imagePath)) {
            _fullScreenTarget.value = FullScreenPreviewTarget(title = title, imagePath = imagePath)
        } else {
            _userFeedback.value = "Image file not found on local storage"
        }
    }

    fun closeFullScreenPreview() {
        _fullScreenTarget.value = null
    }

    fun setProfileImage(uri: Uri) {
        viewModelScope.launch {
            val oldPath = userProfile.value.profileImagePath
            val savedPath = storageManager.saveProfileImage(uri, oldPath)
            if (savedPath != null) {
                repository.saveUserProfileImage(savedPath)
                _userFeedback.value = "Profile picture updated"
            } else {
                _userFeedback.value = "Failed to save profile picture"
            }
        }
    }

    fun removeProfileImage() {
        viewModelScope.launch {
            val oldPath = userProfile.value.profileImagePath
            storageManager.deleteFileByPath(oldPath)
            repository.saveUserProfileImage(null)
            _userFeedback.value = "Profile picture removed"
        }
    }

    fun saveDocumentFrontImage(docType: DocType, uri: Uri) {
        viewModelScope.launch {
            val currentDoc = documents.value[docType]
            val oldPath = currentDoc?.frontImagePath
            val newPath = storageManager.saveDocumentImage(uri, docType.id, "front", oldPath)
            if (newPath != null) {
                repository.updateDocument(docType, frontImagePath = newPath)
                _userFeedback.value = "${docType.title} front image saved"
            } else {
                _userFeedback.value = "Failed to save image"
            }
        }
    }

    fun saveDocumentBackImage(docType: DocType, uri: Uri) {
        viewModelScope.launch {
            val currentDoc = documents.value[docType]
            val oldPath = currentDoc?.backImagePath
            val newPath = storageManager.saveDocumentImage(uri, docType.id, "back", oldPath)
            if (newPath != null) {
                repository.updateDocument(docType, backImagePath = newPath)
                _userFeedback.value = "${docType.title} back image saved"
            } else {
                _userFeedback.value = "Failed to save image"
            }
        }
    }

    fun deleteDocumentFrontImage(docType: DocType) {
        viewModelScope.launch {
            val currentDoc = documents.value[docType]
            storageManager.deleteFileByPath(currentDoc?.frontImagePath)
            repository.updateDocument(docType, clearFront = true)
            _userFeedback.value = "Front image removed"
        }
    }

    fun deleteDocumentBackImage(docType: DocType) {
        viewModelScope.launch {
            val currentDoc = documents.value[docType]
            storageManager.deleteFileByPath(currentDoc?.backImagePath)
            repository.updateDocument(docType, clearBack = true)
            _userFeedback.value = "Back image removed"
        }
    }

    fun updateDocumentDetails(docType: DocType, number: String, notes: String) {
        repository.updateDocument(docType, documentNumber = number, notes = notes)
        _userFeedback.value = "Details saved"
    }

    fun addPersonalCard(title: String, cardNumber: String, notes: String): Boolean {
        val created = repository.addPersonalCard(title, cardNumber, notes)
        _userFeedback.value = "Card added (${created.title})"
        return true
    }

    fun updatePersonalCardDetails(cardId: String, title: String, cardNumber: String, notes: String) {
        repository.updatePersonalCard(cardId, title = title, cardNumber = cardNumber, notes = notes)
        _userFeedback.value = "Card details updated"
    }

    fun savePersonalCardFrontImage(cardId: String, uri: Uri) {
        viewModelScope.launch {
            val currentCard = personalCards.value.firstOrNull { it.id == cardId }
            val oldPath = currentCard?.frontImagePath
            val newPath = storageManager.saveCardImage(uri, cardId, "front", oldPath)
            if (newPath != null) {
                repository.updatePersonalCard(cardId, frontImagePath = newPath)
                _userFeedback.value = "Front image saved"
            } else {
                _userFeedback.value = "Failed to save front image"
            }
        }
    }

    fun savePersonalCardBackImage(cardId: String, uri: Uri) {
        viewModelScope.launch {
            val currentCard = personalCards.value.firstOrNull { it.id == cardId }
            val oldPath = currentCard?.backImagePath
            val newPath = storageManager.saveCardImage(uri, cardId, "back", oldPath)
            if (newPath != null) {
                repository.updatePersonalCard(cardId, backImagePath = newPath)
                _userFeedback.value = "Back image saved"
            } else {
                _userFeedback.value = "Failed to save back image"
            }
        }
    }

    fun deletePersonalCardFrontImage(cardId: String) {
        viewModelScope.launch {
            val currentCard = personalCards.value.firstOrNull { it.id == cardId }
            storageManager.deleteFileByPath(currentCard?.frontImagePath)
            repository.updatePersonalCard(cardId, clearFront = true)
            _userFeedback.value = "Front image removed"
        }
    }

    fun deletePersonalCardBackImage(cardId: String) {
        viewModelScope.launch {
            val currentCard = personalCards.value.firstOrNull { it.id == cardId }
            storageManager.deleteFileByPath(currentCard?.backImagePath)
            repository.updatePersonalCard(cardId, clearBack = true)
            _userFeedback.value = "Back image removed"
        }
    }

    fun deletePersonalCard(cardId: String) {
        viewModelScope.launch {
            val card = repository.deletePersonalCard(cardId)
            if (card != null) {
                storageManager.deleteFileByPath(card.frontImagePath)
                storageManager.deleteFileByPath(card.backImagePath)
                _userFeedback.value = "Card '${card.title}' removed"
            }
        }
    }
}
