package com.example.myfirstapp.data.repo

import com.example.myfirstapp.data.model.Order
import com.example.myfirstapp.data.model.OrderLineItem
import com.example.myfirstapp.data.model.OrderStatus
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

class OrdersRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val orders = db.collection("orders")

    suspend fun create(order: Order): String {
        val ref = orders.document()
        val data = hashMapOf<String, Any?>(
            "branchId" to order.branchId,
            "branchName" to order.branchName,
            "customerUid" to order.customerUid,
            "customerName" to order.customerName,
            "customerPhone" to order.customerPhone,
            "items" to order.items.map { it.toMap() },
            "total" to order.total,
            "type" to order.type,
            "status" to OrderStatus.PENDING,
            "deliveryAddress" to order.deliveryAddress,
            "notes" to order.notes,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        ref.set(data).await()
        writeEvent(ref.id, fromStatus = null, toStatus = OrderStatus.PENDING, actorUid = order.customerUid, actorRole = "CUSTOMER")
        return ref.id
    }

    fun listenById(orderId: String, onChange: (Order?) -> Unit, onError: (Throwable) -> Unit = {}): ListenerRegistration =
        orders.document(orderId).addSnapshotListener { snap, err ->
            if (err != null) {
                onError(err)
                return@addSnapshotListener
            }
            onChange(if (snap != null && snap.exists()) Order.fromSnapshot(snap) else null)
        }

    fun listenAll(onChange: (List<Order>) -> Unit, onError: (Throwable) -> Unit = {}): ListenerRegistration =
        orders.orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    onError(err)
                    return@addSnapshotListener
                }
                onChange(snap?.documents?.map { Order.fromSnapshot(it) } ?: emptyList())
            }

    fun listenByBranch(branchId: String, onChange: (List<Order>) -> Unit, onError: (Throwable) -> Unit = {}): ListenerRegistration =
        orders.whereEqualTo("branchId", branchId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    onError(err)
                    return@addSnapshotListener
                }
                onChange(snap?.documents?.map { Order.fromSnapshot(it) } ?: emptyList())
            }

    fun listenByCustomer(customerUid: String, onChange: (List<Order>) -> Unit, onError: (Throwable) -> Unit = {}): ListenerRegistration =
        orders.whereEqualTo("customerUid", customerUid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    onError(err)
                    return@addSnapshotListener
                }
                onChange(snap?.documents?.map { Order.fromSnapshot(it) } ?: emptyList())
            }

    fun listenByRider(riderUid: String, onChange: (List<Order>) -> Unit, onError: (Throwable) -> Unit = {}): ListenerRegistration =
        orders.whereEqualTo("riderUid", riderUid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    onError(err)
                    return@addSnapshotListener
                }
                onChange(snap?.documents?.map { Order.fromSnapshot(it) } ?: emptyList())
            }

    /**
     * Allowed transitions:
     *  PENDING -> PREPARING (staff)
     *  PREPARING -> READY (staff)
     *  READY -> ASSIGNED (staff with riderUid)
     *  ASSIGNED -> PICKED_UP (rider)
     *  PICKED_UP -> DELIVERED (rider)
     *  PENDING/PREPARING/READY -> CANCELLED (staff/admin)
     */
    suspend fun transition(
        orderId: String,
        toStatus: String,
        actorUid: String,
        actorRole: String,
        extraFields: Map<String, Any?> = emptyMap(),
        note: String = ""
    ) {
        val ref = orders.document(orderId)
        val current = ref.get().await()
        val fromStatus = current.getString("status") ?: OrderStatus.PENDING
        validateTransition(fromStatus, toStatus, actorRole)

        val update = hashMapOf<String, Any?>(
            "status" to toStatus,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        update.putAll(extraFields)
        ref.update(update).await()
        writeEvent(orderId, fromStatus, toStatus, actorUid, actorRole, note)
    }

    suspend fun assignRider(orderId: String, staffUid: String, riderUid: String, riderName: String) {
        transition(
            orderId = orderId,
            toStatus = OrderStatus.ASSIGNED,
            actorUid = staffUid,
            actorRole = "STAFF",
            extraFields = mapOf(
                "staffUid" to staffUid,
                "riderUid" to riderUid,
                "riderName" to riderName
            ),
            note = "Rider assigned: $riderName"
        )
    }

    suspend fun riderAccept(orderId: String, riderUid: String) {
        transition(
            orderId = orderId,
            toStatus = OrderStatus.PICKED_UP,
            actorUid = riderUid,
            actorRole = "RIDER",
            note = "Rider picked up the order"
        )
    }

    suspend fun riderDecline(orderId: String, riderUid: String) {
        val ref = orders.document(orderId)
        ref.update(
            mapOf(
                "riderUid" to null,
                "riderName" to null,
                "status" to OrderStatus.READY,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        writeEvent(orderId, OrderStatus.ASSIGNED, OrderStatus.READY, riderUid, "RIDER", "Rider declined")
    }

    suspend fun riderDelivered(orderId: String, riderUid: String) {
        transition(
            orderId = orderId,
            toStatus = OrderStatus.DELIVERED,
            actorUid = riderUid,
            actorRole = "RIDER",
            note = "Order delivered"
        )
    }

    suspend fun cancel(orderId: String, actorUid: String, actorRole: String, reason: String = "") {
        transition(
            orderId = orderId,
            toStatus = OrderStatus.CANCELLED,
            actorUid = actorUid,
            actorRole = actorRole,
            note = if (reason.isBlank()) "Cancelled" else "Cancelled: $reason"
        )
    }

    private fun validateTransition(from: String, to: String, actorRole: String) {
        val allowedByRole: Map<String, Set<Pair<String, String>>> = mapOf(
            "STAFF" to setOf(
                OrderStatus.PENDING to OrderStatus.PREPARING,
                OrderStatus.PREPARING to OrderStatus.READY,
                OrderStatus.READY to OrderStatus.ASSIGNED,
                OrderStatus.READY to OrderStatus.DELIVERED, // pickup completed
                OrderStatus.PENDING to OrderStatus.CANCELLED,
                OrderStatus.PREPARING to OrderStatus.CANCELLED,
                OrderStatus.READY to OrderStatus.CANCELLED
            ),
            "RIDER" to setOf(
                OrderStatus.ASSIGNED to OrderStatus.PICKED_UP,
                OrderStatus.PICKED_UP to OrderStatus.DELIVERED
            ),
            "ADMIN" to OrderStatus.ALL.flatMap { f -> OrderStatus.ALL.map { t -> f to t } }.toSet(),
            "CUSTOMER" to setOf(
                OrderStatus.PENDING to OrderStatus.CANCELLED
            )
        )
        val allowed = allowedByRole[actorRole].orEmpty()
        require((from to to) in allowed) { "Transition $from -> $to not allowed for $actorRole" }
    }

    private suspend fun writeEvent(
        orderId: String,
        fromStatus: String?,
        toStatus: String,
        actorUid: String,
        actorRole: String,
        note: String = ""
    ) {
        orders.document(orderId).collection("events").add(
            mapOf(
                "fromStatus" to fromStatus,
                "toStatus" to toStatus,
                "actorUid" to actorUid,
                "actorRole" to actorRole,
                "note" to note,
                "at" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    companion object {
        fun calculateTotal(items: List<OrderLineItem>): Double = items.sumOf { it.subtotal }
    }
}
