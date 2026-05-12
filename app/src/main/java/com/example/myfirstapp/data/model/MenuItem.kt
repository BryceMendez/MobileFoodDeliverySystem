package com.example.myfirstapp.data.model

import com.google.firebase.firestore.DocumentSnapshot

data class MenuItem(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val price: Double = 0.0,
    val category: String = "",
    val imageUrl: String = "",
    val isActive: Boolean = true
) {
    companion object {
        fun fromSnapshot(snap: DocumentSnapshot): MenuItem = MenuItem(
            id = snap.id,
            name = snap.getString("name") ?: "",
            description = snap.getString("description") ?: "",
            price = snap.getDouble("price") ?: 0.0,
            category = snap.getString("category") ?: "",
            imageUrl = snap.getString("imageUrl") ?: "",
            isActive = snap.getBoolean("isActive") ?: true
        )
    }
}

data class BranchMenuAvailability(
    val menuItemId: String = "",
    val available: Boolean = true,
    val priceOverride: Double? = null
) {
    companion object {
        fun fromSnapshot(snap: DocumentSnapshot): BranchMenuAvailability =
            BranchMenuAvailability(
                menuItemId = snap.id,
                available = snap.getBoolean("available") ?: true,
                priceOverride = snap.getDouble("priceOverride")
            )
    }
}
