package com.example.myfirstapp.data.repo

import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await

/**
 * Thin wrapper around Firebase Cloud Functions used for privileged admin actions
 * that cannot be safely performed by the client (e.g., creating staff/rider accounts).
 */
class AdminFunctions(
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance()
) {
    /**
     * Creates a Firebase Auth account with the given role + branchId, sets custom claims,
     * and writes the user profile document. Returns the new user's uid.
     */
    suspend fun createUserWithRole(
        email: String,
        password: String,
        firstName: String,
        lastName: String,
        phone: String,
        role: String,
        branchId: String? = null
    ): String {
        val data = hashMapOf<String, Any?>(
            "email" to email,
            "password" to password,
            "firstName" to firstName,
            "lastName" to lastName,
            "phone" to phone,
            "role" to role,
            "branchId" to branchId
        )
        val res = functions.getHttpsCallable("createUserWithRole").call(data).await()
        @Suppress("UNCHECKED_CAST")
        val map = res.data as? Map<String, Any?> ?: error("Unexpected response from createUserWithRole")
        return (map["uid"] as? String) ?: error("createUserWithRole did not return a uid")
    }

    suspend fun setUserActive(uid: String, active: Boolean) {
        functions.getHttpsCallable("setUserActive")
            .call(mapOf("uid" to uid, "active" to active))
            .await()
    }
}
