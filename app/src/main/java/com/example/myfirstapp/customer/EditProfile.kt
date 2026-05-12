package com.example.myfirstapp.customer

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import com.example.myfirstapp.R
import com.example.myfirstapp.data.UserSession

class EditProfile : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_editprofile, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val tvName = view.findViewById<TextView>(R.id.tvProfileName)
        val tvEmail = view.findViewById<TextView>(R.id.tvProfileEmail)
        val tvMobile = view.findViewById<TextView>(R.id.tvProfileMobile)
        val btnBack = view.findViewById<ImageView>(R.id.btnBack)

        btnBack.setOnClickListener { parentFragmentManager.popBackStack() }

        val profile = UserSession.profile
        tvName.text = profile?.displayName ?: "User"
        tvEmail.text = profile?.email ?: ""
        tvMobile.text = profile?.phone ?: ""
    }
}
