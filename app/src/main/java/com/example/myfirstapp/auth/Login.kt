package com.example.myfirstapp.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.myfirstapp.MainActivity
import com.example.myfirstapp.R
import com.example.myfirstapp.data.UserSession
import com.example.myfirstapp.data.repo.AuthRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class Login : AppCompatActivity() {

    private val authRepo = AuthRepository()
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.fragment_loginpage)

        // Initialize Firebase
        auth = FirebaseAuth.getInstance()

        // Initialize UI Elements
        val etEmail = findViewById<EditText>(R.id.etLoginEmail)
        val etPassword = findViewById<EditText>(R.id.etLoginPassword)
        val btnLogin = findViewById<Button>(R.id.btnLoginNext)
        val tvCreateAccount = findViewById<TextView>(R.id.tvCreateAccount)
        val loginUiContent = findViewById<ScrollView>(R.id.login_ui_content)

        // Fix for deprecated onBackPressed
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (supportFragmentManager.backStackEntryCount > 0) {
                    supportFragmentManager.popBackStack()
                    loginUiContent.visibility = View.VISIBLE
                } else {
                    isEnabled = false // Disable this callback to allow default behavior
                    onBackPressedDispatcher.onBackPressed() // Closes the app/activity
                }
            }
        })

        // Check for existing session
        if (auth.currentUser != null) {
            tryRestoreSessionAndContinue()
        }

        tvCreateAccount.setOnClickListener {
            loginUiContent.visibility = View.GONE
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragment_container_login, Signin())
                .addToBackStack(null)
                .commit()
        }

        btnLogin.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString()

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Please enter credentials", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnLogin.isEnabled = false
            lifecycleScope.launch {
                runCatching { authRepo.signInAndLoadProfile(email, password) }
                    .onSuccess {
                        Toast.makeText(this@Login, "Welcome, ${it.firstName.ifEmpty { it.email }}!", Toast.LENGTH_SHORT).show()
                        goToMain()
                    }
                    .onFailure {
                        Toast.makeText(this@Login, it.message ?: "Login failed", Toast.LENGTH_LONG).show()
                        btnLogin.isEnabled = true
                    }
            }
        }
    }

    private fun tryRestoreSessionAndContinue() {
        lifecycleScope.launch {
            runCatching { authRepo.loadCurrentProfile() }
                .onSuccess { profile ->
                    if (profile == null || !profile.active) {
                        auth.signOut()
                        UserSession.clear()
                        return@onSuccess
                    }
                    goToMain()
                }
        }
    }

    private fun goToMain() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}