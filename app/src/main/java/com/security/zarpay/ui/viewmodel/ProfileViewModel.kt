package com.security.zarpay.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.security.zarpay.repository.FirebaseRepository
import com.security.zarpay.ui.model.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

data class ProfileUiState(
    val user: FirebaseUser? = null,
    val transectionCount: Int =0,
    val sentThisMonth: Long = 0L,
    val isLoading: Boolean = true
)
class ProfileViewModel : ViewModel(){
    private val repository = FirebaseRepository()
    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState
    fun loadData(userId: String){
        viewModelScope.launch {
            combine(
                repository.getUserData(userId),
                repository.getTransactions(userId)
            ){
                user,transection ->
                val monthStart = LocalDate.now()
                    .withDayOfMonth(1)
                    .atStartOfDay(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
                val sent = transection
                    .filter{it.amount<0 && it.timestamp>=monthStart}
                    .sumOf { -it.amount }
                ProfileUiState(
                    user = user,
                    transectionCount = transection.size,
                    sentThisMonth = sent,
                    isLoading = false
                )
            }.catch { e ->
                Log.e("ZarPay", "flow error: ${e.message}", e)
            }.collect { state ->
                _uiState.value = state
            }
            }
        }
    }

