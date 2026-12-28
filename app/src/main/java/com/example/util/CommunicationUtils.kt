package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object CommunicationUtils {

    private fun cleanIndianPhone(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "91$digits"
            digits.startsWith("0") && digits.length == 11 -> "91${digits.drop(1)}"
            else -> digits
        }
    }

    fun dialPhone(context: Context, rawPhone: String) {
        val digits = rawPhone.filter { it.isDigit() || it == '+' }
        if (digits.isBlank()) {
            Toast.makeText(context, "Phone number not saved", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits"))
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "No dialer app available", Toast.LENGTH_SHORT).show()
        }
    }

    fun sendSms(context: Context, rawPhone: String, message: String) {
        val digits = rawPhone.filter { it.isDigit() || it == '+' }
        if (digits.isBlank()) {
            Toast.makeText(context, "Phone number not saved", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$digits")).apply {
                putExtra("sms_body", message)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to open SMS app", Toast.LENGTH_SHORT).show()
        }
    }

    fun sendWhatsApp(context: Context, rawPhone: String, message: String) {
        val phone = cleanIndianPhone(rawPhone)
        try {
            val encoded = Uri.encode(message)
            val url = if (phone.isNotBlank()) "https://wa.me/$phone?text=$encoded" else "https://wa.me/?text=$encoded"
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        } catch (_: Exception) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            }
            context.startActivity(Intent.createChooser(fallback, "Send Reminder"))
        }
    }
}
