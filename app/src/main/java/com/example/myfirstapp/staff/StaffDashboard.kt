package com.example.myfirstapp.staff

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
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.myfirstapp.R
import com.example.myfirstapp.data.UserSession
import com.example.myfirstapp.data.model.Order
import com.example.myfirstapp.data.model.OrderStatus
import com.example.myfirstapp.data.repo.OrdersRepository
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Staff dashboard. Listens to orders for the staff member's assigned branch in
 * realtime and groups them by tab: PENDING / PREPARING / READY.
 */
class StaffDashboard : Fragment(R.layout.fragment_staff_dashboard) {

    private val ordersRepo = OrdersRepository()
    private var listener: ListenerRegistration? = null

    private lateinit var adapter: BranchOrdersAdapter
    private lateinit var chipNew: TextView
    private lateinit var chipPreparing: TextView
    private lateinit var chipReady: TextView

    private var allOrders: List<Order> = emptyList()
    private var currentTab = OrderStatus.PENDING

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val rv = view.findViewById<RecyclerView>(R.id.rvOrders)
        rv.layoutManager = LinearLayoutManager(requireContext())
        adapter = BranchOrdersAdapter(::openOrder)
        rv.adapter = adapter

        chipNew = view.findViewById(R.id.chipNew)
        chipPreparing = view.findViewById(R.id.chipPreparing)
        chipReady = view.findViewById(R.id.chipReady)

        chipNew.setOnClickListener { selectTab(OrderStatus.PENDING) }
        chipPreparing.setOnClickListener { selectTab(OrderStatus.PREPARING) }
        chipReady.setOnClickListener { selectTab(OrderStatus.READY) }

        val branchId = UserSession.branchId
        if (branchId.isNullOrBlank()) {
            adapter.submit(emptyList())
            return
        }
        listener = ordersRepo.listenByBranch(branchId, { orders ->
            allOrders = orders
            applyTab()
        })
    }

    private fun selectTab(status: String) {
        currentTab = status
        applyTab()
    }

    private fun applyTab() {
        val pendingCount = allOrders.count { it.status == OrderStatus.PENDING }
        val preparingCount = allOrders.count { it.status == OrderStatus.PREPARING }
        val readyCount = allOrders.count {
            it.status == OrderStatus.READY || it.status == OrderStatus.ASSIGNED || it.status == OrderStatus.PICKED_UP
        }
        chipNew.text = "New ($pendingCount)"
        chipPreparing.text = "Preparing ($preparingCount)"
        chipReady.text = "Ready ($readyCount)"

        styleTab(chipNew, currentTab == OrderStatus.PENDING)
        styleTab(chipPreparing, currentTab == OrderStatus.PREPARING)
        styleTab(chipReady, currentTab == OrderStatus.READY)

        val list = when (currentTab) {
            OrderStatus.PENDING -> allOrders.filter { it.status == OrderStatus.PENDING }
            OrderStatus.PREPARING -> allOrders.filter { it.status == OrderStatus.PREPARING }
            OrderStatus.READY -> allOrders.filter {
                it.status == OrderStatus.READY || it.status == OrderStatus.ASSIGNED || it.status == OrderStatus.PICKED_UP
            }
            else -> allOrders
        }
        adapter.submit(list)
    }

    private fun styleTab(tv: TextView, active: Boolean) {
        if (active) {
            tv.setBackgroundResource(R.drawable.bg_staff_active_tab)
            tv.setTextColor(Color.WHITE)
        } else {
            tv.setBackgroundColor(Color.parseColor("#FFEBEB"))
            tv.setTextColor(Color.parseColor("#1A1A1A"))
        }
    }

    private fun openOrder(order: Order) {
        val frag = PreparingOrderFragment.newInstance(order.id)
        parentFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, frag)
            .addToBackStack(null)
            .commit()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        listener?.remove()
    }
}

private class BranchOrdersAdapter(
    private val onClick: (Order) -> Unit
) : RecyclerView.Adapter<BranchOrdersAdapter.VH>() {

    private val orders = mutableListOf<Order>()
    private val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())

    fun submit(list: List<Order>) {
        orders.clear()
        orders.addAll(list)
        notifyDataSetChanged()
    }

    class VH(val container: LinearLayout) : RecyclerView.ViewHolder(container)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val ctx = parent.context
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            val m = (8 * ctx.resources.displayMetrics.density).toInt()
            val params = ViewGroup.MarginLayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(m, m, m, 0) }
            layoutParams = params
            setPadding(m * 2, m * 2, m * 2, m * 2)
            elevation = 2f
        }
        return VH(card)
    }

    override fun getItemCount() = orders.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val order = orders[position]
        val ctx = holder.container.context
        holder.container.removeAllViews()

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
            text = order.type
            setBackgroundColor(if (order.type == "DELIVERY") Color.parseColor("#00796B") else Color.parseColor("#4A90E2"))
            setTextColor(Color.WHITE)
            setPadding(dp(ctx, 8), dp(ctx, 4), dp(ctx, 8), dp(ctx, 4))
            textSize = 11f
        })
        holder.container.addView(header)

        holder.container.addView(TextView(ctx).apply {
            val time = order.createdAt?.toDate()?.let { timeFmt.format(it) } ?: "—"
            text = "${order.customerName} • $time"
            setTextColor(Color.parseColor("#666666"))
            textSize = 12f
            setPadding(0, dp(ctx, 4), 0, dp(ctx, 8))
        })

        order.items.forEach { line ->
            holder.container.addView(TextView(ctx).apply {
                text = "${line.qty}× ${line.name}"
                setTextColor(Color.parseColor("#1A1A1A"))
                textSize = 13f
            })
        }

        holder.container.addView(TextView(ctx).apply {
            text = "Status: ${order.status}"
            setTextColor(Color.parseColor("#800000"))
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(ctx, 8), 0, 0)
        })

        holder.container.setOnClickListener { onClick(order) }
    }

    private fun dp(ctx: android.content.Context, v: Int) =
        (v * ctx.resources.displayMetrics.density).toInt()
}
