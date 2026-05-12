package com.example.myfirstapp.data

import com.example.myfirstapp.data.model.MenuItem
import com.example.myfirstapp.data.model.OrderLineItem

/** Simple in-memory cart for the current customer session. */
object CartManager {
    private val lines = mutableMapOf<String, OrderLineItem>()
    var branchId: String? = null
        private set
    var branchName: String = ""
        private set

    fun setBranch(branchId: String, branchName: String) {
        if (this.branchId != null && this.branchId != branchId) {
            lines.clear()
        }
        this.branchId = branchId
        this.branchName = branchName
    }

    fun add(item: MenuItem, qty: Int = 1, note: String = "", priceOverride: Double? = null) {
        val price = priceOverride ?: item.price
        val existing = lines[item.id]
        if (existing == null) {
            lines[item.id] = OrderLineItem(
                menuItemId = item.id,
                name = item.name,
                price = price,
                qty = qty,
                note = note
            )
        } else {
            lines[item.id] = existing.copy(qty = existing.qty + qty, note = note.ifBlank { existing.note })
        }
    }

    fun setQty(menuItemId: String, qty: Int) {
        val existing = lines[menuItemId] ?: return
        if (qty <= 0) {
            lines.remove(menuItemId)
        } else {
            lines[menuItemId] = existing.copy(qty = qty)
        }
    }

    fun remove(menuItemId: String) {
        lines.remove(menuItemId)
    }

    fun clear() {
        lines.clear()
        branchId = null
        branchName = ""
    }

    fun lines(): List<OrderLineItem> = lines.values.toList()

    fun total(): Double = lines.values.sumOf { it.subtotal }

    fun count(): Int = lines.values.sumOf { it.qty }

    fun isEmpty(): Boolean = lines.isEmpty()
}
