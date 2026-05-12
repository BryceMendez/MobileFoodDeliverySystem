package com.example.myfirstapp.staff

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.fragment.app.Fragment

/**
 * Deprecated: order detail handling moved into [PreparingOrderFragment]
 * which is Firestore-driven and handles every status. Kept as a no-op
 * placeholder so any lingering navigation references continue to compile.
 */
class OrderReadyFragment : Fragment() {
    companion object {
        fun newInstance(orderId: String): OrderReadyFragment =
            OrderReadyFragment().apply {
                arguments = Bundle().apply { putString("arg_order_id", orderId) }
            }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return FrameLayout(requireContext())
    }
}
