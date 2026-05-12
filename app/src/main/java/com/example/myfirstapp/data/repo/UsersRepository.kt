package com.example.myfirstapp.data.repo

import com.example.myfirstapp.data.model.Roles
import com.example.myfirstapp.data.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.tasks.await

class UsersRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val users = db.collection("users")

    fun listenByRole(role: String, onChange: (List<UserProfile>) -> Unit, onError: (Throwable) -> Unit = {}): ListenerRegistration =
        users.whereEqualTo("role", role).addSnapshotListener { snap, err ->
            if (err != null) {
                onError(err)
                return@addSnapshotListener
            }
            onChange(snap?.documents?.mapNotNull { UserProfile.fromSnapshot(it) } ?: emptyList())
        }

    fun listenStaffByBranch(branchId: String, onChange: (List<UserProfile>) -> Unit, onError: (Throwable) -> Unit = {}): ListenerRegistration =
        users.whereEqualTo("role", Roles.STAFF).whereEqualTo("branchId", branchId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    onError(err)
                    return@addSnapshotListener
                }
                onChange(snap?.documents?.mapNotNull { UserProfile.fromSnapshot(it) } ?: emptyList())
            }

    suspend fun get(uid: String): UserProfile? {
        val snap = users.document(uid).get().await()
        return UserProfile.fromSnapshot(snap)
    }

    suspend fun setActive(uid: String, active: Boolean) {
        users.document(uid).update("active", active).await()
    }

    suspend fun assignBranch(uid: String, branchId: String?) {
        users.document(uid).update("branchId", branchId).await()
    }

    suspend fun updateRole(uid: String, role: String) {
        users.document(uid).update("role", Roles.normalize(role)).await()
    }
}
