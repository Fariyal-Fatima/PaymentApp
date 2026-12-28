package com.security.zarpay.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

data class CardDoc(
    val id: String,
    val last4: String,
    val brand: String,
    val expiry: String,
    val balance: Double,
    val frozen: Boolean
)

class CardRepository {
    private val db = FirebaseFirestore.getInstance()

    private fun cardsOf(uid: String) =
        db.collection("users").document(uid).collection("cards")

    suspend fun addCard(
        uid: String, last4: String, brand: String, expiry: String, balance: Double
    ): Result<String> = try {
        val ref = cardsOf(uid).document()
        ref.set(
            mapOf(
                "last4" to last4, "brand" to brand, "expiry" to expiry,
                "balance" to balance, "frozen" to false
            )
        ).await()
        Result.success(ref.id)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun getCards(uid: String): List<CardDoc> =
        cardsOf(uid).get().await().documents.map {
            CardDoc(
                id = it.id,
                last4 = it.getString("last4") ?: "",
                brand = it.getString("brand") ?: "CARD",
                expiry = it.getString("expiry") ?: "",
                balance = it.getDouble("balance") ?: 0.0,
                frozen = it.getBoolean("frozen") ?: false
            )
        }

    suspend fun setFrozen(uid: String, cardId: String, frozen: Boolean) {
        cardsOf(uid).document(cardId).update("frozen", frozen).await()
    }

    // Paisa SIRF is card ke balance se katega
    suspend fun sendFromCard(
        uid: String, cardId: String, toUid: String, amount: Double,
        score: Int, reasons: List<String>
    ): Result<String> = try {
        val cardRef = cardsOf(uid).document(cardId)
        val toRef = db.collection("users").document(toUid)

        val txId = db.runTransaction { t ->
            val card = t.get(cardRef)
            val toBal = t.get(toRef).getDouble("balance") ?: 0.0

            if (card.getBoolean("frozen") == true) throw IllegalStateException("Card frozen hai")
            val bal = card.getDouble("balance") ?: 0.0
            if (bal < amount) throw IllegalStateException("Is card mein balance kam hai")

            t.update(cardRef, "balance", bal - amount)
            t.set(toRef, mapOf("balance" to toBal + amount), SetOptions.merge())

            val txRef = db.collection("transactions").document()
            t.set(
                txRef, mapOf(
                    "from" to uid, "to" to toUid, "amount" to amount,
                    "cardId" to cardId, "risk" to score, "reasons" to reasons,
                    "ts" to System.currentTimeMillis()
                )
            )
            txRef.id
        }.await()
        Result.success(txId)
    } catch (e: Exception) {
        Result.failure(e)
    }
}