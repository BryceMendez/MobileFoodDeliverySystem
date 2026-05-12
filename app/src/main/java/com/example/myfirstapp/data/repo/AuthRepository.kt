package com.example.myfirstapp.data.repo

import com.example.myfirstapp.data.UserSession
import com.example.myfirstapp.data.model.Roles
import com.example.myfirstapp.data.model.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

/** Wraps FirebaseAuth + the `users/{uid}` profile document. */
class AuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val users = db.collection("users")

    suspend fun signInAndLoadProfile(email: String, password: String): UserProfile {
        val res = auth.signInWithEmailAndPassword(email.trim(), password).await()
        val uid = res.user?.uid ?: error("Sign-in returned no user")
        val profile = loadProfile(uid)
            ?: error("Account profile not found. Contact support.")
        if (!profile.active) {
            auth.signOut()
            error("Your account has been deactivated.")
        }
        UserSession.set(profile)
        return profile
    }

    /** Customer self sign-up. Staff/rider/admin must be created by an admin via Cloud Functions. */
    suspend fun signUpCustomer(
        email: String,
        password: String,
        firstName: String,
        lastName: String,
        phone: String
    ): UserProfile {
        val res = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val uid = res.user?.uid ?: error("Sign-up failed")
        val profile = UserProfile(
            uid = uid,
            email = email.trim(),
            firstName = firstName.trim(),
            lastName = lastName.trim(),
            phone = phone.trim(),
            role = Roles.CUSTOMER,
            branchId = null,
            active = true
        )
        users.document(uid).set(
            mapOf(
                "email" to profile.email,
                "firstName" to profile.firstName,
                "lastName" to profile.lastName,
                "phone" to profile.phone,
                "role" to profile.role,
                "branchId" to profile.branchId,
                "active" to profile.active,
                "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        ).await()
        UserSession.set(profile)
        return profile
    }

    suspend fun loadProfile(uid: String): UserProfile? {
        val snap = users.document(uid).get().await()
        return UserProfile.fromSnapshot(snap)
    }

    suspend fun loadCurrentProfile(): UserProfile? {
        val uid = auth.currentUser?.uid ?: return null
        val profile = loadProfile(uid)
        UserSession.set(profile)
        return profile
    }

    fun signOut() {
        UserSession.clear()
        auth.signOut()
    }
}
