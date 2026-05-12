package com.example.myfirstapp

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.myfirstapp.admin.AdminAnalytics
import com.example.myfirstapp.admin.AdminBranches
import com.example.myfirstapp.admin.AdminCustomers
import com.example.myfirstapp.admin.AdminDashboard
import com.example.myfirstapp.admin.AdminMenuFragment
import com.example.myfirstapp.auth.Login
import com.example.myfirstapp.customer.Cart
import com.example.myfirstapp.customer.Home
import com.example.myfirstapp.customer.Menu
import com.example.myfirstapp.customer.Tracker
import com.example.myfirstapp.data.UserSession
import com.example.myfirstapp.data.model.Roles
import com.example.myfirstapp.data.repo.AuthRepository
import com.example.myfirstapp.rider.RiderDashboard
import com.example.myfirstapp.staff.StaffDashboard
import com.example.myfirstapp.staff.StaffProfileSettingsFragment
import com.example.myfirstapp.staff.StaffSettingsFragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.navigation.NavigationView
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    lateinit var drawerLayout: DrawerLayout
    private lateinit var bottomNav: BottomNavigationView
    private lateinit var navigationDrawer: NavigationView

    private val authRepo = AuthRepository()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (FirebaseAuth.getInstance().currentUser == null) {
            redirectToLogin()
            return
        }

        setContentView(R.layout.activity_main)

        drawerLayout = findViewById(R.id.drawer_layout)
        bottomNav = findViewById(R.id.bottom_navigation)
        navigationDrawer = findViewById(R.id.navigation_drawer)

        navigationDrawer.setNavigationItemSelectedListener { item ->
            if (item.itemId == R.id.nav_logout) {
                logout()
                true
            } else {
                drawerLayout.closeDrawer(GravityCompat.START)
                false
            }
        }

        if (UserSession.profile == null) {
            lifecycleScope.launch {
                runCatching { authRepo.loadCurrentProfile() }
                    .onSuccess { profile ->
                        if (profile == null || !profile.active) {
                            Toast.makeText(this@MainActivity, "Account inactive. Logging out.", Toast.LENGTH_SHORT).show()
                            logout()
                            return@onSuccess
                        }
                        applyRoleUI(profile.role)
                        updateNavHeader()
                    }
                    .onFailure {
                        Toast.makeText(this@MainActivity, "Failed to load profile: ${it.message}", Toast.LENGTH_LONG).show()
                        logout()
                    }
            }
        } else {
            applyRoleUI(UserSession.role ?: Roles.CUSTOMER)
            updateNavHeader()
        }
    }

    private fun applyRoleUI(role: String) {
        when (role) {
            Roles.ADMIN -> setupAdminUI()
            Roles.STAFF -> setupStaffUI()
            Roles.RIDER -> setupRiderUI()
            else -> setupCustomerUI()
        }
    }

    private fun setupCustomerUI() {
        bottomNav.menu.clear()
        bottomNav.inflateMenu(R.menu.bottom_nav_menu)

        replaceFragment(Home())

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> replaceFragment(Home())
                R.id.nav_menu -> replaceFragment(Menu())
                R.id.nav_vouchers -> replaceFragment(Cart())
                R.id.nav_tracker -> replaceFragment(Tracker())
            }
            true
        }
    }

    private fun setupStaffUI() {
        bottomNav.menu.clear()
        bottomNav.inflateMenu(R.menu.staff_bottom_nav_menu)

        replaceFragment(StaffDashboard())
        drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED)

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_staff_orders -> replaceFragment(StaffDashboard())
                R.id.nav_staff_history -> replaceFragment(StaffDashboard())
                R.id.nav_staff_profile -> replaceFragment(StaffProfileSettingsFragment())
                R.id.nav_staff_settings -> replaceFragment(StaffSettingsFragment())
            }
            true
        }
    }

    private fun setupRiderUI() {
        bottomNav.menu.clear()
        bottomNav.inflateMenu(R.menu.rider_bottom_nav_menu)

        replaceFragment(RiderDashboard())
        drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED)

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_rider_active -> replaceFragment(RiderDashboard.newInstance(filterCompleted = false))
                R.id.nav_rider_history -> replaceFragment(RiderDashboard.newInstance(filterCompleted = true))
                R.id.nav_rider_profile -> replaceFragment(StaffProfileSettingsFragment())
            }
            true
        }
    }

    private fun setupAdminUI() {
        bottomNav.menu.clear()
        bottomNav.inflateMenu(R.menu.admin_bottom_nav_menu)

        replaceFragment(AdminDashboard())
        drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED)

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_admin_dashboard -> replaceFragment(AdminDashboard())
                R.id.nav_admin_branches -> replaceFragment(AdminBranches())
                R.id.nav_admin_customers -> replaceFragment(AdminCustomers())
                R.id.nav_admin_analytics -> replaceFragment(AdminMenuFragment())
            }
            true
        }
    }

    private fun updateNavHeader() {
        val headerView: View = navigationDrawer.getHeaderView(0)
        val tvNavName = headerView.findViewById<TextView>(R.id.nav_user_name)
        val tvNavEmail = headerView.findViewById<TextView>(R.id.nav_user_email)
        val profile = UserSession.profile
        tvNavName.text = profile?.displayName ?: "Guest"
        tvNavEmail.text = profile?.email ?: ""
    }

    private fun replaceFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment)
            .commit()
    }

    fun openDrawer() {
        drawerLayout.openDrawer(GravityCompat.START)
    }

    fun logout() {
        authRepo.signOut()
        redirectToLogin()
    }

    private fun redirectToLogin() {
        val intent = Intent(this, Login::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}
