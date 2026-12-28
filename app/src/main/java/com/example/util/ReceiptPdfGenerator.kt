package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.CoachingFormatters
import com.example.data.FeePayment
import com.example.data.InstituteSettings
import com.example.data.PaymentMode
import java.io.File
import java.io.FileOutputStream

object ReceiptPdfGenerator {

    fun generateAndShareReceipt(
        context: Context,
        settings: InstituteSettings,
        payment: FeePayment,
        parentPhone: String = ""
    ): Result<File> = try {
        val receiptsDir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val safeReceipt = payment.receiptNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(receiptsDir, "Receipt_$safeReceipt.pdf")

        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 portrait
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        val emerald = Color.parseColor("#0B6E4F")
        val mintBg = Color.parseColor("#E6F4EE")
        val ink = Color.parseColor("#141C18")
        val muted = Color.parseColor("#5A6860")
        val hairline = Color.parseColor("#D6DDD8")
        val amber = Color.parseColor("#D97706")

        // Header banner
        val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emerald }
        canvas.drawRoundRect(RectF(36f, 36f, 559f, 150f), 16f, 16f, bannerPaint)

        val whiteTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D1FAE5")
            textSize = 12f
        }
        canvas.drawText(settings.instituteName.ifBlank { "Coaching Institute" }, 58f, 80f, whiteTitle)
        if (settings.address.isNotBlank()) {
            canvas.drawText(settings.address, 58f, 102f, whiteSub)
        }
        val contactLine = listOfNotNull(
            settings.ownerName.takeIf { it.isNotBlank() },
            settings.phone.takeIf { it.isNotBlank() }?.let { "Ph: $it" }
        ).joinToString("  •  ")
        if (contactLine.isNotBlank()) {
            canvas.drawText(contactLine, 58f, 122f, whiteSub)
        }

        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F59E0B") }
        canvas.drawRoundRect(RectF(420f, 56f, 536f, 86f), 8f, 8f, badgePaint)
        val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("FEE RECEIPT", 478f, 75f, badgeText)

        // Meta row
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = muted; textSize = 11f }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hairline; strokeWidth = 1f }

        var y = 186f
        canvas.drawText("RECEIPT NO.", 44f, y, labelPaint)
        canvas.drawText("PAYMENT DATE", 230f, y, labelPaint)
        canvas.drawText("BILLING MONTH", 415f, y, labelPaint)
        y += 20f
        canvas.drawText(payment.receiptNumber, 44f, y, valuePaint)
        canvas.drawText(CoachingFormatters.formatDateDisplay(payment.paidDate), 230f, y, valuePaint)
        canvas.drawText(CoachingFormatters.formatMonthDisplay(payment.billingMonth), 415f, y, valuePaint)
        y += 22f
        canvas.drawLine(44f, y, 551f, y, linePaint)

        // Student box
        y += 24f
        val infoBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mintBg }
        canvas.drawRoundRect(RectF(44f, y, 551f, y + 84f), 12f, 12f, infoBg)
        canvas.drawText("RECEIVED FROM", 62f, y + 26f, labelPaint)
        val studentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(payment.studentName, 62f, y + 50f, studentPaint)
        canvas.drawText("Batch: ${payment.batchName}", 62f, y + 70f, labelPaint)
        if (parentPhone.isNotBlank()) {
            val rightMuted = Paint(labelPaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("Contact: $parentPhone", 533f, y + 70f, rightMuted)
        }

        // Breakdown table
        y += 120f
        val sym = settings.currencySymbol.ifBlank { "Rs." }
        val tableHeaderBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EEF1EC") }
        canvas.drawRoundRect(RectF(44f, y, 551f, y + 34f), 6f, 6f, tableHeaderBg)
        canvas.drawText("DESCRIPTION", 62f, y + 21f, labelPaint)
        val rightLabel = Paint(labelPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("AMOUNT", 533f, y + 21f, rightLabel)

        val rows = listOf(
            "Tuition Fee (${CoachingFormatters.formatMonthDisplay(payment.billingMonth)})" to CoachingFormatters.formatMoney(payment.amountDue, sym),
            "Discount / Concession" to "- ${CoachingFormatters.formatMoney(payment.discount, sym)}",
            "Payment Mode" to PaymentMode.fromRaw(payment.paymentMode).label,
            "Amount Paid" to CoachingFormatters.formatMoney(payment.amountPaid, sym)
        )
        y += 58f
        val rightValue = Paint(valuePaint).apply { textAlign = Paint.Align.RIGHT }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = 13f }
        rows.forEachIndexed { idx, (label, amount) ->
            val isPaidRow = idx == rows.lastIndex
            canvas.drawText(label, 62f, y, if (isPaidRow) valuePaint else bodyPaint)
            canvas.drawText(amount, 533f, y, if (isPaidRow) Paint(rightValue).apply { color = emerald; textSize = 15f } else rightValue)
            y += 14f
            canvas.drawLine(58f, y, 537f, y, linePaint)
            y += 28f
        }

        // Balance summary
        val balance = payment.balanceRemaining
        val balBox = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (balance > 0L) Color.parseColor("#FEF3C7") else mintBg
        }
        canvas.drawRoundRect(RectF(44f, y, 551f, y + 54f), 10f, 10f, balBox)
        val statusText = if (balance > 0L) "Balance Remaining" else "Status: PAID IN FULL"
        canvas.drawText(
            statusText,
            62f,
            y + 32f,
            Paint(valuePaint).apply { color = if (balance > 0L) amber else emerald }
        )
        canvas.drawText(
            CoachingFormatters.formatMoney(balance, sym),
            533f,
            y + 33f,
            Paint(rightValue).apply {
                color = if (balance > 0L) amber else emerald
                textSize = 18f
            }
        )

        if (payment.note.isNotBlank()) {
            y += 84f
            canvas.drawText("Notes: ${payment.note}", 44f, y, labelPaint)
        }

        // Footer
        canvas.drawLine(375f, 710f, 545f, 710f, linePaint)
        val sigPaint = Paint(labelPaint).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText("Authorized Signature", 460f, 728f, sigPaint)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 10f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Digitally generated fee receipt via ClassDesk", 297f, 792f, footerPaint)

        pdf.finishPage(page)
        FileOutputStream(file).use { out -> pdf.writeTo(out) }
        pdf.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Fee Receipt ${payment.receiptNumber} - ${payment.studentName}")
            putExtra(
                Intent.EXTRA_TEXT,
                "Dear Parent, please find the fee receipt (${payment.receiptNumber}) for ${payment.studentName} - ${CoachingFormatters.formatMonthDisplay(payment.billingMonth)}."
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Fee Receipt PDF"))
        Result.success(file)
    } catch (e: Exception) {
        Result.failure(e)
    }
}
