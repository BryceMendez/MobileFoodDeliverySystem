package com.example.myfirstapp.customer

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.myfirstapp.R
import com.example.myfirstapp.data.CartManager
import com.example.myfirstapp.data.model.Branch
import com.example.myfirstapp.data.model.BranchMenuAvailability
import com.example.myfirstapp.data.model.MenuItem as DataMenuItem
import com.example.myfirstapp.data.repo.BranchesRepository
import com.example.myfirstapp.data.repo.MenuRepository
import com.google.firebase.firestore.ListenerRegistration

/**
 * Customer-facing menu. Lets the customer pick an open branch then browse only
 * the menu items that branch has marked as available.
 */
class Menu : Fragment() {

    private val branchesRepo = BranchesRepository()
    private val menuRepo = MenuRepository()

    private var branchListener: ListenerRegistration? = null
    private var menuListener: ListenerRegistration? = null
    private var availabilityListener: ListenerRegistration? = null

    private var openBranches: List<Branch> = emptyList()
    private var allMenu: List<DataMenuItem> = emptyList()
    private var availability: Map<String, BranchMenuAvailability> = emptyMap()

    private var selectedBranch: Branch? = null

    private lateinit var spinnerBranch: Spinner
    private lateinit var tvBranchStatus: TextView
    private lateinit var rv: RecyclerView
    private lateinit var tvCartSummary: TextView
    private lateinit var btnViewCart: Button
    private val adapter = MenuAdapter(::onAddToCart)

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val ctx = requireContext()
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F5F5F5"))
        }

        // Top bar
        root.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#800000"))
            setPadding(dp(16), dp(14), dp(16), dp(14))
            addView(TextView(ctx).apply {
                text = "Menu"
                setTextColor(Color.WHITE)
                textSize = 18f
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
        })

        root.addView(TextView(ctx).apply {
            text = "Choose a branch:"
            setTextColor(Color.parseColor("#1A1A1A"))
            textSize = 13f
            setPadding(dp(16), dp(12), dp(16), dp(4))
        })

        spinnerBranch = Spinner(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(16), 0, dp(16), 0) }
        }
        root.addView(spinnerBranch)

        tvBranchStatus = TextView(ctx).apply {
            setTextColor(Color.parseColor("#666666"))
            textSize = 12f
            setPadding(dp(16), dp(4), dp(16), dp(8))
        }
        root.addView(tvBranchStatus)

        rv = RecyclerView(ctx).apply {
            layoutManager = LinearLayoutManager(ctx)
            this.adapter = this@Menu.adapter
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }
        root.addView(rv)

        val cartBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.WHITE)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            gravity = Gravity.CENTER_VERTICAL
        }
        tvCartSummary = TextView(ctx).apply {
            setTextColor(Color.parseColor("#1A1A1A"))
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        cartBar.addView(tvCartSummary)
        btnViewCart = Button(ctx).apply {
            text = "View Cart"
            setBackgroundColor(Color.parseColor("#800000"))
            setTextColor(Color.WHITE)
        }
        cartBar.addView(btnViewCart)
        root.addView(cartBar)

        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        spinnerBranch.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, position: Int, id: Long) {
                if (openBranches.isEmpty()) return
                selectBranch(openBranches[position])
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        btnViewCart.setOnClickListener {
            if (CartManager.isEmpty()) {
                Toast.makeText(requireContext(), "Cart is empty", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            parentFragmentManager.beginTransaction()
                .replace(R.id.fragment_container, Cart())
                .addToBackStack(null)
                .commit()
        }

        branchListener = branchesRepo.listenOpen({ branches ->
            openBranches = branches.sortedBy { it.name }
            val labels = openBranches.map { "${it.name} - ${it.address}" }
            spinnerBranch.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, labels)
            if (openBranches.isEmpty()) {
                tvBranchStatus.text = "No branches are currently open."
                adapter.submit(emptyList())
            } else {
                val keep = openBranches.firstOrNull { it.id == selectedBranch?.id }
                if (keep == null) selectBranch(openBranches.first()) else updateAvailableMenu()
            }
        }, { err ->
            Toast.makeText(requireContext(), "Branches load failed: ${err.message}", Toast.LENGTH_LONG).show()
        })

        menuListener = menuRepo.listenActive({ items ->
            allMenu = items
            updateAvailableMenu()
        })

        refreshCart()
    }

    private fun selectBranch(branch: Branch) {
        selectedBranch = branch
        tvBranchStatus.text = if (branch.isOpen) "Open • ${branch.address}" else "Closed"
        availabilityListener?.remove()
        availabilityListener = menuRepo.listenBranchAvailability(branch.id, { map ->
            availability = map
            updateAvailableMenu()
        })
        CartManager.setBranch(branch.id, branch.name)
        refreshCart()
    }

    private fun updateAvailableMenu() {
        val selected = selectedBranch ?: return
        if (!selected.isOpen) {
            adapter.submit(emptyList())
            return
        }
        val visible = allMenu.filter { item ->
            val avail = availability[item.id]
            avail?.available ?: false
        }
        adapter.submit(visible)
    }

    private fun onAddToCart(item: DataMenuItem) {
        val branch = selectedBranch ?: return
        val priceOverride = availability[item.id]?.priceOverride
        CartManager.setBranch(branch.id, branch.name)
        CartManager.add(item, qty = 1, priceOverride = priceOverride)
        refreshCart()
        Toast.makeText(requireContext(), "Added: ${item.name}", Toast.LENGTH_SHORT).show()
    }

    private fun refreshCart() {
        val count = CartManager.count()
        val total = CartManager.total()
        tvCartSummary.text = if (count == 0) "Cart is empty"
            else "Cart: $count item(s) • ₱%.2f".format(total)
    }

    override fun onResume() {
        super.onResume()
        refreshCart()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        branchListener?.remove()
        menuListener?.remove()
        availabilityListener?.remove()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}

private class MenuAdapter(
    private val onAdd: (DataMenuItem) -> Unit
) : RecyclerView.Adapter<MenuAdapter.VH>() {

    private val items = mutableListOf<DataMenuItem>()

    fun submit(newItems: List<DataMenuItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    class VH(val container: LinearLayout) : RecyclerView.ViewHolder(container) {
        val tvName = container.findViewWithTag<TextView>("name")
        val tvDesc = container.findViewWithTag<TextView>("desc")
        val tvPrice = container.findViewWithTag<TextView>("price")
        val btnAdd = container.findViewWithTag<Button>("btn")
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val ctx = parent.context
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(android.graphics.Color.WHITE)
            val params = ViewGroup.MarginLayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            val m = (8 * ctx.resources.displayMetrics.density).toInt()
            params.setMargins(m, m, m, 0)
            layoutParams = params
            elevation = 2f
            setPadding(m, m, m, m)
        }
        card.addView(TextView(ctx).apply {
            tag = "name"
            textSize = 16f
            setTextColor(android.graphics.Color.parseColor("#1A1A1A"))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        card.addView(TextView(ctx).apply {
            tag = "desc"
            textSize = 13f
            setTextColor(android.graphics.Color.parseColor("#666666"))
        })
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val m2 = (8 * ctx.resources.displayMetrics.density).toInt()
            setPadding(0, m2, 0, 0)
        }
        row.addView(TextView(ctx).apply {
            tag = "price"
            textSize = 15f
            setTextColor(android.graphics.Color.parseColor("#800000"))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        row.addView(Button(ctx).apply {
            tag = "btn"
            text = "Add"
            setBackgroundColor(android.graphics.Color.parseColor("#800000"))
            setTextColor(android.graphics.Color.WHITE)
        })
        card.addView(row)
        return VH(card)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        holder.tvName.text = item.name
        holder.tvDesc.text = item.description
        holder.tvDesc.visibility = if (item.description.isBlank()) View.GONE else View.VISIBLE
        holder.tvPrice.text = "₱%.2f".format(item.price)
        holder.btnAdd.setOnClickListener { onAdd(item) }
    }

    override fun getItemCount() = items.size
}
