package com.hyperdial.app.ui.recents

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hyperdial.app.data.model.CallHistoryEntry
import com.hyperdial.app.data.model.ContactSummary
import com.hyperdial.app.data.model.GroupedCallLog
import com.hyperdial.app.data.model.RecentsFilter
import com.hyperdial.app.data.model.T9MatchResult
import com.hyperdial.app.data.repository.CallLogRepository
import com.hyperdial.app.data.repository.ContactsRepository
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.PhoneNumberHelper
import com.hyperdial.app.data.util.PowerFeaturesStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class RecentsUiState(
    val allGroupedCalls: List<GroupedCallLog> = emptyList(),
    val filteredCalls: List<GroupedCallLog> = emptyList(),
    val matchingContacts: List<ContactSummary> = emptyList(),
    val searchQuery: String = "",
    val filter: RecentsFilter = RecentsFilter.ALL,
    val isLoading: Boolean = true,
    val isDialpadExpanded: Boolean = true,
    val dialQuery: String = "",
    val t9Matches: List<T9MatchResult> = emptyList(),
    val contactsCache: List<ContactSummary> = emptyList()
)

@OptIn(FlowPreview::class)
class RecentsViewModel(
    private val callLogRepository: CallLogRepository,
    private val contactsRepository: ContactsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(RecentsUiState())
    val uiState: StateFlow<RecentsUiState> = _uiState.asStateFlow()

    private var t9Job: Job? = null
    private var searchJob: Job? = null
    private var lastRefreshTimeMs = 0L

    init {
        refresh(force = true)
        observeSystemChanges()
    }

    private fun observeSystemChanges() {
        viewModelScope.launch {
            callLogRepository.observeCallLogChanges()
                .debounce(350L)
                .collect { loadCallLogs() }
        }
        viewModelScope.launch {
            contactsRepository.observeContactsChanges()
                .debounce(500L)
                .collect {
                    loadContacts()
                    loadCallLogs()
                }
        }
        viewModelScope.launch {
            combine(
                PowerFeaturesStore.vaultContactIds,
                PowerFeaturesStore.vaultNumbers,
                DialerPreferences.privateVaultEnabled
            ) { _, _, _ -> Unit }
                .collect {
                    val snap = _uiState.value
                    val filtered = withContext(Dispatchers.Default) {
                        filterCallLogs(snap.allGroupedCalls, snap.filter, snap.searchQuery)
                    }
                    _uiState.update { it.copy(filteredCalls = filtered) }
                    if (snap.dialQuery.isNotBlank()) {
                        computeT9Matches(snap.contactsCache, snap.dialQuery)
                    }
                    if (snap.searchQuery.isNotBlank()) {
                        updateSearchQuery(snap.searchQuery)
                    }
                }
        }
    }

    fun refresh(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastRefreshTimeMs < 2000L && !_uiState.value.isLoading) return
        lastRefreshTimeMs = now
        viewModelScope.launch {
            loadContacts()
            loadCallLogs()
        }
    }

    private suspend fun loadCallLogs() {
        val grouped = callLogRepository.getGroupedCallLogs()
        val stateSnap = _uiState.value
        val filtered = withContext(Dispatchers.Default) {
            filterCallLogs(grouped, stateSnap.filter, stateSnap.searchQuery)
        }
        _uiState.update { state ->
            state.copy(
                allGroupedCalls = grouped,
                filteredCalls = filtered,
                isLoading = false
            )
        }
    }

    private suspend fun loadContacts() {
        val contacts = contactsRepository.getContacts()
        _uiState.update { state -> state.copy(contactsCache = contacts) }
        val currentDial = _uiState.value.dialQuery
        if (currentDial.isNotBlank()) {
            computeT9Matches(contacts, currentDial)
        }
        val currentSearch = _uiState.value.searchQuery
        if (currentSearch.isNotBlank()) {
            updateSearchQuery(currentSearch)
        }
    }

    fun setFilter(filter: RecentsFilter) {
        val stateSnap = _uiState.value
        viewModelScope.launch {
            val filtered = withContext(Dispatchers.Default) {
                filterCallLogs(stateSnap.allGroupedCalls, filter, stateSnap.searchQuery)
            }
            _uiState.update { it.copy(filter = filter, filteredCalls = filtered) }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val snap = _uiState.value
            val (calls, contacts) = withContext(Dispatchers.Default) {
                val filteredCalls = filterCallLogs(snap.allGroupedCalls, snap.filter, query)
                val matchedContacts = if (query.isBlank()) {
                    emptyList()
                } else {
                    val q = query.trim().lowercase(Locale.ROOT)
                    val qDigits = PhoneNumberHelper.digitsOnly(query)
                    snap.contactsCache.filter { c ->
                        !isContactVaulted(c) && (
                            c.displayName.lowercase(Locale.ROOT).contains(q) ||
                                c.phoneNumbers.any { n ->
                                    n.contains(query, ignoreCase = true) ||
                                        (qDigits.isNotEmpty() && PhoneNumberHelper.digitsOnly(n).contains(qDigits))
                                }
                            )
                    }.take(12)
                }
                filteredCalls to matchedContacts
            }
            _uiState.update { it.copy(filteredCalls = calls, matchingContacts = contacts) }
        }
    }

    fun toggleDialpad() {
        _uiState.update { it.copy(isDialpadExpanded = !it.isDialpadExpanded) }
    }

    fun expandDialpadWithNumber(number: String) {
        val sanitized = PhoneNumberHelper.sanitizeForDialing(number)
        _uiState.update { it.copy(isDialpadExpanded = true, dialQuery = sanitized) }
        computeT9Matches(_uiState.value.contactsCache, sanitized)
    }

    fun collapseDialpad() {
        _uiState.update { it.copy(isDialpadExpanded = false) }
    }

    fun setDialQuery(value: String) {
        val updated = value.take(32)
        if (updated == _uiState.value.dialQuery) return
        _uiState.update { it.copy(dialQuery = updated) }
        computeT9Matches(_uiState.value.contactsCache, updated)
    }

    fun appendDialDigit(digit: String) {
        val updated = (_uiState.value.dialQuery + digit).take(32)
        _uiState.update { it.copy(dialQuery = updated) }
        computeT9Matches(_uiState.value.contactsCache, updated)
    }

    fun backspaceDialDigit() {
        val current = _uiState.value.dialQuery
        if (current.isEmpty()) return
        val updated = current.dropLast(1)
        _uiState.update { it.copy(dialQuery = updated) }
        computeT9Matches(_uiState.value.contactsCache, updated)
    }

    fun clearDialQuery() {
        t9Job?.cancel()
        _uiState.update { it.copy(dialQuery = "", t9Matches = emptyList()) }
    }

    private fun computeT9Matches(contacts: List<ContactSummary>, query: String) {
        t9Job?.cancel()
        if (query.isBlank()) {
            _uiState.update { it.copy(t9Matches = emptyList()) }
            return
        }
        t9Job = viewModelScope.launch {
            val matches = withContext(Dispatchers.Default) {
                val visible = contacts.filterNot(::isContactVaulted)
                PhoneNumberHelper.findT9Matches(visible, query)
            }
            _uiState.update { it.copy(t9Matches = matches) }
        }
    }

    fun getLastDialedNumber(): String? =
        _uiState.value.allGroupedCalls.firstOrNull()?.rawNumber

    fun deleteCallEntry(callId: Long) {
        viewModelScope.launch {
            callLogRepository.deleteCallLogEntry(callId)
            loadCallLogs()
        }
    }

    fun deleteAllCallsForEntry(entry: GroupedCallLog) {
        viewModelScope.launch {
            callLogRepository.deleteAllCallHistoryForContact(
                contactId = entry.contactId,
                fallbackNumber = entry.rawNumber
            )
            loadCallLogs()
        }
    }

    suspend fun loadBlockedHistoryForEntry(entry: GroupedCallLog): List<CallHistoryEntry> =
        callLogRepository.getBlockedCallHistoryForEntry(entry.contactId, entry.rawNumber)

    fun clearAllLogs() {
        viewModelScope.launch {
            callLogRepository.clearAllCallLogs()
            loadCallLogs()
        }
    }

    private fun isContactVaulted(contact: ContactSummary): Boolean {
        if (PowerFeaturesStore.isHiddenInVault(contact.id, contact.primaryNumber.orEmpty())) return true
        return contact.phoneNumbers.any { PowerFeaturesStore.isHiddenInVault(contact.id, it) }
    }

    private fun filterCallLogs(
        all: List<GroupedCallLog>,
        filter: RecentsFilter,
        query: String
    ): List<GroupedCallLog> {
        val visible = all.filterNot { entry ->
            PowerFeaturesStore.isHiddenInVault(entry.contactId, entry.rawNumber)
        }
        val byTab = when (filter) {
            RecentsFilter.ALL -> visible
            RecentsFilter.MISSED -> visible.filter { it.direction.isMissedOrRejected }
            RecentsFilter.OUTGOING -> visible.filter { it.direction == com.hyperdial.app.data.model.CallDirection.OUTGOING }
            RecentsFilter.ANSWERED -> visible.filter { it.direction == com.hyperdial.app.data.model.CallDirection.INCOMING }
            RecentsFilter.INTERNATIONAL -> visible.filter {
                com.hyperdial.app.telecom.InternationalCallRouter.classify(
                    rawNumber = it.rawNumber,
                    homeCountryIso = com.hyperdial.app.data.util.PhoneNumberHelper.defaultCountryIso,
                    routingMode = com.hyperdial.app.data.util.InternationalRoutingMode.ASK
                ).route == com.hyperdial.app.telecom.CallRoute.INTERNATIONAL
            }
            RecentsFilter.UNKNOWN -> visible.filter { !it.isSavedContact }
        }
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return byTab
        val lower = trimmed.lowercase(Locale.ROOT)
        val digits = PhoneNumberHelper.digitsOnly(trimmed)
        return byTab.filter { entry ->
            entry.displayName.lowercase(Locale.ROOT).contains(lower) ||
                entry.rawNumber.contains(trimmed, ignoreCase = true) ||
                entry.formattedNumber.contains(trimmed, ignoreCase = true) ||
                (digits.isNotEmpty() && PhoneNumberHelper.digitsOnly(entry.rawNumber).contains(digits))
        }
    }

    class Factory(
        private val callLogRepository: CallLogRepository,
        private val contactsRepository: ContactsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RecentsViewModel(callLogRepository, contactsRepository) as T
        }
    }
}
