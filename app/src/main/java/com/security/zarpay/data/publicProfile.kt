package com.security.zarpay.data

import android.util.Log
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.FirebaseDatabase.getInstance

data class PublicProfile(
    val name: String = "",
    val nameLower: String = "",
    val phoneLast4: String = ""
)
fun savePublicProfile(uid: String, name: String, phone: String) {
    val profile = PublicProfile(
        name = name.trim(),
        nameLower = name.trim().lowercase(),
        phoneLast4 = phone.takeLast(4)
    )

    getInstance()
        .getReference("publicProfile")
        .child(uid)
        .setValue(profile)
        .addOnSuccessListener { Log.d("ZarPay", "publicProfile saved") }
        .addOnFailureListener { Log.e("ZarPay", "publicProfile failed", it) }
}
