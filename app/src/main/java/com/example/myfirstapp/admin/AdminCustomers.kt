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
import com.example.myfirstapp.data.model.Roles
import com.example.myfirstapp.data.model.UserProfile
import com.example.myfirstapp.data.repo.AdminFunctions
import com.example.myfirstapp.data.repo.BranchesRepository
import com.example.myfirstapp.data.repo.UsersRepository
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch

/**
 * Account management for the admin: staff, riders and customers. Uses
 * Cloud Functions to create staff/rider accounts (since those require
 * privileged Auth admin SDK) and Firestore for live profile updates.
 */
class AdminCustomers : Fragment() {

    private val usersRepo = UsersRepository()
    private val branchesRepo = BranchesRepository()
    private val adminFunctions = AdminFunctions()

    private var listener: ListenerRegistration? = null
    private var branchListener: ListenerRegistration? = null

    private var branches: List<Branch> = emptyList()
    private var currentRole: String = Roles.STAFF
    private lateinit var spinnerRole: Spinner
    private lateinit var rvHolder: LinearLayout
    private lateinit var tvTotalCustomers: TextView
    private lateinit var tvActiveNow: TextView

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? =
        inflater.inflate(R.layout.fragment_admin_customers, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        tvTotalCustomers = view.findViewById(R.id.tvTotalCustomers)
        tvActiveNow = view.findViewById(R.id.tvActiveNow)

        // Repurpose the RecyclerView slot with a vertical LinearLayout for simplicity.
        val rv = view.findViewById<View>(R.id.rvCustomers)
        val parent = rv.parent as ViewGroup
        rvHolder = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = rv.layoutParams
        }
        val scroll = ScrollView(requireContext()).apply {
            layoutParams = rv.layoutParams
            addView(rvHolder)
        }
        val index = parent.indexOfChild(rv)
        parent.removeView(rv)
        parent.addView(scroll, index)

