package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class FeePlanType(val label: String) {
    MONTHLY("Monthly"),
    ONE_TIME("One-Time"),
    INSTALLMENT("Installment");

    companion object {
        fun fromRaw(raw: String): FeePlanType =
            entries.firstOrNull { it.name == raw } ?: MONTHLY
    }
}

enum class StudentStatus(val label: String) {
    ACTIVE("Active"),
    INACTIVE("Inactive");

    companion object {
        fun fromRaw(raw: String): StudentStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class PaymentMode(val label: String) {
    CASH("Cash"),
    UPI("UPI"),
    BANK("Bank"),
    CARD("Card");

    companion object {
        fun fromRaw(raw: String): PaymentMode =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class PaymentStatus(val label: String) {
    PAID("Paid"),
    PARTIAL("Partial"),
    PENDING("Pending");

    companion object {
        fun fromRaw(raw: String): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class ExpenseCategory(val label: String) {
    RENT("Rent"),
    SALARY("Salary"),
    ELECTRICITY("Electricity"),
    MATERIALS("Study Material"),
    MARKETING("Marketing"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String): ExpenseCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class InquirySource(val label: String) {
    WALK_IN("Walk-in"),
    REFERRAL("Referral"),
    WHATSAPP("WhatsApp"),
    CALL("Phone Call"),
    SOCIAL("Social Media");

    companion object {
        fun fromRaw(raw: String): InquirySource =
            entries.firstOrNull { it.name == raw } ?: WALK_IN
    }
}

enum class InquiryStatus(val label: String) {
    NEW("New"),
    FOLLOW_UP("Follow-up"),
    CONVERTED("Converted"),
    CLOSED("Closed");

    companion object {
        fun fromRaw(raw: String): InquiryStatus =
            entries.firstOrNull { it.name == raw } ?: NEW
    }
}

enum class AttendanceMark {
    PRESENT, ABSENT, LATE
}

@Keep
@IgnoreExtraProperties
data class InstituteSettings(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val instituteName: String = "My Coaching Institute",
    val ownerName: String = "",
    val phone: String = "",
    val address: String = "",
    val currencySymbol: String = "₹",
    val defaultDueDay: Long = 10L,
    val receiptPrefix: String = "CD",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Batch(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val subject: String = "",
    val scheduleDays: String = "Mon–Sat",
    val timing: String = "",
    val monthlyFee: Long = 0L,
    val feePlanType: String = FeePlanType.MONTHLY.name,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Student(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val rollNumber: String = "",
    val name: String = "",
    val phone: String = "",
    val parentName: String = "",
    val parentPhone: String = "",
    val batchId: String = "",
    val batchName: String = "",
    val monthlyFee: Long = 0L,
    val discount: Long = 0L,
    val feePlanType: String = FeePlanType.MONTHLY.name,
    val dueDay: Long = 10L,
    val admissionDate: String = "",
    val status: String = StudentStatus.ACTIVE.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val netPayableFee: Long
        get() = (monthlyFee - discount).coerceAtLeast(0L)
}

@Keep
@IgnoreExtraProperties
data class FeePayment(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val batchId: String = "",
    val batchName: String = "",
    val billingMonth: String = "",
    val amountDue: Long = 0L,
    val discount: Long = 0L,
    val amountPaid: Long = 0L,
    val paymentMode: String = PaymentMode.CASH.name,
    val status: String = PaymentStatus.PAID.name,
    val receiptNumber: String = "",
    val paidDate: String = "",
    val dueDate: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val balanceRemaining: Long
        get() = (amountDue - discount - amountPaid).coerceAtLeast(0L)
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val batchId: String = "",
    val batchName: String = "",
    val date: String = "",
    val presentIds: List<String> = emptyList(),
    val absentIds: List<String> = emptyList(),
    val lateIds: List<String> = emptyList(),
    val presentCount: Long = 0L,
    val absentCount: Long = 0L,
    val lateCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val totalCount: Long
        get() = presentCount + absentCount + lateCount
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val title: String = "",
    val category: String = ExpenseCategory.OTHER.name,
    val amount: Long = 0L,
    val date: String = "",
    val paymentMode: String = PaymentMode.CASH.name,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Inquiry(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val studentName: String = "",
    val phone: String = "",
    val parentPhone: String = "",
    val interestedBatch: String = "",
    val source: String = InquirySource.WALK_IN.name,
    val status: String = InquiryStatus.NEW.name,
    val followUpDate: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class StudentFeeSummary(
    val student: Student,
    val billingMonth: String,
    val netDue: Long,
    val paidThisMonth: Long,
    val remaining: Long,
    val status: FeeDueState,
    val dueDate: String,
    val latestPayment: FeePayment?
)

enum class FeeDueState(val label: String) {
    PAID("Paid"),
    PARTIAL("Partial"),
    DUE("Due"),
    OVERDUE("Overdue")
}

object CoachingFormatters {
    private val indianLocale = Locale.Builder().setLanguage("en").setRegion("IN").build()

    fun formatMoney(amount: Long, symbol: String = "₹"): String {
        val nf = NumberFormat.getNumberInstance(indianLocale)
        nf.maximumFractionDigits = 0
        return "$symbol${nf.format(amount)}"
    }

    fun todayIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun currentMonthIso(): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    fun shiftMonth(monthIso: String, delta: Int): String {
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
        val cal = Calendar.getInstance()
        cal.time = try {
            sdf.parse(monthIso) ?: Date()
        } catch (_: Exception) {
            Date()
        }
        cal.add(Calendar.MONTH, delta)
        return sdf.format(cal.time)
    }

    fun shiftDate(dateIso: String, deltaDays: Int): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        cal.time = try {
            sdf.parse(dateIso) ?: Date()
        } catch (_: Exception) {
            Date()
        }
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        return sdf.format(cal.time)
    }

    fun formatMonthDisplay(monthIso: String): String {
        return try {
            val inFmt = SimpleDateFormat("yyyy-MM", Locale.US)
            val outFmt = SimpleDateFormat("MMM yyyy", Locale.US)
            val date = inFmt.parse(monthIso) ?: return monthIso
            outFmt.format(date)
        } catch (_: Exception) {
            monthIso
        }
    }

    fun formatDateDisplay(dateIso: String): String {
        if (dateIso.isBlank()) return "-"
        return try {
            val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val outFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)
            val date = inFmt.parse(dateIso) ?: return dateIso
            outFmt.format(date)
        } catch (_: Exception) {
            dateIso
        }
    }

    fun formatShortDate(dateIso: String): String {
        if (dateIso.isBlank()) return "-"
        return try {
            val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val outFmt = SimpleDateFormat("dd MMM", Locale.US)
            val date = inFmt.parse(dateIso) ?: return dateIso
            outFmt.format(date)
        } catch (_: Exception) {
            dateIso
        }
    }

    fun buildDueDate(billingMonth: String, dueDay: Long): String {
        val day = dueDay.coerceIn(1L, 28L)
        return "$billingMonth-${day.toString().padStart(2, '0')}"
    }

    fun generateReceiptNumber(prefix: String, billingMonth: String, sequence: Int): String {
        val cleanPrefix = prefix.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "").ifBlank { "CD" }.take(8)
        val monthCompact = billingMonth.replace("-", "")
        val suffix = sequence.toString().padStart(3, '0')
        return "$cleanPrefix-$monthCompact-$suffix"
    }

    fun initials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> "ST"
            parts.size == 1 -> parts[0].take(2).uppercase(Locale.US)
            else -> (parts[0].take(1) + parts[1].take(1)).uppercase(Locale.US)
        }
    }
}
