package com.example.myfirstapp.customer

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
import androidx.fragment.app.Fragment
import com.example.myfirstapp.data.UserSession
import com.example.myfirstapp.data.model.Order
import com.example.myfirstapp.data.model.OrderStatus
import com.example.myfirstapp.data.repo.OrdersRepository
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Realtime tracker showing the current customer's orders and their live status.
 * Updates as staff and rider transition the order through the workflow.
 */
class Tracker : Fragment() {

    private val ordersRepo = OrdersRepository()
    private var listener: ListenerRegistration? = null
    private lateinit var container: LinearLayout
    private lateinit var emptyState: TextView
    private val timeFmt = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())

    private val timeline = listOf(
        OrderStatus.PENDING,
        OrderStatus.PREPARING,
        OrderStatus.READY,
        OrderStatus.ASSIGNED,
        OrderStatus.PICKED_UP,
        OrderStatus.DELIVERED
    )

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val ctx = requireContext()
        val root = ScrollView(ctx).apply { setBackgroundColor(Color.parseColor("#F5F5F5")) }
        this.container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }

        this.container.addView(TextView(ctx).apply {
            text = "Order Tracker"
            textSize = 22f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#1A1A1A"))
        })

        emptyState = TextView(ctx).apply {
            text = "You have no orders yet."
            setTextColor(Color.parseColor("#888888"))
            setPadding(0, dp(16), 0, dp(16))
        }
        this.container.addView(emptyState)

        root.addView(this.container)
        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val uid = UserSession.uid ?: return
        listener = ordersRepo.listenByCustomer(uid, ::render) { err ->
            renderError(err.message ?: "Failed to load orders")
        }
    }

    private fun render(orders: List<Order>) {
        val ctx = context ?: return
        val children = container.childCount
        if (children > 1) container.removeViews(1, children - 1)
        if (orders.isEmpty()) {
            emptyState.visibility = View.VISIBLE
            return
        }
        emptyState.visibility = View.GONE

        orders.forEach { order ->
            val card = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(Color.WHITE)
                setPadding(dp(16), dp(16), dp(16), dp(16))
                val params = ViewGroup.MarginLayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, dp(12), 0, 0) }
                layoutParams = params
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
            header.addView(statusBadge(ctx, order.status))
            card.addView(header)

            card.addView(TextView(ctx).apply {
                val placedAt = order.createdAt?.toDate()?.let { timeFmt.format(it) } ?: ""
                text = "${order.branchName} • $placedAt"
                setTextColor(Color.parseColor("#666666"))
                textSize = 12f
                setPadding(0, dp(2), 0, dp(8))
            })

            order.items.forEach { line ->
                card.addView(TextView(ctx).apply {
                    text = "${line.qty}× ${line.name}"
                    setTextColor(Color.parseColor("#1A1A1A"))
                    textSize = 13f
                })
            }
            card.addView(TextView(ctx).apply {
                text = "Total: ₱%.2f".format(order.total)
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.parseColor("#800000"))
                setPadding(0, dp(8), 0, dp(8))
            })

            card.addView(buildTimeline(ctx, order.status))

            if (!order.riderName.isNullOrBlank() && (order.status == OrderStatus.ASSIGNED || order.status == OrderStatus.PICKED_UP)) {
                card.addView(TextView(ctx).apply {
                    text = "Rider: ${order.riderName}"
                    setTextColor(Color.parseColor("#1A1A1A"))
                    setPadding(0, dp(6), 0, 0)
                })
            }

            container.addView(card)
        }
    }

    private fun renderError(msg: String) {
        val ctx = context ?: return
        if (container.childCount > 1) container.removeViews(1, container.childCount - 1)
        container.addView(TextView(ctx).apply {
            text = msg
            setTextColor(Color.parseColor("#BE1028"))
            setPadding(0, dp(16), 0, 0)
        })
    }

    private fun statusBadge(ctx: android.content.Context, status: String): TextView {
        return TextView(ctx).apply {
            text = OrderStatus.customerLabel(status)
            setTextColor(Color.WHITE)
            setBackgroundColor(when (status) {
                OrderStatus.DELIVERED -> Color.parseColor("#4CAF50")
                OrderStatus.CANCELLED -> Color.parseColor("#888888")
                else -> Color.parseColor("#800000")
            })
            setPadding(dp(8), dp(4), dp(8), dp(4))
            textSize = 11f
        }
    }

    private fun buildTimeline(ctx: android.content.Context, currentStatus: String): View {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, dp(8))
        }
        val current = timeline.indexOf(currentStatus).coerceAtLeast(0)
        timeline.forEachIndexed { idx, status ->
            val dot = TextView(ctx).apply {
                text = if (idx <= current) "●" else "○"
                setTextColor(if (idx <= current) Color.parseColor("#800000") else Color.parseColor("#BBBBBB"))
                textSize = 14f
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            row.addView(dot)
        }
        val labels = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        timeline.forEach { status ->
            labels.addView(TextView(ctx).apply {
                text = OrderStatus.customerLabel(status)
                setTextColor(Color.parseColor("#666666"))
                textSize = 9f
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
        }
        val column = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        column.addView(row)
        column.addView(labels)
        return column
    }

    override fun onDestroyView() {
        super.onDestroyView()
        listener?.remove()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
