package com.hyperdial.app.ui.contacts

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hyperdial.app.data.model.ContactAccountBucket
import com.hyperdial.app.data.model.ContactGroupInfo
import com.hyperdial.app.data.model.ContactSummary
import com.hyperdial.app.data.model.ContactsSyncSummary
import com.hyperdial.app.data.model.OwnerProfileInfo
import com.hyperdial.app.data.repository.ContactsRepository
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.PhoneNumberHelper
import com.hyperdial.app.data.util.PowerFeaturesStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class ContactsUiState(
    val allContacts: List<ContactSummary> = emptyList(),
    val accountBuckets: List<ContactAccountBucket> = emptyList(),
    val selectedAccountKey: String = ContactsRepository.ACCOUNT_FILTER_ALL,
    val selectedAccountLabel: String = "All contacts",
    val ownerProfile: OwnerProfileInfo? = null,
    val groups: List<ContactGroupInfo> = emptyList(),
    val syncSummary: ContactsSyncSummary = ContactsSyncSummary(),
    val favorites: List<ContactSummary> = emptyList(),
    val sections: Map<String, List<ContactSummary>> = emptyMap(),
    val availableLetters: List<String> = emptyList(),
    val searchQuery: String = "",
    val isLoading: Boolean = true,
    val showGroupsSheet: Boolean = false,
    val showSyncSheet: Boolean = false,
    val statusBanner: String? = null
)

