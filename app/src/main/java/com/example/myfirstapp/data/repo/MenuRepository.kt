package com.example.myfirstapp.data.repo

import com.example.myfirstapp.data.model.BranchMenuAvailability
import com.example.myfirstapp.data.model.MenuItem
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.tasks.await

class MenuRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val items = db.collection("menuItems")

    fun listenAll(onChange: (List<MenuItem>) -> Unit, onError: (Throwable) -> Unit = {}): ListenerRegistration =
        items.orderBy("name").addSnapshotListener { snap, err ->
            if (err != null) {
                onError(err)
                return@addSnapshotListener
            }
            onChange(snap?.documents?.map { MenuItem.fromSnapshot(it) } ?: emptyList())
        }

    fun listenActive(onChange: (List<MenuItem>) -> Unit, onError: (Throwable) -> Unit = {}): ListenerRegistration =
        items.whereEqualTo("isActive", true).addSnapshotListener { snap, err ->
            if (err != null) {
                onError(err)
                return@addSnapshotListener
            }
            onChange(snap?.documents?.map { MenuItem.fromSnapshot(it) } ?: emptyList())
        }

    suspend fun create(item: MenuItem): String {
        val ref = items.document()
        ref.set(
            mapOf(
                "name" to item.name,
                "description" to item.description,
                "price" to item.price,
                "category" to item.category,
                "imageUrl" to item.imageUrl,
                "isActive" to item.isActive,
                "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
            )
        ).await()
        return ref.id
    }

    suspend fun update(item: MenuItem) {
        items.document(item.id).update(
            mapOf(
                "name" to item.name,
                "description" to item.description,
                "price" to item.price,
                "category" to item.category,
                "imageUrl" to item.imageUrl,
                "isActive" to item.isActive,
                "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun setActive(itemId: String, active: Boolean) {
        items.document(itemId).update("isActive", active).await()
    }

    fun listenBranchAvailability(
        branchId: String,
        onChange: (Map<String, BranchMenuAvailability>) -> Unit,
        onError: (Throwable) -> Unit = {}
    ): ListenerRegistration =
        db.collection("branches").document(branchId).collection("menu")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    onError(err)
                    return@addSnapshotListener
                }
                val map = snap?.documents?.associate { doc ->
                    doc.id to BranchMenuAvailability.fromSnapshot(doc)
                } ?: emptyMap()
                onChange(map)
            }

    suspend fun setBranchItemAvailability(branchId: String, menuItemId: String, available: Boolean) {
        db.collection("branches").document(branchId).collection("menu").document(menuItemId)
            .set(mapOf("available" to available), com.google.firebase.firestore.SetOptions.merge())
            .await()
    }
}