        spinnerRole = Spinner(requireContext())
        rvHolder.addView(spinnerRole)
        val roles = listOf(Roles.STAFF, Roles.RIDER, Roles.CUSTOMER)
        spinnerRole.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, roles)
        spinnerRole.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, position: Int, id: Long) {
                currentRole = roles[position]
                attachListenerForRole()
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }

        view.findViewById<View>(R.id.fabAddCustomer).setOnClickListener { showCreateAccountDialog() }

        branchListener = branchesRepo.listenAll({ branches = it })
        attachListenerForRole()
    }

    private fun attachListenerForRole() {
        listener?.remove()
        listener = usersRepo.listenByRole(currentRole, ::renderUsers) { err ->
            Toast.makeText(requireContext(), err.message ?: "Failed", Toast.LENGTH_LONG).show()
        }
    }

    private fun renderUsers(users: List<UserProfile>) {
        val ctx = context ?: return
        // Clear all but spinner
        if (rvHolder.childCount > 1) rvHolder.removeViews(1, rvHolder.childCount - 1)
        tvTotalCustomers.text = users.size.toString()
        tvActiveNow.text = users.count { it.active }.toString()

        if (users.isEmpty()) {
            rvHolder.addView(TextView(ctx).apply {
                text = "No ${currentRole.lowercase()} accounts yet."
                setTextColor(Color.parseColor("#888888"))
                setPadding(dp(16), dp(16), dp(16), 0)
            })
            return
        }
        users.sortedBy { it.firstName }.forEach { profile -> rvHolder.addView(buildCard(ctx, profile)) }
    }

    private fun buildCard(ctx: android.content.Context, profile: UserProfile): View {
        val branchName = branches.firstOrNull { it.id == profile.branchId }?.name
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            val params = ViewGroup.MarginLayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(16), dp(8), dp(16), 0) }
            layoutParams = params
            setPadding(dp(16), dp(12), dp(16), dp(12))
            elevation = 2f
        }
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(ctx).apply {
            text = profile.displayName
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#1A1A1A"))
            textSize = 15f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(TextView(ctx).apply {
            text = if (profile.active) "ACTIVE" else "DISABLED"
            setBackgroundColor(if (profile.active) Color.parseColor("#4CAF50") else Color.parseColor("#888888"))
            setTextColor(Color.WHITE)
            setPadding(dp(8), dp(4), dp(8), dp(4))
            textSize = 11f
        })
        card.addView(header)

        card.addView(TextView(ctx).apply {
            text = profile.email
            setTextColor(Color.parseColor("#666666"))
            textSize = 12f
        })
        if (currentRole == Roles.STAFF || currentRole == Roles.RIDER) {
            card.addView(TextView(ctx).apply {
                text = "Branch: ${branchName ?: "(none)"}"
                setTextColor(Color.parseColor("#666666"))
                textSize = 12f
            })
        }

        val actions = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(Switch(ctx).apply {
            text = "Active"
            isChecked = profile.active
            setOnCheckedChangeListener { _, checked ->
                lifecycleScope.launch {
                    runCatching {
                        runCatching { adminFunctions.setUserActive(profile.uid, checked) }
                            .recoverCatching { usersRepo.setActive(profile.uid, checked) }
                            .getOrThrow()
                    }.onFailure { Toast.makeText(ctx, it.message ?: "Failed", Toast.LENGTH_LONG).show() }
                }
            }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        if (currentRole == Roles.STAFF || currentRole == Roles.RIDER) {
            actions.addView(Button(ctx).apply {
                text = "Branch"
                setOnClickListener { showAssignBranchDialog(profile) }
            })
        }
        card.addView(actions)
        return card
    }

    private fun showAssignBranchDialog(profile: UserProfile) {
        val ctx = requireContext()
        val labels = listOf("(none)") + branches.map { it.name }
        val ids = listOf<String?>(null) + branches.map { it.id }
        val current = ids.indexOfFirst { it == profile.branchId }.coerceAtLeast(0)
        AlertDialog.Builder(ctx)
            .setTitle("Assign branch")
            .setSingleChoiceItems(labels.toTypedArray(), current) { d, which ->
                lifecycleScope.launch {
                    runCatching { usersRepo.assignBranch(profile.uid, ids[which]) }
                        .onFailure { Toast.makeText(ctx, it.message ?: "Failed", Toast.LENGTH_LONG).show() }
                }
                d.dismiss()
            }
            .show()
    }

    private fun showCreateAccountDialog() {
        if (currentRole == Roles.CUSTOMER) {
            Toast.makeText(requireContext(), "Customers self sign-up via the login screen.", Toast.LENGTH_LONG).show()
            return
        }

        val ctx = requireContext()
        val column = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(0))
        }
        val etFirst = EditText(ctx).apply { hint = "First name" }
        val etLast = EditText(ctx).apply { hint = "Last name" }
        val etEmail = EditText(ctx).apply { hint = "Email" }
        val etPhone = EditText(ctx).apply { hint = "Phone" }
        val etPassword = EditText(ctx).apply { hint = "Initial password (min 6 chars)" }
        val branchSpinner = Spinner(ctx)
        column.addView(etFirst); column.addView(etLast); column.addView(etEmail)
        column.addView(etPhone); column.addView(etPassword)

        if (currentRole == Roles.STAFF || currentRole == Roles.RIDER) {
            val labels = listOf("(none)") + branches.map { it.name }
            branchSpinner.adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, labels)
            column.addView(TextView(ctx).apply {
                text = "Branch:"
                setPadding(0, dp(12), 0, 0)
            })
            column.addView(branchSpinner)
        }

        AlertDialog.Builder(ctx)
            .setTitle("Create ${currentRole.lowercase().replaceFirstChar { it.uppercase() }} Account")
            .setView(column)
            .setPositiveButton("Create") { d, _ ->
                val branchId = if (currentRole == Roles.STAFF || currentRole == Roles.RIDER) {
                    val pos = branchSpinner.selectedItemPosition
                    if (pos == 0) null else branches.getOrNull(pos - 1)?.id
                } else null

                if (currentRole == Roles.STAFF && branchId == null) {
                    Toast.makeText(ctx, "Staff requires a branch assignment.", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                lifecycleScope.launch {
                    runCatching {
                        adminFunctions.createUserWithRole(
                            email = etEmail.text.toString().trim(),
                            password = etPassword.text.toString(),
                            firstName = etFirst.text.toString().trim(),
                            lastName = etLast.text.toString().trim(),
                            phone = etPhone.text.toString().trim(),
                            role = currentRole,
                            branchId = branchId
                        )
                    }.onSuccess {
                        Toast.makeText(ctx, "Account created.", Toast.LENGTH_SHORT).show()
                    }.onFailure {
                        Toast.makeText(ctx, it.message ?: "Failed (deploy Cloud Functions to enable account creation).", Toast.LENGTH_LONG).show()
                    }
                }
                d.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        listener?.remove()
        branchListener?.remove()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
