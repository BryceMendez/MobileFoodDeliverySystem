package com.example.myfirstapp.auth

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.myfirstapp.MainActivity
import com.example.myfirstapp.R
import com.example.myfirstapp.data.repo.AuthRepository
import kotlinx.coroutines.launch

/**
 * Customer self-signup. Staff/Rider/Admin accounts are provisioned by an admin
 * via Cloud Functions, so this screen no longer exposes a role picker.
 */
class Signin : Fragment() {

    private val authRepo = AuthRepository()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_signin, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val nextBtn = view.findViewById<Button>(R.id.btnNext)
        val rbTerms = view.findViewById<RadioButton>(R.id.rbTerms)
        val etFirstName = view.findViewById<EditText>(R.id.etFirstName)
        val etLastName = view.findViewById<EditText>(R.id.etLastName)
        val etEmail = view.findViewById<EditText>(R.id.etEmail)
        val etMobile = view.findViewById<EditText>(R.id.etMobile)
        val etPassword = view.findViewById<EditText>(R.id.etPassword)
        val etConfirmPassword = view.findViewById<EditText>(R.id.etConfirmPassword)
        val tilUserType = view.findViewById<View>(R.id.tilUserType)
        val btnBack = view.findViewById<ImageButton>(R.id.btnBack)

        // Hide role selector — customer self-signup only.
        tilUserType.visibility = View.GONE

        btnBack.setOnClickListener { requireActivity().onBackPressed() }

        nextBtn.setOnClickListener {
            val firstName = etFirstName.text.toString().trim()
            val lastName = etLastName.text.toString().trim()
            val email = etEmail.text.toString().trim()
            val mobile = etMobile.text.toString().trim()
            val password = etPassword.text.toString()
            val confirmPass = etConfirmPassword.text.toString()

            if (firstName.isEmpty() || lastName.isEmpty() || email.isEmpty() || mobile.isEmpty() || password.isEmpty()) {
                Toast.makeText(context, "Please fill in all fields", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (password.length < 6) {
                Toast.makeText(context, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (password != confirmPass) {
                Toast.makeText(context, "Passwords do not match", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (!rbTerms.isChecked) {
                Toast.makeText(context, "Please agree to the Terms and Conditions", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            nextBtn.isEnabled = false
            lifecycleScope.launch {
                runCatching {
                    authRepo.signUpCustomer(
                        email = email,
                        password = password,
                        firstName = firstName,
                        lastName = lastName,
                        phone = mobile
                    )
                }.onSuccess {
                    Toast.makeText(context, "Account Created Successfully!", Toast.LENGTH_SHORT).show()
                    val intent = Intent(requireActivity(), MainActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    startActivity(intent)
                    requireActivity().finish()
                }.onFailure { err ->
                    Toast.makeText(context, err.message ?: "Sign up failed", Toast.LENGTH_LONG).show()
                    nextBtn.isEnabled = true
                }
            }
        }
    }
}
