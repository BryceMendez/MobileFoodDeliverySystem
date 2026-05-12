package com.example.myfirstapp.admin

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.myfirstapp.data.model.Branch
import com.example.myfirstapp.data.model.BranchMenuAvailability
import com.example.myfirstapp.data.model.MenuItem
import com.example.myfirstapp.data.repo.BranchesRepository
import com.example.myfirstapp.data.repo.MenuRepository
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch

/**
 * Admin menu management. Lets the admin maintain the global menu catalog and
 * toggle per-branch availability for any item.
 */
class AdminMenuFragment : Fragment() {

    private val menuRepo = MenuRepository()
    private val branchesRepo = BranchesRepository()

    private var menuListener: ListenerRegistration? = null
    private var branchListener: ListenerRegistration? = null
    private var availabilityListener: ListenerRegistration? = null

    private var menuItems: List<MenuItem> = emptyList()
    private var branches: List<Branch> = emptyList()
    private var availability: Map<String, BranchMenuAvailability> = emptyMap()
    private var selectedBranch: Branch? = null

    private lateinit var spinner: Spinner
    private lateinit var listView: LinearLayout
    private lateinit var statusText: TextView

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val ctx = requireContext()
        val root = ScrollView(ctx).apply { setBackgroundColor(Color.parseColor("#F5F5F5")) }
        val column = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }

        val header = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        header.addView(TextView(ctx).apply {
            text = "Menu Management"
            textSize = 22f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#1A1A1A"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(Button(ctx).apply {
            text = "+ Item"
            setBackgroundColor(Color.parseColor("#800000"))
            setTextColor(Color.WHITE)
            setOnClickListener { showItemDialog(null) }
        })
        column.addView(header)

        column.addView(TextView(ctx).apply {
            text = "Filter by branch:"
            setTextColor(Color.parseColor("#666666"))
            textSize = 13f
            setPadding(0, dp(12), 0, dp(4))
        })
        spinner = Spinner(ctx)
        column.addView(spinner)
        statusText = TextView(ctx).apply {
            setTextColor(Color.parseColor("#666666"))
            textSize = 12f
            setPadding(0, dp(4), 0, dp(8))
        }
        column.addView(statusText)

        listView = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        column.addView(listView)
        root.addView(column)
        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, position: Int, id: Long) {
                if (branches.isEmpty()) return
                val branch = branches[position]
                if (branch.id != selectedBranch?.id) selectBranch(branch)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        branchListener = branchesRepo.listenAll({ list ->
            branches = list.sortedBy { it.name }
            spinner.adapter = ArrayAdapter(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                list.map { "${it.name} (${if (it.isOpen) "Open" else "Closed"})" }
            )
            if (branches.isNotEmpty() && selectedBranch == null) selectBranch(branches.first())
        })

        menuListener = menuRepo.listenAll({ list ->
            menuItems = list
            renderItems()
        })
    }

    private fun selectBranch(branch: Branch) {
        selectedBranch = branch
        statusText.text = if (branch.isOpen) "Branch is OPEN" else "Branch is CLOSED"
        availabilityListener?.remove()
        availabilityListener = menuRepo.listenBranchAvailability(branch.id, { map ->
            availability = map
            renderItems()
        })
    }

    private fun renderItems() {
        val ctx = context ?: return
        val branch = selectedBranch
        listView.removeAllViews()
        if (menuItems.isEmpty()) {
            listView.addView(TextView(ctx).apply {
                text = "No menu items yet. Tap + Item to add one."
                setTextColor(Color.parseColor("#888888"))
                setPadding(0, dp(8), 0, 0)
            })
            return
        }
        menuItems.forEach { item -> listView.addView(buildItemCard(ctx, branch, item)) }
    }

    private fun buildItemCard(ctx: android.content.Context, branch: Branch?, item: MenuItem): View {
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            val params = ViewGroup.MarginLayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(8), 0, 0) }
            layoutParams = params
            setPadding(dp(16), dp(12), dp(16), dp(12))
            elevation = 2f
        }
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(ctx).apply {
            text = item.name
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#1A1A1A"))
            textSize = 15f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(TextView(ctx).apply {
            text = "₱%.2f".format(item.price)
            setTextColor(Color.parseColor("#800000"))
            setTypeface(typeface, Typeface.BOLD)
        })
        card.addView(header)
        if (item.description.isNotBlank()) {
            card.addView(TextView(ctx).apply {
                text = item.description
                setTextColor(Color.parseColor("#666666"))
                textSize = 12f
            })
        }

        val available = availability[item.id]?.available ?: false
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        row.addView(Switch(ctx).apply {
            text = "Available at ${branch?.name ?: ""}"
            isChecked = available
            setOnCheckedChangeListener { _, checked ->
                val b = branch ?: return@setOnCheckedChangeListener
                lifecycleScope.launch {
                    runCatching { menuRepo.setBranchItemAvailability(b.id, item.id, checked) }
                        .onFailure { Toast.makeText(ctx, it.message ?: "Failed", Toast.LENGTH_LONG).show() }
                }
            }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        row.addView(Button(ctx).apply {
            text = "Edit"
            setOnClickListener { showItemDialog(item) }
        })
        card.addView(row)

        val activeRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        activeRow.addView(Switch(ctx).apply {
            text = "Listed globally"
            isChecked = item.isActive
            setOnCheckedChangeListener { _, checked ->
                lifecycleScope.launch {
                    runCatching { menuRepo.setActive(item.id, checked) }
                        .onFailure { Toast.makeText(ctx, it.message ?: "Failed", Toast.LENGTH_LONG).show() }
                }
            }
        })
        card.addView(activeRow)
        return card
    }

    private fun showItemDialog(existing: MenuItem?) {
        val ctx = requireContext()
        val column = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(0))
        }
        val etName = EditText(ctx).apply {
            hint = "Name"; setText(existing?.name ?: "")
        }
        val etDesc = EditText(ctx).apply {
            hint = "Description"; setText(existing?.description ?: "")
        }
        val etPrice = EditText(ctx).apply {
            hint = "Price"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(existing?.price?.toString() ?: "")
        }
        val etCategory = EditText(ctx).apply {
            hint = "Category"; setText(existing?.category ?: "")
        }
        column.addView(etName); column.addView(etDesc); column.addView(etPrice); column.addView(etCategory)

        AlertDialog.Builder(ctx)
            .setTitle(if (existing == null) "New Menu Item" else "Edit Menu Item")
            .setView(column)
            .setPositiveButton("Save") { d, _ ->
                val price = etPrice.text.toString().toDoubleOrNull() ?: 0.0
                val item = (existing ?: MenuItem()).copy(
                    name = etName.text.toString().trim(),
                    description = etDesc.text.toString().trim(),
                    price = price,
                    category = etCategory.text.toString().trim(),
                    isActive = existing?.isActive ?: true
                )
                if (item.name.isBlank()) {
                    Toast.makeText(ctx, "Name required", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                lifecycleScope.launch {
                    runCatching {
                        if (existing == null) menuRepo.create(item)
                        else menuRepo.update(item)
                    }.onFailure { Toast.makeText(ctx, it.message ?: "Failed", Toast.LENGTH_LONG).show() }
                }
                d.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        menuListener?.remove()
        branchListener?.remove()
        availabilityListener?.remove()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
