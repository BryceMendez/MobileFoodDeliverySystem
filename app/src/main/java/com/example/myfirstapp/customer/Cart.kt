package com.example.myfirstapp.customer

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.myfirstapp.R
import com.example.myfirstapp.data.CartManager
import com.example.myfirstapp.data.UserSession
import com.example.myfirstapp.data.model.Order
import com.example.myfirstapp.data.model.OrderType
import com.example.myfirstapp.data.repo.BranchesRepository
import com.example.myfirstapp.data.repo.OrdersRepository
import kotlinx.coroutines.launch

class Cart : Fragment() {

    private val ordersRepo = OrdersRepository()
    private val branchesRepo = BranchesRepository()

    private var orderType = OrderType.DELIVERY

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val ctx = requireContext()
        val root = ScrollView(ctx)
        val column = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F5F5F5"))
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }

        column.addView(TextView(ctx).apply {
            text = "Your Cart"
            textSize = 22f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#1A1A1A"))
        })

        column.addView(TextView(ctx).apply {
            text = if (CartManager.branchName.isNotBlank()) "Branch: ${CartManager.branchName}" else ""
            textSize = 13f
            setTextColor(Color.parseColor("#666666"))
            setPadding(0, dp(4), 0, dp(8))
        })

        val itemsContainer = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }

        if (CartManager.isEmpty()) {
            itemsContainer.addView(TextView(ctx).apply {
                text = "Your cart is empty."
                setTextColor(Color.parseColor("#888888"))
            })
        } else {
            CartManager.lines().forEach { line ->
                val row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(8), 0, dp(8))
                }
                row.addView(TextView(ctx).apply {
                    text = "${line.qty}× ${line.name}"
                    setTextColor(Color.parseColor("#1A1A1A"))
                    textSize = 14f
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                row.addView(TextView(ctx).apply {
                    text = "₱%.2f".format(line.subtotal)
                    setTextColor(Color.parseColor("#1A1A1A"))
                    textSize = 14f
                    setPadding(dp(8), 0, dp(8), 0)
                })
                row.addView(Button(ctx).apply {
                    text = "x"
                    setOnClickListener {
                        CartManager.remove(line.menuItemId)
                        parentFragmentManager.beginTransaction().replace(R.id.fragment_container, Cart()).commit()
                    }
                })
                itemsContainer.addView(row)
                itemsContainer.addView(View(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)
                    setBackgroundColor(Color.parseColor("#F0F0F0"))
                })
            }
        }
        column.addView(itemsContainer)

        column.addView(TextView(ctx).apply {
            text = "Total: ₱%.2f".format(CartManager.total())
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#800000"))
            setPadding(0, dp(12), 0, dp(8))
        })

        column.addView(TextView(ctx).apply {
            text = "Order type:"
            setTextColor(Color.parseColor("#666666"))
            textSize = 13f
        })
        val rg = RadioGroup(ctx).apply { orientation = RadioGroup.HORIZONTAL }
        val rbDelivery = RadioButton(ctx).apply { text = "Delivery"; isChecked = true; id = View.generateViewId() }
        val rbPickup = RadioButton(ctx).apply { text = "Pickup"; id = View.generateViewId() }
        rg.addView(rbDelivery)
        rg.addView(rbPickup)
        rg.setOnCheckedChangeListener { _, checkedId ->
            orderType = if (checkedId == rbDelivery.id) OrderType.DELIVERY else OrderType.PICKUP
            view?.findViewWithTag<View>("addrBlock")?.visibility =
                if (orderType == OrderType.DELIVERY) View.VISIBLE else View.GONE
        }
        column.addView(rg)

        val addrBlock = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            tag = "addrBlock"
        }
        addrBlock.addView(TextView(ctx).apply {
            text = "Delivery address:"
            setTextColor(Color.parseColor("#666666"))
            textSize = 13f
            setPadding(0, dp(8), 0, 0)
        })
        val etAddress = EditText(ctx).apply {
            tag = "address"
            hint = "Street, building, unit number"
            setBackgroundColor(Color.WHITE)
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        addrBlock.addView(etAddress)
        column.addView(addrBlock)

        column.addView(TextView(ctx).apply {
            text = "Notes (optional):"
            setTextColor(Color.parseColor("#666666"))
            textSize = 13f
            setPadding(0, dp(8), 0, 0)
        })
        val etNotes = EditText(ctx).apply {
            tag = "notes"
            hint = "Special instructions"
            setBackgroundColor(Color.WHITE)
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        column.addView(etNotes)

        val btnPlace = Button(ctx).apply {
            text = "Place Order"
            setBackgroundColor(Color.parseColor("#800000"))
            setTextColor(Color.WHITE)
            isEnabled = !CartManager.isEmpty()
        }
        btnPlace.setOnClickListener {
            placeOrder(etAddress.text.toString().trim(), etNotes.text.toString().trim(), btnPlace)
        }
        column.addView(btnPlace, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, dp(16), 0, 0) })

        root.addView(column)
        return root
    }

    private fun placeOrder(address: String, notes: String, button: Button) {
        val profile = UserSession.profile
        val branchId = CartManager.branchId
        if (profile == null || branchId.isNullOrBlank()) {
            Toast.makeText(requireContext(), "Pick a branch first", Toast.LENGTH_SHORT).show()
            return
        }
        if (orderType == OrderType.DELIVERY && address.isBlank()) {
            Toast.makeText(requireContext(), "Delivery address required", Toast.LENGTH_SHORT).show()
            return
        }

        button.isEnabled = false
        lifecycleScope.launch {
            runCatching {
                val branch = branchesRepo.get(branchId)
                if (branch == null || !branch.isOpen) error("Branch is no longer open.")

                val order = Order(
                    branchId = branchId,
                    branchName = branch.name,
                    customerUid = profile.uid,
                    customerName = profile.displayName,
                    customerPhone = profile.phone,
                    items = CartManager.lines(),
                    total = CartManager.total(),
                    type = orderType,
                    deliveryAddress = if (orderType == OrderType.DELIVERY) address else "",
                    notes = notes
                )
                ordersRepo.create(order)
            }.onSuccess { id ->
                CartManager.clear()
                Toast.makeText(requireContext(), "Order placed: $id", Toast.LENGTH_SHORT).show()
                parentFragmentManager.beginTransaction()
                    .replace(R.id.fragment_container, Tracker())
                    .commit()
            }.onFailure { err ->
                button.isEnabled = true
                Toast.makeText(requireContext(), err.message ?: "Order failed", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
