package com.security.zarpay.repository

import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

class TransferRepository {

    private val db = FirebaseFirestore.getInstance()

    // Paisa A se katke B ko jata hai (atomic: ya dono update, ya koi nahi)
    suspend fun send(
        fromUid: String,
        toUid: String,
        amount: Double,
        score: Int,
        reasons: List<String>
    ): Result<String> = try {
        val id = db.runTransaction { t ->
            val fromRef = db.collection("users").document(fromUid)
            val toRef = db.collection("users").document(toUid)

            // Firestore rule: pehle saare reads, phir writes
            val fromBal = t.get(fromRef).getDouble("balance") ?: 0.0
            val toBal = t.get(toRef).getDouble("balance") ?: 0.0

            if (fromBal < amount) throw IllegalStateException("Balance kam hai")

            t.set(fromRef, mapOf("balance" to fromBal - amount), SetOptions.merge())
            t.set(toRef, mapOf("balance" to toBal + amount), SetOptions.merge())

            val txRef = db.collection("transactions").document()
            t.set(
                txRef, mapOf(
                    "from" to fromUid,
                    "to" to toUid,
                    "amount" to amount,
                    "risk" to score,
                    "reasons" to reasons,
                    "ts" to System.currentTimeMillis()
                )
            )
            txRef.id
        }.await()
        Result.success(id)
    } catch (e: Exception) {
        Result.failure(e)
    }

    // User ka average amount aur pichhle 60 sec ke transactions (FraudMonitor ke liye)
    suspend fun getStats(uid: String): Pair<Double, Int> {
        val docs = db.collection("transactions")
            .whereEqualTo("from", uid)
            .get().await().documents

        val amounts = docs.mapNotNull { it.getDouble("amount") }
        val avg = if (amounts.isEmpty()) 0.0 else amounts.average()

        val oneMinAgo = System.currentTimeMillis() - 60_000
        val recent = docs.count { (it.getLong("ts") ?: 0L) > oneMinAgo }
        return Pair(avg, recent)
    }

    // Device B pe live notification (sirf NAYE transactions)
    fun listenIncoming(
        myUid: String,
        onNew: (Double, String) -> Unit
    ): ListenerRegistration {
        val startTime = System.currentTimeMillis()

        return db.collection("transactions")
            .whereEqualTo("to", myUid)
            .addSnapshotListener { snap, _ ->
                snap?.documentChanges
                    ?.filter { it.type == DocumentChange.Type.ADDED }
                    ?.forEach {
                        val ts = it.document.getLong("ts") ?: 0L
                        if (ts >= startTime) {
                            onNew(
                                it.document.getDouble("amount") ?: 0.0,
                                it.document.getString("from") ?: ""
                            )
                        }
                    }
            }
    }
}