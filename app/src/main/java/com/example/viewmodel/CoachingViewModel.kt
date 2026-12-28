package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AttendanceRecord
import com.example.data.Batch
import com.example.data.CoachingFormatters
import com.example.data.CoachingRepository
import com.example.data.Expense
import com.example.data.FeeDueState
import com.example.data.FeePayment
import com.example.data.Inquiry
import com.example.data.InquiryStatus
import com.example.data.InstituteSettings
import com.example.data.PaymentMode
import com.example.data.PaymentStatus
import com.example.data.Student
import com.example.data.StudentFeeSummary
import com.example.data.StudentStatus
import com.example.data.UiState
import com.example.data.friendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BatchMetric(
    val batch: Batch,
    val studentCount: Int,
    val monthlyExpected: Long,
    val monthlyCollected: Long
)

data class DashboardSummary(
    val activeStudents: Int,
    val totalBatches: Int,
    val collectedThisMonth: Long,
    val expectedThisMonth: Long,
    val pendingThisMonth: Long,
    val overdueCount: Int,
    val expensesThisMonth: Long,
    val netProfitThisMonth: Long,
    val todayPresent: Long,
    val todayTotalMarked: Long,
    val openInquiries: Int,
    val dueFollowUps: List<StudentFeeSummary>,
    val batchMetrics: List<BatchMetric>,
    val recentPayments: List<FeePayment>
)

