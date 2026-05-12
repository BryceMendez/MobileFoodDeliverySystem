package com.example.myfirstapp.data.model

import com.google.firebase.firestore.DocumentSnapshot

data class UserProfile(
    val uid: String = "",
    val email: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val phone: String = "",
    val role: String = Roles.CUSTOMER,
    val branchId: String? = null,
    val active: Boolean = true
) {
    val displayName: String
        get() = "$firstName $lastName".trim().ifEmpty { email }

    companion object {
        fun fromSnapshot(snap: DocumentSnapshot): UserProfile? {
            if (!snap.exists()) return null
            return UserProfile(
                uid = snap.id,
                email = snap.getString("email") ?: "",
                firstName = snap.getString("firstName") ?: "",
                lastName = snap.getString("lastName") ?: "",
                phone = snap.getString("phone") ?: "",
                role = Roles.normalize(snap.getString("role")),
                branchId = snap.getString("branchId"),
                active = snap.getBoolean("active") ?: true
            )
        }
    }
}
