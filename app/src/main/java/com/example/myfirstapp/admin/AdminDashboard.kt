package com.example.myfirstapp.admin

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.myfirstapp.R
import com.example.myfirstapp.data.model.Order
import com.example.myfirstapp.data.model.OrderStatus
import com.example.myfirstapp.data.repo.OrdersRepository
import com.google.firebase.firestore.ListenerRegistration

class AdminDashboard : Fragment() {

    private val ordersRepo = OrdersRepository()
    private var listener: ListenerRegistration? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_admin_dashboard, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val tvTotalOrders = view.findViewById<TextView>(R.id.tvTotalOrders)
        val tvActiveBranches = view.findViewById<TextView>(R.id.tvActiveBranches)
        val tvRevenue = view.findViewById<TextView>(R.id.tvRevenue)
        val tvComplaints = view.findViewById<TextView>(R.id.tvComplaints)
        val llRecent = view.findViewById<LinearLayout>(R.id.llRecentOrders)

        listener = ordersRepo.listenAll({ orders ->
            tvTotalOrders.text = orders.size.toString()
            val revenue = orders.filter { it.status == OrderStatus.DELIVERED }.sumOf { it.total }
            tvRevenue.text = "₱%,.2f".format(revenue)

            val activeBranches = orders.map { it.branchId }.toSet().size
            tvActiveBranches.text = activeBranches.toString()

            val complaints = orders.count { it.status == OrderStatus.CANCELLED }
            tvComplaints.text = complaints.toString()

            renderRecent(llRecent, orders.take(8))
        })
    }

    private fun renderRecent(container: LinearLayout, orders: List<Order>) {
        val ctx = container.context
        container.removeAllViews()
        if (orders.isEmpty()) {
            container.addView(TextView(ctx).apply {
                text = "No orders yet."
                setTextColor(Color.parseColor("#888888"))
                setPadding(0, dp(ctx, 8), 0, dp(ctx, 8))
            })
            return
        }
        orders.forEach { order ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(ctx, 8), 0, dp(ctx, 8))
            }
            row.addView(TextView(ctx).apply {
                text = "#${order.id.takeLast(6).uppercase()}"
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.parseColor("#1A1A1A"))
                textSize = 13f
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(TextView(ctx).apply {
                text = order.status
                setTextColor(when (order.status) {
                    OrderStatus.DELIVERED -> Color.parseColor("#4CAF50")
                    OrderStatus.CANCELLED -> Color.parseColor("#888888")
                    else -> Color.parseColor("#800000")
                })
                textSize = 12f
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(TextView(ctx).apply {
                text = "₱%.2f".format(order.total)
                setTextColor(Color.parseColor("#1A1A1A"))
                textSize = 13f
                gravity = Gravity.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            container.addView(row)
            container.addView(View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)
                setBackgroundColor(Color.parseColor("#F0F0F0"))
            })
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        listener?.remove()
    }

    private fun dp(ctx: android.content.Context, v: Int) =
        (v * ctx.resources.displayMetrics.density).toInt()
}
