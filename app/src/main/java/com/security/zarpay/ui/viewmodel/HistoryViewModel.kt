package com.security.zarpay.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.security.zarpay.repository.FirebaseRepository
import com.security.zarpay.ui.model.FirebaseTransaction
import com.security.zarpay.ui.model.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class HistoryUiState(
    val transactions: List<FirebaseTransaction> = emptyList(),
    val isLoading: Boolean = true
)
class HistoryViewModel : ViewModel() {
    private val repository = FirebaseRepository()
    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState

    fun loadData(userId: String) {
        viewModelScope.launch {
             repository.getTransactions(userId)

            .catch { e ->
                Log.e("ZarPay", "history flow error: ${e.message}", e)
            }.collect { list ->
                _uiState.value = HistoryUiState(
                    transactions = list.sortedByDescending { it.timestamp },
                    isLoading = false
                )
            }
        }
    }
}