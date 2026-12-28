package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Message
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Batch
import com.example.data.CoachingFormatters
import com.example.data.FeePayment
import com.example.data.FeePlanType
import com.example.data.InstituteSettings
import com.example.data.PaymentMode
import com.example.data.Student
import com.example.data.StudentFeeSummary
import com.example.data.StudentStatus
import com.example.data.UiState
import com.example.ui.components.AvatarInitials
import com.example.ui.components.ClassDeskCard
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FeeStateBadge
import com.example.ui.components.StatusBadge
import com.example.util.CommunicationUtils
import com.example.util.ReceiptPdfGenerator

@Composable
fun StudentsScreen(
    settings: InstituteSettings,
    batches: List<Batch>,
    studentsState: UiState<List<Student>>,
    feeSummaries: List<StudentFeeSummary>,
    payments: List<FeePayment>,
    onSaveStudent: (Student, () -> Unit) -> Unit,
    onToggleStatus: (Student) -> Unit,
    onDeleteStudent: (String, () -> Unit) -> Unit,
    onQuickCollectFee: (StudentFeeSummary) -> Unit,
    onNavigateToBatches: () -> Unit,
    openAddSheetInitially: Boolean = false,
    onAddSheetConsumed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val sym = settings.currencySymbol.ifBlank { "₹" }
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") } // ALL, ACTIVE, INACTIVE, DUES
    var selectedBatchFilter by remember { mutableStateOf<String?>(null) }

    var editingStudent by remember { mutableStateOf<Student?>(null) }
    var showAddSheet by remember { mutableStateOf(openAddSheetInitially) }
    var detailStudent by remember { mutableStateOf<Student?>(null) }
    var confirmDelete by remember { mutableStateOf<Student?>(null) }

    if (openAddSheetInitially && !showAddSheet) {
        showAddSheet = true
        onAddSheetConsumed()
    } else if (openAddSheetInitially) {
        onAddSheetConsumed()
    }

    val summaryMap = remember(feeSummaries) { feeSummaries.associateBy { it.student.id } }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingStudent = null
                    showAddSheet = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_student_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Admit student")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Students",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    val total = (studentsState as? UiState.Success)?.data?.size ?: 0
                    Text(
                        text = "$total total admissions",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onNavigateToBatches,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Batches (${batches.size})")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search name, roll no., or phone") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("students_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("ALL" to "All", "ACTIVE" to "Active", "DUES" to "Pending Dues", "INACTIVE" to "Inactive").forEach { (key, label) ->
                    FilterChip(
                        selected = statusFilter == key,
                        onClick = { statusFilter = key },
                        label = { Text(label) }
                    )
                }
                batches.forEach { batch ->
                    FilterChip(
                        selected = selectedBatchFilter == batch.id,
                        onClick = {
                            selectedBatchFilter = if (selectedBatchFilter == batch.id) null else batch.id
                        },
                        label = { Text(batch.name) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when (studentsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    ErrorBanner(message = studentsState.message)
                }
                is UiState.Success -> {
                    val filtered = studentsState.data.filter { student ->
                        val matchesQuery = searchQuery.isBlank() ||
                            student.name.contains(searchQuery, true) ||
                            student.rollNumber.contains(searchQuery, true) ||
                            student.phone.contains(searchQuery, true) ||
                            student.parentPhone.contains(searchQuery, true)
                        val matchesBatch = selectedBatchFilter == null || student.batchId == selectedBatchFilter
                        val matchesStatus = when (statusFilter) {
                            "ACTIVE" -> student.status == StudentStatus.ACTIVE.name
                            "INACTIVE" -> student.status == StudentStatus.INACTIVE.name
                            "DUES" -> (summaryMap[student.id]?.remaining ?: 0L) > 0L
                            else -> true
                        }
                        matchesQuery && matchesBatch && matchesStatus
                    }

                    if (filtered.isEmpty()) {
                        EmptyStateView(
                            title = if (studentsState.data.isEmpty()) "No students admitted yet" else "No matching students",
                            subtitle = if (studentsState.data.isEmpty()) {
                                "Tap the + button to admit a student, assign a batch, and set monthly fees."
                            } else {
                                "Try clearing your search or batch filter."
                            },
                            drawableRes = R.drawable.img_empty_students_1798470986917,
                            actionLabel = if (studentsState.data.isEmpty()) "Admit Student" else null,
                            onAction = if (studentsState.data.isEmpty()) {
                                {
                                    editingStudent = null
                                    showAddSheet = true
                                }
                            } else null
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(top = 6.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { student ->
                                val feeInfo = summaryMap[student.id]
                                StudentListCard(
                                    student = student,
                                    feeInfo = feeInfo,
                                    sym = sym,
                                    onClick = { detailStudent = student }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        AddEditStudentSheet(
            initial = editingStudent,
            batches = batches,
            defaultDueDay = settings.defaultDueDay,
            ownerId = settings.ownerId,
            onDismiss = {
                showAddSheet = false
                editingStudent = null
            },
            onSave = { student ->
                onSaveStudent(student) {
                    showAddSheet = false
                    editingStudent = null
                }
            },
            onGoToBatches = {
                showAddSheet = false
                onNavigateToBatches()
            }
        )
    }

    detailStudent?.let { current ->
        val freshStudent = (studentsState as? UiState.Success)?.data?.firstOrNull { it.id == current.id } ?: current
        val studentPayments = payments.filter { it.studentId == freshStudent.id }
        val feeInfo = summaryMap[freshStudent.id]
        StudentDetailSheet(
            student = freshStudent,
            settings = settings,
            feeInfo = feeInfo,
            payments = studentPayments,
            onDismiss = { detailStudent = null },
            onEdit = {
                detailStudent = null
                editingStudent = freshStudent
                showAddSheet = true
            },
            onToggleStatus = {
                onToggleStatus(freshStudent)
            },
            onDelete = {
                detailStudent = null
                confirmDelete = freshStudent
            },
            onCollectFee = {
                detailStudent = null
                if (feeInfo != null) {
                    onQuickCollectFee(feeInfo)
                }
            }
        )
    }

    confirmDelete?.let { student ->
        ConfirmDeleteDialog(
            title = "Delete Student?",
            message = "Remove ${student.name}'s admission record? Existing payment receipts will remain safely logged.",
            onConfirm = {
                onDeleteStudent(student.id) { confirmDelete = null }
            },
            onDismiss = { confirmDelete = null }
        )
    }
}

@Composable
private fun StudentListCard(
    student: Student,
    feeInfo: StudentFeeSummary?,
    sym: String,
    onClick: () -> Unit
) {
    val isInactive = student.status == StudentStatus.INACTIVE.name
    ClassDeskCard(
        onClick = onClick,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarInitials(
                name = student.name,
                containerColor = if (isInactive) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primaryContainer,
                contentColor = if (isInactive) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = student.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (student.rollNumber.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "#${student.rollNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = "${student.batchName} • ${CoachingFormatters.formatMoney(student.netPayableFee, sym)}/${FeePlanType.fromRaw(student.feePlanType).label.lowercase()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                if (isInactive) {
                    StatusBadge(
                        text = "Inactive",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (feeInfo != null) {
                    FeeStateBadge(state = feeInfo.status)
                    if (feeInfo.remaining > 0L) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Due ${CoachingFormatters.formatMoney(feeInfo.remaining, sym)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudentDetailSheet(
    student: Student,
    settings: InstituteSettings,
    feeInfo: StudentFeeSummary?,
    payments: List<FeePayment>,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onToggleStatus: () -> Unit,
    onDelete: () -> Unit,
    onCollectFee: () -> Unit
) {
    val context = LocalContext.current
    val sym = settings.currencySymbol.ifBlank { "₹" }
    val primaryPhone = student.parentPhone.ifBlank { student.phone }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarInitials(name = student.name, size = 54.dp)
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(student.name, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = listOfNotNull(
                            student.batchName,
                            student.rollNumber.takeIf { it.isNotBlank() }?.let { "Roll #$it" }
                        ).joinToString(" • "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit student")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete student", tint = MaterialTheme.colorScheme.error)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick Contact Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { CommunicationUtils.dialPhone(context, primaryPhone) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Call")
                }
                OutlinedButton(
                    onClick = {
                        val msg = "Hello from ${settings.instituteName}. Regarding ${student.name} (${student.batchName})."
                        CommunicationUtils.sendSms(context, primaryPhone, msg)
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Message, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("SMS")
                }
                OutlinedButton(
                    onClick = {
                        val dueTxt = if ((feeInfo?.remaining ?: 0L) > 0L) {
                            " Pending fee: ${CoachingFormatters.formatMoney(feeInfo!!.remaining, sym)}."
                        } else ""
                        CommunicationUtils.sendWhatsApp(
                            context,
                            primaryPhone,
                            "Hello from ${settings.instituteName}. Update for ${student.name} (${student.batchName}).$dueTxt"
                        )
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Chat")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Fee Snapshot Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Monthly Fee Plan", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(
                                text = CoachingFormatters.formatMoney(student.netPayableFee, sym),
                                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            if (student.discount > 0L) {
                                Text(
                                    text = "Base ${CoachingFormatters.formatMoney(student.monthlyFee, sym)} − Discount ${CoachingFormatters.formatMoney(student.discount, sym)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        if (feeInfo != null) {
                            FeeStateBadge(state = feeInfo.status)
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onCollectFee,
                            enabled = feeInfo != null,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Collect Fee")
                        }
                        OutlinedButton(
                            onClick = onToggleStatus,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = if (student.status == StudentStatus.ACTIVE.name) Icons.Rounded.PersonOff else Icons.Rounded.ToggleOn,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (student.status == StudentStatus.ACTIVE.name) "Deactivate" else "Activate")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Details
            DetailInfoRow("Parent / Guardian", student.parentName.ifBlank { "—" })
            DetailInfoRow("Parent Phone", student.parentPhone.ifBlank { "—" })
            DetailInfoRow("Student Phone", student.phone.ifBlank { "—" })
            DetailInfoRow("Admission Date", CoachingFormatters.formatDateDisplay(student.admissionDate))
            DetailInfoRow("Due Day", "Every month on day ${student.dueDay}")
            if (student.notes.isNotBlank()) {
                DetailInfoRow("Notes", student.notes)
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(14.dp))

            Text("Payment History (${payments.size})", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))

            if (payments.isEmpty()) {
                Text(
                    text = "No payments logged for this student yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                payments.forEach { p ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${CoachingFormatters.formatMonthDisplay(p.billingMonth)} • ${PaymentMode.fromRaw(p.paymentMode).label}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${p.receiptNumber} • ${CoachingFormatters.formatDateDisplay(p.paidDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = CoachingFormatters.formatMoney(p.amountPaid, sym),
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(
                            onClick = {
                                ReceiptPdfGenerator.generateAndShareReceipt(context, settings, p, primaryPhone)
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = "Share PDF receipt",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun DetailInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddEditStudentSheet(
    initial: Student?,
    batches: List<Batch>,
    defaultDueDay: Long,
    ownerId: String,
    onDismiss: () -> Unit,
    onSave: (Student) -> Unit,
    onGoToBatches: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var rollNo by remember { mutableStateOf(initial?.rollNumber ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var parentName by remember { mutableStateOf(initial?.parentName ?: "") }
    var parentPhone by remember { mutableStateOf(initial?.parentPhone ?: "") }
    var selectedBatch by remember {
        mutableStateOf(
            batches.firstOrNull { it.id == initial?.batchId } ?: batches.firstOrNull()
        )
    }
    var monthlyFeeStr by remember {
        mutableStateOf((initial?.monthlyFee ?: selectedBatch?.monthlyFee ?: 0L).let { if (it == 0L) "" else it.toString() })
    }
    var discountStr by remember {
        mutableStateOf((initial?.discount ?: 0L).let { if (it == 0L) "" else it.toString() })
    }
    var dueDayStr by remember { mutableStateOf((initial?.dueDay ?: defaultDueDay).toString()) }
    var feePlan by remember {
        mutableStateOf(FeePlanType.fromRaw(initial?.feePlanType ?: selectedBatch?.feePlanType ?: FeePlanType.MONTHLY.name))
    }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var formError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial == null) "New Student Admission" else "Edit Student",
                style = MaterialTheme.typography.headlineSmall
            )

            if (batches.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Create a batch first",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Every student needs to be assigned to a coaching batch with fee structure.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        TextButton(onClick = onGoToBatches) {
                            Text("Go to Batches →")
                        }
                    }
                }
            }

            if (formError != null) {
                ErrorBanner(message = formError ?: "")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Student Name *") },
                    singleLine = true,
                    modifier = Modifier.weight(2f)
                )
                OutlinedTextField(
                    value = rollNo,
                    onValueChange = { rollNo = it },
                    label = { Text("Roll No.") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            if (batches.isNotEmpty()) {
                Column {
                    Text("Select Batch *", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        batches.forEach { batch ->
                            FilterChip(
                                selected = selectedBatch?.id == batch.id,
                                onClick = {
                                    selectedBatch = batch
                                    if (initial == null || monthlyFeeStr.isBlank()) {
                                        monthlyFeeStr = batch.monthlyFee.toString()
                                    }
                                    feePlan = FeePlanType.fromRaw(batch.feePlanType)
                                },
                                label = { Text(batch.name) }
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter { c -> c.isDigit() || c == '+' } },
                    label = { Text("Student Phone") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = parentPhone,
                    onValueChange = { parentPhone = it.filter { c -> c.isDigit() || c == '+' } },
                    label = { Text("Parent Phone") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = parentName,
                onValueChange = { parentName = it },
                label = { Text("Parent / Guardian Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FeePlanType.entries.forEach { plan ->
                    FilterChip(
                        selected = feePlan == plan,
                        onClick = { feePlan = plan },
                        label = { Text(plan.label) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = monthlyFeeStr,
                    onValueChange = { monthlyFeeStr = it.filter { c -> c.isDigit() } },
                    label = { Text("Fee Amount *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = discountStr,
                    onValueChange = { discountStr = it.filter { c -> c.isDigit() } },
                    label = { Text("Discount") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = dueDayStr,
                    onValueChange = { dueDayStr = it.filter { c -> c.isDigit() } },
                    label = { Text("Due Day") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
            }

            val feeVal = monthlyFeeStr.toLongOrNull() ?: 0L
            val discVal = (discountStr.toLongOrNull() ?: 0L).coerceAtMost(feeVal)
            Text(
                text = "Net Payable Fee: ${CoachingFormatters.formatMoney((feeVal - discVal).coerceAtLeast(0L))}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes / Address") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    val trimmedName = name.trim()
                    val batch = selectedBatch
                    val parsedFee = monthlyFeeStr.toLongOrNull() ?: 0L
                    val parsedDisc = discountStr.toLongOrNull() ?: 0L
                    val parsedDue = (dueDayStr.toLongOrNull() ?: defaultDueDay).coerceIn(1L, 28L)
                    when {
                        trimmedName.isEmpty() -> formError = "Please enter the student's name."
                        batch == null -> formError = "Please create and select a batch first."
                        parsedDisc > parsedFee -> formError = "Discount cannot exceed the fee amount."
                        else -> {
                            formError = null
                            onSave(
                                Student(
                                    id = initial?.id ?: "",
                                    ownerId = ownerId,
                                    rollNumber = rollNo.trim(),
                                    name = trimmedName,
                                    phone = phone.trim(),
                                    parentName = parentName.trim(),
                                    parentPhone = parentPhone.trim(),
                                    batchId = batch.id,
                                    batchName = batch.name,
                                    monthlyFee = parsedFee,
                                    discount = parsedDisc,
                                    feePlanType = feePlan.name,
                                    dueDay = parsedDue,
                                    admissionDate = initial?.admissionDate ?: CoachingFormatters.todayIso(),
                                    status = initial?.status ?: StudentStatus.ACTIVE.name,
                                    notes = notes.trim()
                                )
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_student_button")
            ) {
                Text(if (initial == null) "Admit Student" else "Save Changes")
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
