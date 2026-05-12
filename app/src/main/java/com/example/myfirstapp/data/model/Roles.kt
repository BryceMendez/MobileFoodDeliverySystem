package com.example.myfirstapp.data.model

object Roles {
    const val ADMIN = "ADMIN"
    const val STAFF = "STAFF"
    const val RIDER = "RIDER"
    const val CUSTOMER = "CUSTOMER"

    fun normalize(value: String?): String =
        when (value?.trim()?.uppercase()) {
            ADMIN -> ADMIN
            STAFF -> STAFF
            RIDER -> RIDER
            else -> CUSTOMER
        }
}
