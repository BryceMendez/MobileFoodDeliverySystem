package com.example.myfirstapp.staff

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.myfirstapp.MainActivity
import com.example.myfirstapp.R
import com.example.myfirstapp.data.UserSession
import com.example.myfirstapp.data.repo.BranchesRepository
import kotlinx.coroutines.launch

class StaffProfileSettingsFragment : Fragment() {

    private val branchesRepo = BranchesRepository()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_staff_profile_settings, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val tvProfileName = view.findViewById<TextView>(R.id.tvProfileName)
        val tvProfileRole = view.findViewById<TextView>(R.id.tvProfileRole)
        val tvProfileBranch = view.findViewById<TextView>(R.id.tvProfileBranch)
        val tvInfoName = view.findViewById<TextView>(R.id.tvInfoName)
        val tvInfoEmail = view.findViewById<TextView>(R.id.tvInfoEmail)
        val tvInfoPhone = view.findViewById<TextView>(R.id.tvInfoPhone)
        val btnLogout = view.findViewById<Button>(R.id.btnLogoutStaff)

        val profile = UserSession.profile
        if (profile != null) {
            tvProfileName.text = profile.displayName
            tvInfoName.text = profile.displayName
            tvInfoEmail.text = profile.email
            tvInfoPhone.text = if (profile.phone.isBlank()) "Not provided" else profile.phone
            tvProfileRole.text = profile.role
        }

        if (!profile?.branchId.isNullOrBlank()) {
            lifecycleScope.launch {
                runCatching { branchesRepo.get(profile!!.branchId!!) }
                    .onSuccess { branch ->
                        if (branch != null) {
                            tvProfileBranch.text = branch.name
                            tvProfileBranch.visibility = View.VISIBLE
                        }
                    }
            }
        } else {
            tvProfileBranch.visibility = View.GONE
        }

        btnLogout.setOnClickListener {
            (activity as? MainActivity)?.logout()
        }
    }
}
