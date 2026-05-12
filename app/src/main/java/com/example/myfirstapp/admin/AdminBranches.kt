package com.example.myfirstapp.admin

import android.app.AlertDialog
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
import com.example.myfirstapp.data.model.Branch
import com.example.myfirstapp.data.repo.BranchesRepository
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch

class AdminBranches : Fragment() {

    private val branchesRepo = BranchesRepository()
    private var listener: ListenerRegistration? = null
    private lateinit var listView: LinearLayout
    private lateinit var subtitle: TextView

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_admin_branches, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        subtitle = view.findViewById(R.id.tvBranchSubtitle)
        listView = view.findViewById(R.id.llBranchCards)
        view.findViewById<View>(R.id.fabRegisterBranch).setOnClickListener { showCreateDialog() }

        listener = branchesRepo.listenAll(::renderBranches) { err ->
            Toast.makeText(requireContext(), err.message ?: "Failed to load branches", Toast.LENGTH_LONG).show()
        }
    }

    private fun renderBranches(branches: List<Branch>) {
        val ctx = context ?: return
        listView.removeAllViews()
        subtitle.text = "${branches.count { it.isOpen }} of ${branches.size} branch(es) open."

        if (branches.isEmpty()) {
            listView.addView(TextView(ctx).apply {
                text = "No branches yet. Tap + to add the first branch."
                setTextColor(Color.parseColor("#888888"))
                setPadding(0, dp(8), 0, 0)
            })
            return
        }
        branches.forEach { branch -> listView.addView(buildCard(ctx, branch)) }
    }

    private fun buildCard(ctx: android.content.Context, branch: Branch): View {
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            val params = ViewGroup.MarginLayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dp(12)) }
            layoutParams = params
            setPadding(dp(16), dp(16), dp(16), dp(16))
            elevation = 2f
        }

        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(ctx).apply {
            text = branch.name
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#1A1A1A"))
            textSize = 16f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(TextView(ctx).apply {
            text = if (branch.isOpen) "OPEN" else "CLOSED"
            setBackgroundColor(if (branch.isOpen) Color.parseColor("#4CAF50") else Color.parseColor("#888888"))
            setTextColor(Color.WHITE)
            setPadding(dp(8), dp(4), dp(8), dp(4))
            textSize = 11f
        })
        card.addView(header)

        card.addView(TextView(ctx).apply {
            text = branch.address
            setTextColor(Color.parseColor("#666666"))
            textSize = 13f
            setPadding(0, dp(4), 0, dp(8))
        })

        val actions = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(Switch(ctx).apply {
            text = "Open"
            isChecked = branch.isOpen
            setOnCheckedChangeListener { _, checked ->
                lifecycleScope.launch {
                    runCatching { branchesRepo.setOpen(branch.id, checked) }
                        .onFailure { Toast.makeText(ctx, it.message ?: "Failed", Toast.LENGTH_LONG).show() }
                }
            }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        actions.addView(Button(ctx).apply {
            text = "Edit"
            setOnClickListener { showEditDialog(branch) }
        })
        card.addView(actions)
        return card
    }

    private fun showCreateDialog() {
        val ctx = requireContext()
        val column = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(0))
        }
        val etName = EditText(ctx).apply { hint = "Branch name" }
        val etAddress = EditText(ctx).apply { hint = "Address" }
        column.addView(etName)
        column.addView(etAddress)
        AlertDialog.Builder(ctx)
            .setTitle("New Branch")
            .setView(column)
            .setPositiveButton("Create") { d, _ ->
                val name = etName.text.toString().trim()
                val address = etAddress.text.toString().trim()
                if (name.isEmpty()) {
                    Toast.makeText(ctx, "Name required", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                lifecycleScope.launch {
                    runCatching { branchesRepo.create(name, address, isOpen = true) }
                        .onFailure { Toast.makeText(ctx, it.message ?: "Failed", Toast.LENGTH_LONG).show() }
                }
                d.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showEditDialog(branch: Branch) {
        val ctx = requireContext()
        val column = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(0))
        }
        val etName = EditText(ctx).apply { setText(branch.name) }
        val etAddress = EditText(ctx).apply { setText(branch.address) }
        column.addView(etName)
        column.addView(etAddress)
        AlertDialog.Builder(ctx)
            .setTitle("Edit Branch")
            .setView(column)
            .setPositiveButton("Save") { d, _ ->
                val name = etName.text.toString().trim()
                val address = etAddress.text.toString().trim()
                lifecycleScope.launch {
                    runCatching { branchesRepo.update(branch.id, name, address) }
                        .onFailure { Toast.makeText(ctx, it.message ?: "Failed", Toast.LENGTH_LONG).show() }
                }
                d.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        listener?.remove()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
