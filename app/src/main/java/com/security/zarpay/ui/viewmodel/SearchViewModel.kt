package com.security.zarpay.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.security.zarpay.repository.UserRepository
import com.security.zarpay.ui.model.SearchResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

sealed class SearchState {
    data object Idle : SearchState()
    data object Loading : SearchState()
    data object NotFound : SearchState()
    data class Results(val users: List<SearchResult>) : SearchState()
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(
    private val repo: UserRepository = UserRepository()
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query

    private val _state = MutableStateFlow<SearchState>(SearchState.Idle)
    val state: StateFlow<SearchState> = _state

    init {
        viewModelScope.launch {
            _query
                .debounce(350)
                .distinctUntilChanged()
                .collectLatest { q ->
                    if (q.isBlank()) {
                        _state.value = SearchState.Idle
                        return@collectLatest
                    }
                    _state.value = SearchState.Loading
                    val myUid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
                    val users = suspendCancellableCoroutine<List<SearchResult>> { cont ->
                        repo.searchUsers(q, myUid) { if (cont.isActive) cont.resume(it) }
                    }
                    _state.value =
                        if (users.isEmpty()) SearchState.NotFound else SearchState.Results(users)
                }
        }
    }

    fun onQueryChange(text: String) { _query.value = text }
}