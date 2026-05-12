package com.example.myfirstapp.staff

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.myfirstapp.R
import com.example.myfirstapp.data.UserSession
import com.example.myfirstapp.data.model.Order
import com.example.myfirstapp.data.model.OrderStatus
import com.example.myfirstapp.data.model.OrderType
import com.example.myfirstapp.data.repo.OrdersRepository
import com.example.myfirstapp.rider.SelectRiderFragment
import com.google.android.material.button.MaterialButton
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch

/**
 * Staff order detail screen. Listens to a single order in realtime and exposes
 * the available status transitions (preparing -> ready -> assign rider).
 */
class PreparingOrderFragment : Fragment() {

    companion object {
        private const val ARG_ORDER_ID = "arg_order_id"

        fun newInstance(orderId: String): PreparingOrderFragment =
            PreparingOrderFragment().apply {
                arguments = Bundle().apply { putString(ARG_ORDER_ID, orderId) }
            }
    }

    private val ordersRepo = OrdersRepository()
    private var listener: ListenerRegistration? = null
    private var orderId: String = ""
    private var current: Order? = null

    private lateinit var tvOrderId: TextView
    private lateinit var tvCustomer: TextView
    private lateinit var tvStatus: TextView
    private lateinit var llItems: LinearLayout
    private lateinit var btnPrimary: MaterialButton
    private lateinit var btnCancel: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        orderId = arguments?.getString(ARG_ORDER_ID) ?: ""
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val ctx = requireContext()
        val root = ScrollView(ctx).apply { setBackgroundColor(Color.parseColor("#F5F5F5")) }
        val column = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }

        tvOrderId = TextView(ctx).apply {
            textSize = 22f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#1A1A1A"))
        }
        column.addView(tvOrderId)

        tvCustomer = TextView(ctx).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#666666"))
            setPadding(0, dp(4), 0, dp(8))
        }
        column.addView(tvCustomer)

        tvStatus = TextView(ctx).apply {
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#800000"))
            setPadding(0, 0, 0, dp(12))
        }
        column.addView(tvStatus)

        column.addView(TextView(ctx).apply {
            text = "Items"
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#1A1A1A"))
        })

        llItems = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        column.addView(llItems)

        btnPrimary = MaterialButton(ctx).apply {
            text = "Start Preparing"
            setBackgroundColor(Color.parseColor("#800000"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(16), 0, dp(8)) }
        }
        column.addView(btnPrimary)

        btnCancel = MaterialButton(ctx).apply {
            text = "Cancel Order"
            setTextColor(Color.parseColor("#BE1028"))
            setBackgroundColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        column.addView(btnCancel)

        root.addView(column)
        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (orderId.isBlank()) {
            Toast.makeText(requireContext(), "Missing order id", Toast.LENGTH_SHORT).show()
            parentFragmentManager.popBackStack()
            return
        }
        listener = ordersRepo.listenById(orderId, { order ->
            current = order
            if (order != null) bind(order)
        })

        btnPrimary.setOnClickListener {
            val order = current ?: return@setOnClickListener
            handlePrimary(order)
        }
        btnCancel.setOnClickListener {
            val order = current ?: return@setOnClickListener
            transition(order, OrderStatus.CANCELLED, "Cancelled by staff")
        }
    }

    private fun bind(order: Order) {
        val ctx = context ?: return
        tvOrderId.text = "#${order.id.takeLast(6).uppercase()}"
        tvCustomer.text = "${order.customerName} • ${order.type}"
        tvStatus.text = "Status: ${order.status}"

        llItems.removeAllViews()
        order.items.forEach { line ->
            llItems.addView(TextView(ctx).apply {
                text = "${line.qty}× ${line.name}"
                setTextColor(Color.parseColor("#1A1A1A"))
            })
            if (line.note.isNotBlank()) {
                llItems.addView(TextView(ctx).apply {
                    text = line.note
                    setTextColor(Color.parseColor("#BE1028"))
                    textSize = 12f
                    setPadding(dp(16), 0, 0, 0)
                })
            }
        }
        llItems.addView(TextView(ctx).apply {
            text = "Total: ₱%.2f".format(order.total)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#800000"))
            setPadding(0, dp(8), 0, dp(4))
        })
        if (order.deliveryAddress.isNotBlank()) {
            llItems.addView(TextView(ctx).apply {
                text = "Deliver to: ${order.deliveryAddress}"
                setTextColor(Color.parseColor("#666666"))
                textSize = 12f
            })
        }

        btnPrimary.text = when (order.status) {
            OrderStatus.PENDING -> "Start Preparing"
            OrderStatus.PREPARING -> "Mark Ready"
            OrderStatus.READY -> if (order.type == OrderType.DELIVERY) "Assign Rider" else "Mark Delivered"
            OrderStatus.ASSIGNED -> "Awaiting Rider"
            OrderStatus.PICKED_UP -> "Out for Delivery"
            OrderStatus.DELIVERED -> "Delivered"
            OrderStatus.CANCELLED -> "Cancelled"
            else -> order.status
        }
        btnPrimary.isEnabled = order.status == OrderStatus.PENDING ||
            order.status == OrderStatus.PREPARING ||
            order.status == OrderStatus.READY
        btnCancel.visibility = if (
            order.status == OrderStatus.PENDING ||
            order.status == OrderStatus.PREPARING ||
            order.status == OrderStatus.READY
        ) View.VISIBLE else View.GONE
    }

    private fun handlePrimary(order: Order) {
        when (order.status) {
            OrderStatus.PENDING -> transition(order, OrderStatus.PREPARING, "Start preparing")
            OrderStatus.PREPARING -> transition(order, OrderStatus.READY, "Order ready")
            OrderStatus.READY -> {
                if (order.type == OrderType.DELIVERY) {
                    parentFragmentManager.beginTransaction()
                        .replace(R.id.fragment_container, SelectRiderFragment.newInstance(order.id))
                        .addToBackStack(null)
                        .commit()
                } else {
                    transition(order, OrderStatus.DELIVERED, "Order picked up by customer")
                }
            }
            else -> Unit
        }
    }

    private fun transition(order: Order, toStatus: String, note: String) {
        val staffUid = UserSession.uid ?: return
        btnPrimary.isEnabled = false
        lifecycleScope.launch {
            runCatching {
                ordersRepo.transition(
                    orderId = order.id,
                    toStatus = toStatus,
                    actorUid = staffUid,
                    actorRole = "STAFF",
                    extraFields = if (toStatus == OrderStatus.PREPARING) mapOf("staffUid" to staffUid) else emptyMap(),
                    note = note
                )
            }.onFailure {
                Toast.makeText(requireContext(), it.message ?: "Update failed", Toast.LENGTH_LONG).show()
                btnPrimary.isEnabled = true
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        listener?.remove()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
