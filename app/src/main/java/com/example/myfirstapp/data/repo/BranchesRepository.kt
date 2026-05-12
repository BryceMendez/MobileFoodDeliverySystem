package com.example.myfirstapp.data.repo

import com.example.myfirstapp.data.model.Branch
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.tasks.await

class BranchesRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val col = db.collection("branches")

    fun listenAll(onChange: (List<Branch>) -> Unit, onError: (Throwable) -> Unit = {}): ListenerRegistration =
        col.orderBy("name").addSnapshotListener { snap, err ->
            if (err != null) {
                onError(err)
                return@addSnapshotListener
            }
            onChange(snap?.documents?.map { Branch.fromSnapshot(it) } ?: emptyList())
        }

    fun listenOpen(onChange: (List<Branch>) -> Unit, onError: (Throwable) -> Unit = {}): ListenerRegistration =
        col.whereEqualTo("isOpen", true).addSnapshotListener { snap, err ->
            if (err != null) {
                onError(err)
                return@addSnapshotListener
            }
            onChange(snap?.documents?.map { Branch.fromSnapshot(it) } ?: emptyList())
        }

    suspend fun get(branchId: String): Branch? {
        val snap = col.document(branchId).get().await()
        return if (snap.exists()) Branch.fromSnapshot(snap) else null
    }

    suspend fun create(name: String, address: String, isOpen: Boolean = true): String {
        val ref = col.document()
        ref.set(
            mapOf(
                "name" to name,
                "address" to address,
                "isOpen" to isOpen,
                "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
            )
        ).await()
        return ref.id
    }

    suspend fun update(branchId: String, name: String, address: String) {
        col.document(branchId).update(
            mapOf(
                "name" to name,
                "address" to address,
                "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun setOpen(branchId: String, isOpen: Boolean) {
        col.document(branchId).update(
            mapOf(
                "isOpen" to isOpen,
                "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
            )
        ).await()
    }
}
