package com.security.zarpay.repository

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TrustedDevice(val id: String, val name: String, val lastSeen: Long, val isThis: Boolean)
data class LinkedBank(val id: String, val name: String, val last4: String)

class ProfileRepository {
    private val db = FirebaseFirestore.getInstance()
    private fun user(uid: String) = db.collection("users").document(uid)

    // ---------- Devices ----------
    @SuppressLint("HardwareIds")
    private fun deviceId(ctx: Context): String =
        Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"

    suspend fun registerAndListDevices(uid: String, ctx: Context): List<TrustedDevice> {
        val me = deviceId(ctx)
        user(uid).collection("devices").document(me).set(
            mapOf(
                "name" to "${Build.MANUFACTURER} ${Build.MODEL}",
                "lastSeen" to System.currentTimeMillis()
            ), SetOptions.merge()
        ).await()
        return user(uid).collection("devices").get().await().documents.map {
            TrustedDevice(
                it.id, it.getString("name") ?: "Unknown device",
                it.getLong("lastSeen") ?: 0L, it.id == me
            )
        }
    }

    suspend fun removeDevice(uid: String, id: String) {
        user(uid).collection("devices").document(id).delete().await()
    }

    // ---------- Banks ----------
    suspend fun banks(uid: String): List<LinkedBank> =
        user(uid).collection("banks").get().await().documents.map {
            LinkedBank(it.id, it.getString("name") ?: "", it.getString("last4") ?: "")
        }

    suspend fun addBank(uid: String, name: String, last4: String) {
        user(uid).collection("banks").add(mapOf("name" to name, "last4" to last4)).await()
    }

    suspend fun removeBank(uid: String, id: String) {
        user(uid).collection("banks").document(id).delete().await()
    }

    // ---------- Cards ----------
    suspend fun allCardsFrozen(uid: String): Boolean {
        val docs = user(uid).collection("cards").get().await().documents
        return docs.isNotEmpty() && docs.all { it.getBoolean("frozen") == true }
    }

    suspend fun freezeAllCards(uid: String, frozen: Boolean) {
        user(uid).collection("cards").get().await().documents.forEach {
            it.reference.update("frozen", frozen).await()
        }
    }

    // ---------- Statement (text) ----------
    suspend fun statement(uid: String): String {
        val sent = db.collection("transactions").whereEqualTo("from", uid).get().await().documents
        val got = db.collection("transactions").whereEqualTo("to", uid).get().await().documents
        val fmt = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault())
        val rows = (sent.map { Triple(it, "Sent", it.getString("to")) } +
                got.map { Triple(it, "Received", it.getString("from")) })
            .sortedByDescending { it.first.getLong("ts") ?: 0L }
        val sb = StringBuilder("ZarPay statement\n\nDate | Type | Amount | Other party\n")
        if (rows.isEmpty()) sb.append("No transactions yet\n")
        rows.forEach { (d, type, other) ->
            sb.append("${fmt.format(Date(d.getLong("ts") ?: 0L))} | $type | Rs ${d.getDouble("amount") ?: 0.0} | ${other ?: "-"}\n")
        }
        return sb.toString()
    }
}