package com.security.zarpay.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.security.zarpay.repository.TransactionItem
import com.security.zarpay.repository.TransactionRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn

class TransactionsViewModel(
    repo: TransactionRepository = TransactionRepository()
) : ViewModel() {

    val myUid: String = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()

    val transactions: StateFlow<List<TransactionItem>> =
        repo.observeTransactions(myUid)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}