package com.example.myfirstapp.rider

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.myfirstapp.data.UserSession
import com.example.myfirstapp.data.model.Order
import com.example.myfirstapp.data.model.OrderStatus
import com.example.myfirstapp.data.repo.OrdersRepository
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Rider home screen. Listens to orders assigned to this rider and exposes
 * accept / decline / picked-up / delivered actions.
 */
class RiderDashboard : Fragment() {

    companion object {
        private const val ARG_FILTER_COMPLETED = "filter_completed"

        fun newInstance(filterCompleted: Boolean = false): RiderDashboard =
            RiderDashboard().apply {
                arguments = Bundle().apply { putBoolean(ARG_FILTER_COMPLETED, filterCompleted) }
            }
    }

    private val ordersRepo = OrdersRepository()
    private var listener: ListenerRegistration? = null
    private lateinit var container: LinearLayout
    private lateinit var emptyState: TextView
    private val timeFmt = SimpleDateFormat("MMM d • h:mm a", Locale.getDefault())

    private var filterCompleted: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        filterCompleted = arguments?.getBoolean(ARG_FILTER_COMPLETED, false) ?: false
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val ctx = requireContext()
        val root = ScrollView(ctx).apply { setBackgroundColor(Color.parseColor("#F5F5F5")) }
        this.container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }

        this.container.addView(TextView(ctx).apply {
            text = if (filterCompleted) "Delivery History" else "Active Deliveries"
            textSize = 22f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#1A1A1A"))
        })

        emptyState = TextView(ctx).apply {
            text = if (filterCompleted) "No completed deliveries yet."
                else "No deliveries assigned right now."
            setTextColor(Color.parseColor("#888888"))
            setPadding(0, dp(16), 0, 0)
        }
        this.container.addView(emptyState)

        root.addView(this.container)
        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val uid = UserSession.uid ?: return
        listener = ordersRepo.listenByRider(uid, ::render) { err ->
            Toast.makeText(requireContext(), err.message ?: "Failed to load", Toast.LENGTH_LONG).show()
        }
    }

    private fun render(orders: List<Order>) {
        val ctx = context ?: return
        if (container.childCount > 1) container.removeViews(1, container.childCount - 1)
        val filtered = if (filterCompleted) {
            orders.filter { it.status == OrderStatus.DELIVERED || it.status == OrderStatus.CANCELLED }
        } else {
            orders.filter { it.status == OrderStatus.ASSIGNED || it.status == OrderStatus.PICKED_UP }
        }

        if (filtered.isEmpty()) {
            emptyState.visibility = View.VISIBLE
            return
        }
        emptyState.visibility = View.GONE

        filtered.forEach { order -> container.addView(buildCard(ctx, order)) }
    }

    private fun buildCard(ctx: android.content.Context, order: Order): View {
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            val params = ViewGroup.MarginLayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(12), 0, 0) }
            layoutParams = params
            setPadding(dp(16), dp(16), dp(16), dp(16))
            elevation = 2f
        }

        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(ctx).apply {
            text = "#${order.id.takeLast(6).uppercase()}"
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#1A1A1A"))
            textSize = 16f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(TextView(ctx).apply {
            text = order.status
            setBackgroundColor(when (order.status) {
                OrderStatus.DELIVERED -> Color.parseColor("#4CAF50")
                OrderStatus.CANCELLED -> Color.parseColor("#888888")
                OrderStatus.PICKED_UP -> Color.parseColor("#FF9800")
                else -> Color.parseColor("#800000")
            })
            setTextColor(Color.WHITE)
            setPadding(dp(8), dp(4), dp(8), dp(4))
            textSize = 11f
        })
        card.addView(header)

        card.addView(TextView(ctx).apply {
            text = "${order.branchName} -> ${order.customerName}"
            setTextColor(Color.parseColor("#666666"))
            textSize = 12f
            setPadding(0, dp(4), 0, 0)
        })
        card.addView(TextView(ctx).apply {
            text = order.deliveryAddress.ifBlank { "Pickup at branch" }
            setTextColor(Color.parseColor("#1A1A1A"))
            textSize = 13f
            setPadding(0, dp(4), 0, dp(4))
        })
        card.addView(TextView(ctx).apply {
            val placedAt = order.createdAt?.toDate()?.let { timeFmt.format(it) } ?: ""
            text = "Placed: $placedAt • Total ₱%.2f".format(order.total)
            setTextColor(Color.parseColor("#666666"))
            textSize = 12f
        })

        if (!filterCompleted) {
            val actions = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(12), 0, 0)
            }
            when (order.status) {
                OrderStatus.ASSIGNED -> {
                    actions.addView(primaryButton(ctx, "Picked Up") {
                        runOrder { ordersRepo.riderAccept(order.id, UserSession.uid!!) }
                    })
                    actions.addView(secondaryButton(ctx, "Decline") {
                        runOrder { ordersRepo.riderDecline(order.id, UserSession.uid!!) }
                    })
                }
                OrderStatus.PICKED_UP -> {
                    actions.addView(primaryButton(ctx, "Delivered") {
                        runOrder { ordersRepo.riderDelivered(order.id, UserSession.uid!!) }
                    })
                }
            }
            card.addView(actions)
        }
        return card
    }

    private fun runOrder(block: suspend () -> Unit) {
        lifecycleScope.launch {
            runCatching { block() }
                .onFailure { Toast.makeText(requireContext(), it.message ?: "Failed", Toast.LENGTH_LONG).show() }
        }
    }

    private fun primaryButton(ctx: android.content.Context, label: String, click: () -> Unit): Button {
        return Button(ctx).apply {
            text = label
            setBackgroundColor(Color.parseColor("#800000"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ).apply { setMargins(0, 0, dp(8), 0) }
            setOnClickListener { click() }
        }
    }

    private fun secondaryButton(ctx: android.content.Context, label: String, click: () -> Unit): Button {
        return Button(ctx).apply {
            text = label
            setTextColor(Color.parseColor("#BE1028"))
            setBackgroundColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            )
            setOnClickListener { click() }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        listener?.remove()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