@OptIn(FlowPreview::class)
class ContactsViewModel(
    private val contactsRepository: ContactsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ContactsUiState())
    val uiState: StateFlow<ContactsUiState> = _uiState.asStateFlow()

    private var filterJob: Job? = null
    private var lastRefreshTimeMs = 0L

    init {
        refresh(force = true)
        viewModelScope.launch {
            contactsRepository.observeContactsChanges()
                .debounce(500L)
                .collect { refresh(force = true) }
        }
        viewModelScope.launch {
            combine(
                PowerFeaturesStore.vaultContactIds,
                PowerFeaturesStore.vaultNumbers,
                DialerPreferences.privateVaultEnabled
            ) { _, _, _ -> Unit }
                .collect {
                    recomputeSections(_uiState.value.searchQuery, _uiState.value.selectedAccountKey)
                }
        }
    }

    fun refresh(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastRefreshTimeMs < 2000L && !_uiState.value.isLoading) return
        lastRefreshTimeMs = now
        viewModelScope.launch {
            val contacts = contactsRepository.getContacts()
            val owner = contactsRepository.getOwnerProfile()
            val groups = contactsRepository.getContactGroups()
            val sync = contactsRepository.getGoogleSyncSummary(contacts)
            val buckets = withContext(Dispatchers.Default) {
                contactsRepository.buildAccountBuckets(contacts)
            }
            val snap = _uiState.value
            val validKey = if (buckets.any { it.key == snap.selectedAccountKey }) {
                snap.selectedAccountKey
            } else {
                ContactsRepository.ACCOUNT_FILTER_ALL
            }
            val activeLabel = buckets.firstOrNull { it.key == validKey }?.label ?: "All contacts"
            val derived = withContext(Dispatchers.Default) {
                buildSections(contacts, snap.searchQuery, validKey)
            }
            _uiState.update { state ->
                state.copy(
                    allContacts = contacts,
                    accountBuckets = buckets,
                    selectedAccountKey = validKey,
                    selectedAccountLabel = activeLabel,
                    ownerProfile = owner,
                    groups = groups,
                    syncSummary = sync.copy(
                        isSyncing = state.syncSummary.isSyncing,
                        statusMessage = state.syncSummary.statusMessage
                    ),
                    favorites = derived.favorites,
                    sections = derived.sections,
                    availableLetters = derived.availableLetters,
                    isLoading = false
                )
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        recomputeSections(query, _uiState.value.selectedAccountKey)
    }

    fun selectAccountBucket(bucketKey: String) {
        val label = _uiState.value.accountBuckets
            .firstOrNull { it.key == bucketKey }
            ?.label
            ?: "All contacts"
        _uiState.update {
            it.copy(
                selectedAccountKey = bucketKey,
                selectedAccountLabel = label
            )
        }
        recomputeSections(_uiState.value.searchQuery, bucketKey)
    }

    fun selectGoogleOnlyFilter() {
        val googleKey = _uiState.value.accountBuckets
            .firstOrNull { it.accountType.equals(ContactsRepository.GOOGLE_ACCOUNT_TYPE, ignoreCase = true) }
            ?.key
            ?: ContactsRepository.ACCOUNT_FILTER_ALL
        selectAccountBucket(googleKey)
    }

    private fun recomputeSections(query: String, accountKey: String) {
        filterJob?.cancel()
        val contacts = _uiState.value.allContacts
        filterJob = viewModelScope.launch {
            val derived = withContext(Dispatchers.Default) {
                buildSections(contacts, query, accountKey)
            }
            _uiState.update { state ->
                state.copy(
                    favorites = derived.favorites,
                    sections = derived.sections,
                    availableLetters = derived.availableLetters
                )
            }
        }
    }

    fun syncGoogleContacts() {
        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    syncSummary = state.syncSummary.copy(
                        isSyncing = true,
                        statusMessage = "Syncing Google contacts..."
                    ),
                    statusBanner = "Syncing Google contacts..."
                )
            }

            val result = contactsRepository.triggerGoogleContactsSync()
            result.onSuccess { count ->
                delay(1800L)
                refresh(force = true)
                val googleTotal = _uiState.value.syncSummary.googleContactsCount
                val msg = "Synced $googleTotal Google contacts across $count account${if (count == 1) "" else "s"}"
                _uiState.update { state ->
                    state.copy(
                        syncSummary = state.syncSummary.copy(
                            isSyncing = false,
                            statusMessage = msg
                        ),
                        statusBanner = msg
                    )
                }
            }.onFailure { err ->
                val msg = err.message ?: "Unable to trigger Google sync"
                _uiState.update { state ->
                    state.copy(
                        syncSummary = state.syncSummary.copy(
                            isSyncing = false,
                            statusMessage = msg
                        ),
                        statusBanner = msg
                    )
                }
            }
            delay(3200L)
            _uiState.update { it.copy(statusBanner = null) }
        }
    }

    fun createSyncSettingsIntent(): Intent = contactsRepository.createAccountSyncSettingsIntent()

    fun openGroupsSheet() {
        _uiState.update { it.copy(showGroupsSheet = true) }
    }

    fun dismissGroupsSheet() {
        _uiState.update { it.copy(showGroupsSheet = false) }
    }

    fun openSyncSheet() {
        _uiState.update { it.copy(showSyncSheet = true) }
    }

    fun dismissSyncSheet() {
        _uiState.update { it.copy(showSyncSheet = false) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    private data class DerivedSections(
        val favorites: List<ContactSummary>,
        val sections: Map<String, List<ContactSummary>>,
        val availableLetters: List<String>
    )

    private fun buildSections(
        all: List<ContactSummary>,
        query: String,
        accountKey: String
    ): DerivedSections {
        val visible = all.filterNot { contact ->
            PowerFeaturesStore.isHiddenInVault(contact.id, contact.primaryNumber.orEmpty()) ||
                contact.phoneNumbers.any { PowerFeaturesStore.isHiddenInVault(contact.id, it) }
        }
        val byAccount = if (accountKey == ContactsRepository.ACCOUNT_FILTER_ALL) {
            visible
        } else {
            visible.filter { accountKey in it.accountKeys }
        }

        val trimmed = query.trim()
        val filtered = if (trimmed.isEmpty()) {
            byAccount
        } else {
            val lower = trimmed.lowercase(Locale.ROOT)
            val queryDigits = PhoneNumberHelper.digitsOnly(trimmed)
            byAccount.filter { contact ->
                contact.displayName.lowercase(Locale.ROOT).contains(lower) ||
                    contact.phoneNumbers.any { num ->
                        num.contains(trimmed, ignoreCase = true) ||
                            (queryDigits.isNotEmpty() &&
                                PhoneNumberHelper.digitsOnly(num).contains(queryDigits))
                    } ||
                    (queryDigits.isNotEmpty() &&
                        PhoneNumberHelper.textToT9Digits(contact.displayName).contains(queryDigits))
            }
        }

        val favorites = if (trimmed.isEmpty()) {
            filtered.filter { it.isStarred }
        } else {
            emptyList()
        }

        val grouped = LinkedHashMap<String, MutableList<ContactSummary>>()
        for (contact in filtered) {
            grouped.getOrPut(contact.sortLetter) { mutableListOf() }.add(contact)
        }

        return DerivedSections(
            favorites = favorites,
            sections = grouped,
            availableLetters = grouped.keys.toList()
        )
    }

    class Factory(
        private val contactsRepository: ContactsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ContactsViewModel(contactsRepository) as T
        }
    }
}
