package com.example.myfirstapp.data.model

import com.google.firebase.firestore.DocumentSnapshot

data class Branch(
    val id: String = "",
    val name: String = "",
    val address: String = "",
    val isOpen: Boolean = true
) {
    companion object {
        fun fromSnapshot(snap: DocumentSnapshot): Branch = Branch(
            id = snap.id,
            name = snap.getString("name") ?: "",
            address = snap.getString("address") ?: "",
            isOpen = snap.getBoolean("isOpen") ?: false
        )
    }
}
