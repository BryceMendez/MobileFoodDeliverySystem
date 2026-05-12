package com.example.myfirstapp.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot

object OrderStatus {
    const val PENDING = "PENDING"
    const val PREPARING = "PREPARING"
    const val READY = "READY"
    const val ASSIGNED = "ASSIGNED"
    const val PICKED_UP = "PICKED_UP"
    const val DELIVERED = "DELIVERED"
    const val CANCELLED = "CANCELLED"

    val ALL = listOf(PENDING, PREPARING, READY, ASSIGNED, PICKED_UP, DELIVERED, CANCELLED)

    fun isTerminal(s: String) = s == DELIVERED || s == CANCELLED

    fun customerLabel(s: String): String = when (s) {
        PENDING -> "Order placed"
        PREPARING -> "Being prepared"
        READY -> "Ready"
        ASSIGNED -> "Rider assigned"
        PICKED_UP -> "Out for delivery"
        DELIVERED -> "Delivered"
        CANCELLED -> "Cancelled"
        else -> s
    }
}

object OrderType {
    const val DELIVERY = "DELIVERY"
    const val PICKUP = "PICKUP"
}

data class OrderLineItem(
    val menuItemId: String = "",
    val name: String = "",
    val price: Double = 0.0,
    val qty: Int = 1,
    val note: String = ""
) {
    val subtotal: Double get() = price * qty

    fun toMap(): Map<String, Any> = mapOf(
        "menuItemId" to menuItemId,
        "name" to name,
        "price" to price,
        "qty" to qty,
        "note" to note
    )

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any?>): OrderLineItem = OrderLineItem(
            menuItemId = map["menuItemId"] as? String ?: "",
            name = map["name"] as? String ?: "",
            price = (map["price"] as? Number)?.toDouble() ?: 0.0,
            qty = (map["qty"] as? Number)?.toInt() ?: 1,
            note = map["note"] as? String ?: ""
        )
    }
}

data class Order(
    val id: String = "",
    val branchId: String = "",
    val branchName: String = "",
    val customerUid: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val items: List<OrderLineItem> = emptyList(),
    val total: Double = 0.0,
    val type: String = OrderType.DELIVERY,
    val status: String = OrderStatus.PENDING,
    val staffUid: String? = null,
    val riderUid: String? = null,
    val riderName: String? = null,
    val deliveryAddress: String = "",
    val notes: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val itemCount: Int get() = items.sumOf { it.qty }

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromSnapshot(snap: DocumentSnapshot): Order {
            val rawItems = snap.get("items") as? List<Map<String, Any?>> ?: emptyList()
            return Order(
                id = snap.id,
                branchId = snap.getString("branchId") ?: "",
                branchName = snap.getString("branchName") ?: "",
                customerUid = snap.getString("customerUid") ?: "",
                customerName = snap.getString("customerName") ?: "",
                customerPhone = snap.getString("customerPhone") ?: "",
                items = rawItems.map { OrderLineItem.fromMap(it) },
                total = snap.getDouble("total") ?: 0.0,
                type = snap.getString("type") ?: OrderType.DELIVERY,
                status = snap.getString("status") ?: OrderStatus.PENDING,
                staffUid = snap.getString("staffUid"),
                riderUid = snap.getString("riderUid"),
                riderName = snap.getString("riderName"),
                deliveryAddress = snap.getString("deliveryAddress") ?: "",
                notes = snap.getString("notes") ?: "",
                createdAt = snap.getTimestamp("createdAt"),
                updatedAt = snap.getTimestamp("updatedAt")
            )
        }
    }
}
