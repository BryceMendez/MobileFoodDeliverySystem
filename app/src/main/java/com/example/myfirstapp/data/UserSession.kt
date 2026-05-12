package com.example.myfirstapp.data

import com.example.myfirstapp.data.model.UserProfile
import com.google.firebase.auth.FirebaseAuth

/**
 * Lightweight in-memory cache of the currently signed-in user's profile.
 * Loaded after FirebaseAuth sign-in and consumed by role-based UI routing.
 */
object UserSession {
    @Volatile
    var profile: UserProfile? = null
        private set

    fun set(profile: UserProfile?) {
        this.profile = profile
    }

    fun clear() {
        profile = null
    }

    val uid: String?
        get() = FirebaseAuth.getInstance().currentUser?.uid

    val role: String?
        get() = profile?.role

    val branchId: String?
        get() = profile?.branchId

    fun isSignedIn(): Boolean = FirebaseAuth.getInstance().currentUser != null
}
