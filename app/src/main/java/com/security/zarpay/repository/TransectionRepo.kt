package com.security.zarpay.repository

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class TransactionItem(
    val id: String = "",
    val senderId: String = "",
    val receiverId: String = "",
    val receiverName: String = "",
    val timestamp: Long = 0L,
    val status: String = ""
)

class TransactionRepository {

    private val db = FirebaseDatabase
        .getInstance("https://zarpay-91a2e-default-rtdb.asia-southeast1.firebasedatabase.app")
        .reference

    fun observeTransactions(uid: String): Flow<List<TransactionItem>> = callbackFlow {
        val ref = db.child("transactions").child(uid)

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { c ->
                    TransactionItem(
                        id = c.key ?: return@mapNotNull null,
                        senderId = c.child("senderId").getValue(String::class.java) ?: "",
                        receiverId = c.child("receiverId").getValue(String::class.java) ?: "",
                        receiverName = listOf("receiverName", "name", "receiver")
                            .firstNotNullOfOrNull { key ->
                                c.child(key).getValue(String::class.java)?.takeIf { it.isNotBlank() }
                            } ?: "",
                        timestamp = (c.child("timestamp").value as? Number)?.toLong() ?: 0L,
                        status = c.child("status").getValue(String::class.java) ?: ""
                    )
                }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }

        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }
}