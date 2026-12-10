package com.security.zarpay.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.security.zarpay.ui.model.FirebaseUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.mindrot.jbcrypt.BCrypt

private const val MAX_ATTEMPTS = 3
private const val LOCK_DURATION_MS = 5 * 60 * 1000L   // 5 minutes

class AuthRepository {

    private val auth = FirebaseAuth.getInstance()
    private val database = FirebaseDatabase
        .getInstance("https://zarpay-91a2e-default-rtdb.asia-southeast1.firebasedatabase.app")
        .reference

    private suspend fun getServerTime(userId: String): Long {
        val ref = database.child("serverTime").child(userId)
        ref.setValue(ServerValue.TIMESTAMP).await()
        return ref.get().await().getValue(Long::class.java) ?: System.currentTimeMillis()
    }

    suspend fun signUp(
        name: String,
        email: String,
        password: String,
        mpin: String,
        phone: String
    ): Result<String> {
        // phone normalize: sirf 10 digits
        val cleanPhone = phone.filter { it.isDigit() }.takeLast(10)
        val cleanName = name.trim()

        if (cleanName.isEmpty()) {
            return Result.failure(Exception("Enter your full name"))
        }
        if (!Regex("^[6-9][0-9]{9}$").matches(cleanPhone)) {
            return Result.failure(Exception("Enter a valid 10-digit mobile number"))
        }

        return try {
            val authResult = auth.createUserWithEmailAndPassword(email, password).await()
            val userId = authResult.user?.uid ?: throw Exception("User ID not found")

            val initials = cleanName.split(" ")
                .mapNotNull { it.firstOrNull()?.uppercase() }
                .take(2)
                .joinToString("")

            val newUser = FirebaseUser(
                userId = userId,
                name = cleanName,
                initials = initials,
                phone = cleanPhone,
                bankName = "SBI",
                lastFour = (1111..9999).random().toString(),
                balance = 5_000_000L
            )

            val hashedMpin = withContext(Dispatchers.Default) {
                BCrypt.hashpw(mpin, BCrypt.gensalt())
            }

            // Ek hi multi-path update: ya to sab save hoga ya kuch nahi
            val updates = hashMapOf<String, Any>(
                "users/$userId" to newUser,
                "mpins/$userId" to hashedMpin,
                "publicProfile/$userId" to mapOf(
                    "name" to cleanName,                    // plain naam (search ke liye)
                    "nameLower" to cleanName.lowercase(),
                    "phoneLast4" to cleanPhone.takeLast(4)  // String
                ),
                "phoneIndex/$cleanPhone" to userId          // duplicate phone yahan fail hoga
            )

            try {
                database.updateChildren(updates).await()
            } catch (dbError: Exception) {
                // Database write fail hua (jaise phone pehle se registered):
                // auth account bhi hata do, warna login ho jayega par profile nahi hogi
                try {
                    auth.currentUser?.delete()?.await()
                } catch (_: Exception) {
                    auth.signOut()
                }
                throw Exception("Phone number already registered or signup failed. Try again.")
            }

            Result.success(userId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun login(email: String, password: String): Result<String> {
        return try {
            val authResult = auth.signInWithEmailAndPassword(email, password).await()
            val userId = authResult.user?.uid ?: throw Exception("User ID not found")

            // Purane users ke liye publicProfile/phoneIndex na ho to bana do
            ensurePublicProfile(userId)

            Result.success(userId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Purane users (jinke paas publicProfile nahi hai) ke liye login ke baad ek baar chalta hai.
     * Fail hone par login rokna nahi hai, isliye sab kuch try/catch me hai.
     */
    private suspend fun ensurePublicProfile(userId: String) {
        try {
            val existing = database.child("publicProfile").child(userId).get().await()
            if (existing.exists()) return

            val userSnap = database.child("users").child(userId).get().await()
            val name = userSnap.child("name").value?.toString()?.trim().orEmpty()
            val phone = userSnap.child("phone").value?.toString().orEmpty()
                .filter { it.isDigit() }.takeLast(10)

            // naam ya valid phone nahi hai to skip
            if (name.isEmpty() || !Regex("^[6-9][0-9]{9}$").matches(phone)) return

            val updates = hashMapOf<String, Any>(
                "publicProfile/$userId" to mapOf(
                    "name" to name,
                    "nameLower" to name.lowercase(),
                    "phoneLast4" to phone.takeLast(4)
                ),
                "phoneIndex/$phone" to userId
            )
            database.updateChildren(updates).await()
        } catch (_: Exception) {
            // ignore: ye sirf backfill hai, login chalna chahiye
        }
    }

    suspend fun verifyMpin(userId: String, enteredMpin: String): Result<Boolean> {
        return try {
            val lockRef = database.child("mpinLock").child(userId)
            val lockSnap = lockRef.get().await()
            val now = getServerTime(userId)
            val lockedUntil = lockSnap.child("lockedUntil").getValue(Long::class.java) ?: 0L
            if (lockedUntil > now) {
                val minsLeft = (lockedUntil - now) / 60_000 + 1
                return Result.failure(Exception("Too many wrong attempts. Try again in $minsLeft min"))
            }
            val snapshot = database.child("mpins").child(userId).get().await()
            val savedHashedMpin = snapshot.getValue(String::class.java)
            if (savedHashedMpin.isNullOrEmpty()) {
                return Result.failure(Exception("MPIN not set for this account"))
            }
            val isValid = withContext(Dispatchers.Default) {
                BCrypt.checkpw(enteredMpin, savedHashedMpin)
            }
            if (isValid) {
                lockRef.removeValue().await()
                return Result.success(true)
            }
            val attempts = (lockSnap.child("failedAttempts").getValue(Long::class.java) ?: 0L).toInt() + 1
            if (attempts >= MAX_ATTEMPTS) {
                lockRef.setValue(
                    mapOf("failedAttempts" to 0, "lockedUntil" to now + LOCK_DURATION_MS)
                ).await()
                Result.failure(Exception("Too many wrong attempts. Locked for 5 minutes"))
            } else {
                lockRef.child("failedAttempts").setValue(attempts).await()
                Result.failure(Exception("Incorrect MPIN. ${MAX_ATTEMPTS - attempts} attempts left"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getCurrentUserId(): String? {
        return auth.currentUser?.uid
    }

    fun logout() {
        auth.signOut()
    }
}