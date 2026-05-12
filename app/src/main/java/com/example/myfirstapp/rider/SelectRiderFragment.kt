package com.example.myfirstapp.rider

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.myfirstapp.data.UserSession
import com.example.myfirstapp.data.model.Roles
import com.example.myfirstapp.data.model.UserProfile
import com.example.myfirstapp.data.repo.OrdersRepository
import com.example.myfirstapp.data.repo.UsersRepository
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch

class SelectRiderFragment : Fragment() {

    companion object {
        private const val ARG_ORDER_ID = "order_id"

        fun newInstance(orderId: String): SelectRiderFragment {
            return SelectRiderFragment().apply {
                arguments = Bundle().apply { putString(ARG_ORDER_ID, orderId) }
            }
        }
    }

    private val usersRepo = UsersRepository()
    private val ordersRepo = OrdersRepository()
    private var listener: ListenerRegistration? = null
    private var orderId: String = ""
    private lateinit var listContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        orderId = arguments?.getString(ARG_ORDER_ID).orEmpty()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val ctx = requireContext()
        val root = ScrollView(ctx).apply { setBackgroundColor(Color.parseColor("#F5F5F5")) }
        val column = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }

        column.addView(TextView(ctx).apply {
            text = "Assign a Rider"
            textSize = 22f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#1A1A1A"))
        })
        column.addView(TextView(ctx).apply {
            text = "Order #${orderId.takeLast(6).uppercase()}"
            setTextColor(Color.parseColor("#666666"))
            setPadding(0, dp(4), 0, dp(8))
        })

        listContainer = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }
        column.addView(listContainer)

        column.addView(Button(ctx).apply {
            text = "Cancel"
            setOnClickListener { parentFragmentManager.popBackStack() }
        })

        root.addView(column)
        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        listener = usersRepo.listenByRole(Roles.RIDER, ::renderRiders) { err ->
            Toast.makeText(requireContext(), err.message ?: "Failed to load riders", Toast.LENGTH_LONG).show()
        }
    }

    private fun renderRiders(riders: List<UserProfile>) {
        val ctx = context ?: return
        listContainer.removeAllViews()
        val active = riders.filter { it.active }
        if (active.isEmpty()) {
            listContainer.addView(TextView(ctx).apply {
                text = "No active riders are available."
                setTextColor(Color.parseColor("#888888"))
                setPadding(0, dp(16), 0, 0)
            })
            return
        }
        active.forEach { rider ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                setBackgroundColor(Color.WHITE)
                val params = ViewGroup.MarginLayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, dp(8), 0, 0) }
                layoutParams = params
                setPadding(dp(12), dp(12), dp(12), dp(12))
            }
            val info = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            info.addView(TextView(ctx).apply {
                text = rider.displayName.ifBlank { rider.email }
                setTextColor(Color.parseColor("#1A1A1A"))
                setTypeface(typeface, Typeface.BOLD)
            })
            info.addView(TextView(ctx).apply {
                text = rider.phone.ifBlank { rider.email }
                setTextColor(Color.parseColor("#666666"))
                textSize = 12f
            })
            row.addView(info)
            row.addView(Button(ctx).apply {
                text = "Assign"
                setBackgroundColor(Color.parseColor("#800000"))
                setTextColor(Color.WHITE)
                setOnClickListener { assign(rider) }
            })
            listContainer.addView(row)
        }
    }

    private fun assign(rider: UserProfile) {
        val staffUid = UserSession.uid ?: return
        if (orderId.isBlank()) {
            Toast.makeText(requireContext(), "Missing order id", Toast.LENGTH_SHORT).show()
            return
        }
        lifecycleScope.launch {
            runCatching {
                ordersRepo.assignRider(orderId, staffUid, rider.uid, rider.displayName)
            }.onSuccess {
                Toast.makeText(requireContext(), "${rider.displayName} assigned", Toast.LENGTH_SHORT).show()
                parentFragmentManager.popBackStack()
            }.onFailure {
                Toast.makeText(requireContext(), it.message ?: "Failed", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        listener?.remove()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
