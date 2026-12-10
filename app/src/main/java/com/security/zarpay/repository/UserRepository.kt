package com.security.zarpay.repository

import android.util.Log
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.FirebaseDatabase
import com.security.zarpay.ui.model.SearchResult

class UserRepository {

    private val db = FirebaseDatabase
        .getInstance("https://zarpay-91a2e-default-rtdb.asia-southeast1.firebasedatabase.app")
        .reference

    private fun toSearchResult(uid: String, snap: DataSnapshot): SearchResult? {
        return try {
            SearchResult(
                uid = uid,
                name = snap.child("name").value?.toString() ?: "",
                phoneLast4 = snap.child("phoneLast4").value?.toString() ?: ""
            )
        } catch (e: Exception) {
            Log.e("ZarPaySearch", "bad entry $uid", e)
            null
        }
    }

    fun searchUsers(query: String, myUid: String, onResult: (List<SearchResult>) -> Unit) {
        Log.d("ZarPaySearch", "repo called: '$query', myUid=$myUid")

        val q = query.trim().lowercase()
        if (q.isEmpty()) return onResult(emptyList())

        val start = System.currentTimeMillis()

        if (q.length == 10 && q.all { it.isDigit() }) {
            // Mobile number se search: phoneIndex -> uid -> publicProfile
            Log.d("ZarPaySearch", "phone search start: '$q'")

            db.child("phoneIndex/$q").get()
                .addOnSuccessListener { snap ->
                    Log.d(
                        "ZarPaySearch",
                        "phoneIndex read took ${System.currentTimeMillis() - start} ms, exists=${snap.exists()}"
                    )

                    val uid = snap.value?.toString()
                    if (uid == null || uid == myUid) {
                        onResult(emptyList())
                        return@addOnSuccessListener
                    }

                    db.child("publicProfile/$uid").get()
                        .addOnSuccessListener { p ->
                            Log.d(
                                "ZarPaySearch",
                                "phone search total ${System.currentTimeMillis() - start} ms"
                            )
                            val result = if (p.exists()) toSearchResult(uid, p) else null
                            onResult(listOfNotNull(result))
                        }
                        .addOnFailureListener {
                            Log.e("ZarPaySearch", "publicProfile read FAILED", it)
                            onResult(emptyList())
                        }
                }
                .addOnFailureListener {
                    Log.e("ZarPaySearch", "phoneIndex read FAILED", it)
                    onResult(emptyList())
                }
        } else {
            // Naam se search: prefix match on nameLower
            Log.d("ZarPaySearch", "firebase query start: '$q'")

            db.child("publicProfile")
                .orderByChild("nameLower")
                .startAt(q)
                .endAt(q + "\uf8ff")
                .limitToFirst(10)
                .get()
                .addOnSuccessListener { snap ->
                    Log.d(
                        "ZarPaySearch",
                        "query '$q' took ${System.currentTimeMillis() - start} ms, results=${snap.childrenCount}"
                    )
                    Log.d(
                        "ZarPaySearch",
                        "keys=${snap.children.map { it.key }}, myUid=$myUid"
                    )

                    val list = snap.children.mapNotNull { c ->
                        val uid = c.key ?: return@mapNotNull null
                        if (uid == myUid) return@mapNotNull null
                        toSearchResult(uid, c)
                    }

                    Log.d("ZarPaySearch", "after filter: ${list.size}")
                    onResult(list)
                }
                .addOnFailureListener {
                    Log.e(
                        "ZarPaySearch",
                        "query '$q' FAILED after ${System.currentTimeMillis() - start} ms",
                        it
                    )
                    onResult(emptyList())
                }
        }
    }
}