class CoachingViewModel(
    private val repository: CoachingRepository,
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String
) : ViewModel() {

    private fun <T> Flow<T>.toUiStateFlow(tag: String, fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(tag, fallbackError, rootError)
                emit(UiState.Error(friendlyFirestoreMessage(rootError, fallbackError)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val settingsState: StateFlow<UiState<InstituteSettings?>> =
        repository.observeSettings(currentUserId)
            .toUiStateFlow("CoachingVM", "Failed to load institute settings")

    val batchesState: StateFlow<UiState<List<Batch>>> =
        repository.observeBatches(currentUserId)
            .map { list -> list.sortedBy { it.name.lowercase() } }
            .toUiStateFlow("CoachingVM", "Failed to load batches")

    val studentsState: StateFlow<UiState<List<Student>>> =
        repository.observeStudents(currentUserId)
            .map { list -> list.sortedBy { it.name.lowercase() } }
            .toUiStateFlow("CoachingVM", "Failed to load students")

    val paymentsState: StateFlow<UiState<List<FeePayment>>> =
        repository.observePayments(currentUserId)
            .map { list -> list.sortedWith(compareByDescending<FeePayment> { it.paidDate }.thenByDescending { it.receiptNumber }) }
            .toUiStateFlow("CoachingVM", "Failed to load fee payments")

    val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> =
        repository.observeAttendance(currentUserId)
            .map { list -> list.sortedByDescending { it.date } }
            .toUiStateFlow("CoachingVM", "Failed to load attendance")

    val expensesState: StateFlow<UiState<List<Expense>>> =
        repository.observeExpenses(currentUserId)
            .map { list -> list.sortedByDescending { it.date } }
            .toUiStateFlow("CoachingVM", "Failed to load expenses")

    val inquiriesState: StateFlow<UiState<List<Inquiry>>> =
        repository.observeInquiries(currentUserId)
            .map { list -> list.sortedWith(compareBy<Inquiry> { it.status == InquiryStatus.CONVERTED.name || it.status == InquiryStatus.CLOSED.name }.thenByDescending { it.followUpDate }) }
            .toUiStateFlow("CoachingVM", "Failed to load inquiries")

    private val _selectedBillingMonth = MutableStateFlow(CoachingFormatters.currentMonthIso())
    val selectedBillingMonth: StateFlow<String> = _selectedBillingMonth.asStateFlow()

    private val _selectedAttendanceDate = MutableStateFlow(CoachingFormatters.todayIso())
    val selectedAttendanceDate: StateFlow<String> = _selectedAttendanceDate.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    val effectiveSettings: StateFlow<InstituteSettings> = settingsState
        .map { state ->
            (state as? UiState.Success)?.data ?: InstituteSettings(
                ownerId = currentUserId,
                instituteName = userDisplayName.ifBlank { "My Coaching Institute" }.let {
                    if (it.contains("Academy", ignoreCase = true) || it.contains("Coaching", ignoreCase = true)) it
                    else "$it Classes"
                },
                ownerName = userDisplayName,
                currencySymbol = "₹",
                defaultDueDay = 10L,
                receiptPrefix = "CD"
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = InstituteSettings(
                ownerId = currentUserId,
                instituteName = "My Coaching Institute",
                ownerName = userDisplayName
            )
        )

    fun shiftBillingMonth(delta: Int) {
        _selectedBillingMonth.value = CoachingFormatters.shiftMonth(_selectedBillingMonth.value, delta)
    }

    fun setAttendanceDate(dateIso: String) {
        _selectedAttendanceDate.value = dateIso
    }

    fun shiftAttendanceDate(deltaDays: Int) {
        _selectedAttendanceDate.value = CoachingFormatters.shiftDate(_selectedAttendanceDate.value, deltaDays)
    }

    fun computeFeeSummaries(
        students: List<Student>,
        payments: List<FeePayment>,
        billingMonth: String
    ): List<StudentFeeSummary> {
        val today = CoachingFormatters.todayIso()
        val monthPayments = payments.filter { it.billingMonth == billingMonth }.groupBy { it.studentId }
        return students
            .filter { it.status == StudentStatus.ACTIVE.name }
            .map { student ->
                val studentPayments = monthPayments[student.id].orEmpty()
                val paid = studentPayments.sumOf { it.amountPaid }
                val netDue = student.netPayableFee
                val remaining = (netDue - paid).coerceAtLeast(0L)
                val dueDate = CoachingFormatters.buildDueDate(billingMonth, student.dueDay)
                val state = when {
                    netDue == 0L || remaining == 0L -> FeeDueState.PAID
                    paid > 0L -> FeeDueState.PARTIAL
                    today > dueDate -> FeeDueState.OVERDUE
                    else -> FeeDueState.DUE
                }
                val latest = studentPayments.maxByOrNull { it.paidDate }
                StudentFeeSummary(
                    student = student,
                    billingMonth = billingMonth,
                    netDue = netDue,
                    paidThisMonth = paid,
                    remaining = remaining,
                    status = state,
                    dueDate = dueDate,
                    latestPayment = latest
                )
            }
            .sortedWith(
                compareBy<StudentFeeSummary> {
                    when (it.status) {
                        FeeDueState.OVERDUE -> 0
                        FeeDueState.PARTIAL -> 1
                        FeeDueState.DUE -> 2
                        FeeDueState.PAID -> 3
                    }
                }.thenBy { it.student.name.lowercase() }
            )
    }

    val selectedMonthFeeSummaries: StateFlow<List<StudentFeeSummary>> = combine(
        studentsState,
        paymentsState,
        selectedBillingMonth
    ) { sState, pState, month ->
        val students = (sState as? UiState.Success)?.data.orEmpty()
        val payments = (pState as? UiState.Success)?.data.orEmpty()
        computeFeeSummaries(students, payments, month)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val dashboardSummary: StateFlow<DashboardSummary> = combine(
        batchesState,
        studentsState,
        paymentsState,
        attendanceState,
        combine(expensesState, inquiriesState) { e, q -> e to q }
    ) { bState, sState, pState, aState, eqPair ->
        val (eState, qState) = eqPair
        val batches = (bState as? UiState.Success)?.data.orEmpty()
        val students = (sState as? UiState.Success)?.data.orEmpty()
        val payments = (pState as? UiState.Success)?.data.orEmpty()
        val attendance = (aState as? UiState.Success)?.data.orEmpty()
        val expenses = (eState as? UiState.Success)?.data.orEmpty()
        val inquiries = (qState as? UiState.Success)?.data.orEmpty()

        val currentMonth = CoachingFormatters.currentMonthIso()
        val today = CoachingFormatters.todayIso()
        val activeStudents = students.filter { it.status == StudentStatus.ACTIVE.name }
        val feeSummaries = computeFeeSummaries(students, payments, currentMonth)

        val collected = payments.filter { it.billingMonth == currentMonth }.sumOf { it.amountPaid }
        val expected = activeStudents.sumOf { it.netPayableFee }
        val pending = feeSummaries.sumOf { it.remaining }
        val overdueCount = feeSummaries.count { it.status == FeeDueState.OVERDUE }
        val monthExpenses = expenses.filter { it.date.startsWith(currentMonth) }.sumOf { it.amount }

        val todaySheets = attendance.filter { it.date == today }
        val todayPresent = todaySheets.sumOf { it.presentCount + it.lateCount }
        val todayTotal = todaySheets.sumOf { it.totalCount }

        val openInquiries = inquiries.count {
            it.status == InquiryStatus.NEW.name || it.status == InquiryStatus.FOLLOW_UP.name
        }

        val batchMetrics = batches.filter { it.active }.map { batch ->
            val batchStudents = activeStudents.filter { it.batchId == batch.id }
            val bExpected = batchStudents.sumOf { it.netPayableFee }
            val bCollected = payments
                .filter { it.billingMonth == currentMonth && it.batchId == batch.id }
                .sumOf { it.amountPaid }
            BatchMetric(
                batch = batch,
                studentCount = batchStudents.size,
                monthlyExpected = bExpected,
                monthlyCollected = bCollected
            )
        }

        DashboardSummary(
            activeStudents = activeStudents.size,
            totalBatches = batches.count { it.active },
            collectedThisMonth = collected,
            expectedThisMonth = expected,
            pendingThisMonth = pending,
            overdueCount = overdueCount,
            expensesThisMonth = monthExpenses,
            netProfitThisMonth = collected - monthExpenses,
            todayPresent = todayPresent,
            todayTotalMarked = todayTotal,
            openInquiries = openInquiries,
            dueFollowUps = feeSummaries.filter { it.remaining > 0L }.take(6),
            batchMetrics = batchMetrics,
            recentPayments = payments.take(5)
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        DashboardSummary(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, emptyList(), emptyList(), emptyList())
    )

    // --- Actions ---
    private fun runAction(successMessage: String, block: suspend () -> Result<*>, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = block()
                result.onSuccess {
                    _messages.emit(successMessage)
                    onDone()
                }.onFailure { err ->
                    _messages.emit(friendlyFirestoreMessage(err, err.message ?: "Action failed"))
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveSettings(settings: InstituteSettings, onDone: () -> Unit = {}) {
        runAction("Institute settings saved", { repository.saveSettings(settings) }, onDone)
    }

    fun saveBatch(batch: Batch, onDone: () -> Unit = {}) {
        val msg = if (batch.id.isBlank()) "Batch created" else "Batch updated"
        runAction(msg, { repository.saveBatch(batch) }, onDone)
    }

    fun deleteBatch(batchId: String, onDone: () -> Unit = {}) {
        runAction("Batch deleted", { repository.deleteBatch(batchId) }, onDone)
    }

    fun saveStudent(student: Student, onDone: () -> Unit = {}) {
        val msg = if (student.id.isBlank()) "Student admitted" else "Student updated"
        runAction(msg, { repository.saveStudent(student) }, onDone)
    }

    fun toggleStudentStatus(student: Student) {
        val next = if (student.status == StudentStatus.ACTIVE.name) StudentStatus.INACTIVE else StudentStatus.ACTIVE
        runAction(
            if (next == StudentStatus.ACTIVE) "Marked active" else "Marked inactive",
            { repository.toggleStudentStatus(student.id, next) }
        )
    }

    fun deleteStudent(studentId: String, onDone: () -> Unit = {}) {
        runAction("Student deleted", { repository.deleteStudent(studentId) }, onDone)
    }

    fun collectFee(
        student: Student,
        billingMonth: String,
        amountPaid: Long,
        extraDiscount: Long,
        paymentMode: PaymentMode,
        paidDate: String,
        note: String,
        existingPaidForMonth: Long,
        onSaved: (FeePayment) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val paymentsNow = (paymentsState.value as? UiState.Success)?.data.orEmpty()
                val nextSeq = paymentsNow.count { it.billingMonth == billingMonth } + 1
                val prefix = effectiveSettings.value.receiptPrefix
                val receipt = CoachingFormatters.generateReceiptNumber(prefix, billingMonth, nextSeq)
                val totalDiscount = (student.discount + extraDiscount).coerceAtMost(student.monthlyFee)
                val netDue = (student.monthlyFee - totalDiscount).coerceAtLeast(0L)
                val totalPaidAfter = existingPaidForMonth + amountPaid
                val status = when {
                    totalPaidAfter >= netDue -> PaymentStatus.PAID
                    totalPaidAfter > 0L -> PaymentStatus.PARTIAL
                    else -> PaymentStatus.PENDING
                }
                val payment = FeePayment(
                    ownerId = currentUserId,
                    studentId = student.id,
                    studentName = student.name,
                    batchId = student.batchId,
                    batchName = student.batchName,
                    billingMonth = billingMonth,
                    amountDue = student.monthlyFee,
                    discount = totalDiscount,
                    amountPaid = amountPaid,
                    paymentMode = paymentMode.name,
                    status = status.name,
                    receiptNumber = receipt,
                    paidDate = paidDate.ifBlank { CoachingFormatters.todayIso() },
                    dueDate = CoachingFormatters.buildDueDate(billingMonth, student.dueDay),
                    note = note
                )
                val result = repository.recordPayment(payment)
                result.onSuccess { id ->
                    _messages.emit("Payment saved • Receipt $receipt")
                    onSaved(payment.copy(id = id))
                }.onFailure { err ->
                    _messages.emit(friendlyFirestoreMessage(err, err.message ?: "Failed to record payment"))
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deletePayment(paymentId: String, onDone: () -> Unit = {}) {
        runAction("Payment entry deleted", { repository.deletePayment(paymentId) }, onDone)
    }

    fun saveAttendance(
        batch: Batch,
        dateIso: String,
        presentIds: List<String>,
        absentIds: List<String>,
        lateIds: List<String>,
        onDone: () -> Unit = {}
    ) {
        runAction(
            "Attendance saved for ${batch.name}",
            { repository.saveAttendance(batch.id, batch.name, dateIso, presentIds, absentIds, lateIds) },
            onDone
        )
    }

    fun saveExpense(expense: Expense, onDone: () -> Unit = {}) {
        val msg = if (expense.id.isBlank()) "Expense added" else "Expense updated"
        runAction(msg, { repository.saveExpense(expense) }, onDone)
    }

    fun deleteExpense(expenseId: String, onDone: () -> Unit = {}) {
        runAction("Expense deleted", { repository.deleteExpense(expenseId) }, onDone)
    }

    fun saveInquiry(inquiry: Inquiry, onDone: () -> Unit = {}) {
        val msg = if (inquiry.id.isBlank()) "Inquiry added" else "Inquiry updated"
        runAction(msg, { repository.saveInquiry(inquiry) }, onDone)
    }

    fun convertInquiryToStudent(inquiry: Inquiry, batch: Batch, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val student = Student(
                    ownerId = currentUserId,
                    name = inquiry.studentName,
                    phone = inquiry.phone,
                    parentPhone = inquiry.parentPhone,
                    batchId = batch.id,
                    batchName = batch.name,
                    monthlyFee = batch.monthlyFee,
                    discount = 0L,
                    feePlanType = batch.feePlanType,
                    dueDay = effectiveSettings.value.defaultDueDay,
                    admissionDate = CoachingFormatters.todayIso(),
                    status = StudentStatus.ACTIVE.name,
                    notes = inquiry.notes
                )
                val studentResult = repository.saveStudent(student)
                studentResult.onSuccess {
                    repository.saveInquiry(inquiry.copy(status = InquiryStatus.CONVERTED.name))
                    _messages.emit("${inquiry.studentName} admitted to ${batch.name}")
                    onDone()
                }.onFailure { err ->
                    _messages.emit(friendlyFirestoreMessage(err, err.message ?: "Conversion failed"))
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteInquiry(inquiryId: String, onDone: () -> Unit = {}) {
        runAction("Inquiry deleted", { repository.deleteInquiry(inquiryId) }, onDone)
    }
}
