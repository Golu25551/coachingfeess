package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.CoachingFormatters
import com.example.data.FeeDueState
import com.example.data.FeePayment
import com.example.data.InstituteSettings
import com.example.data.PaymentMode
import com.example.data.Student
import com.example.data.StudentFeeSummary
import com.example.data.UiState
import com.example.ui.components.AvatarInitials
import com.example.ui.components.ClassDeskCard
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FeeStateBadge
import com.example.ui.components.MonthSwitcherBar
import com.example.ui.components.StatusBadge
import com.example.util.CommunicationUtils
import com.example.util.ReceiptPdfGenerator

@Composable
fun FeesScreen(
    settings: InstituteSettings,
    billingMonth: String,
    feeSummaries: List<StudentFeeSummary>,
    paymentsState: UiState<List<FeePayment>>,
    students: List<Student>,
    onShiftMonth: (Int) -> Unit,
    onCollectFeeClick: (StudentFeeSummary) -> Unit,
    onDeletePayment: (String, () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sym = settings.currencySymbol.ifBlank { "₹" }
    var activeTab by remember { mutableIntStateOf(0) } // 0=Dues, 1=Paid, 2=Receipts
    var deletePaymentTarget by remember { mutableStateOf<FeePayment?>(null) }

    val studentMap = remember(students) { students.associateBy { it.id } }
    val totalCollected = feeSummaries.sumOf { it.paidThisMonth }
    val totalPending = feeSummaries.sumOf { it.remaining }
    val overdueCount = feeSummaries.count { it.status == FeeDueState.OVERDUE }
    val dueList = feeSummaries.filter { it.remaining > 0L }
    val paidList = feeSummaries.filter { it.status == FeeDueState.PAID }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Smart Fees",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Track monthly dues, partial payments & PDF receipts",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            MonthSwitcherBar(
                billingMonth = billingMonth,
                onPrevious = { onShiftMonth(-1) },
                onNext = { onShiftMonth(1) }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // KPI Summary Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FeeMiniStat(
                    label = "Collected",
                    value = CoachingFormatters.formatMoney(totalCollected, sym),
                    bg = MaterialTheme.colorScheme.primaryContainer,
                    fg = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
                FeeMiniStat(
                    label = "Pending",
                    value = CoachingFormatters.formatMoney(totalPending, sym),
                    bg = MaterialTheme.colorScheme.secondaryContainer,
                    fg = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f)
                )
                FeeMiniStat(
                    label = "Overdue",
                    value = overdueCount.toString(),
                    bg = MaterialTheme.colorScheme.errorContainer,
                    fg = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(0.75f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            PrimaryTabRow(
                selectedTabIndex = activeTab,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Dues (${dueList.size})") }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Paid (${paidList.size})") }
                )
                Tab(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    text = { Text("Receipts") }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (activeTab) {
                0 -> {
                    if (dueList.isEmpty()) {
                        EmptyStateView(
                            title = "All dues cleared!",
                            subtitle = "No pending fees for ${CoachingFormatters.formatMonthDisplay(billingMonth)}.",
                            drawableRes = R.drawable.img_empty_fees_1798470989004
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(dueList, key = { it.student.id }) { summary ->
                                val phone = summary.student.parentPhone.ifBlank { summary.student.phone }
                                FeeSummaryCard(
                                    summary = summary,
                                    sym = sym,
                                    onCall = { CommunicationUtils.dialPhone(context, phone) },
                                    onWhatsApp = {
                                        val msg = "Dear Parent, fee reminder from ${settings.instituteName}: ${CoachingFormatters.formatMoney(summary.remaining, sym)} is pending for ${summary.student.name} (${summary.student.batchName}) for ${CoachingFormatters.formatMonthDisplay(billingMonth)}. Due date: ${CoachingFormatters.formatDateDisplay(summary.dueDate)}. Kindly pay at the earliest."
                                        CommunicationUtils.sendWhatsApp(context, phone, msg)
                                    },
                                    onCollect = { onCollectFeeClick(summary) }
                                )
                            }
                        }
                    }
                }
                1 -> {
                    if (paidList.isEmpty()) {
                        EmptyStateView(
                            title = "No completed payments yet",
                            subtitle = "Students who clear ${CoachingFormatters.formatMonthDisplay(billingMonth)} fees will appear here.",
                            drawableRes = R.drawable.img_empty_fees_1798470989004
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(paidList, key = { it.student.id }) { summary ->
                                ClassDeskCard(contentPadding = PaddingValues(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AvatarInitials(name = summary.student.name, size = 40.dp)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(summary.student.name, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                text = "${summary.student.batchName} • Paid ${CoachingFormatters.formatMoney(summary.paidThisMonth, sym)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        FeeStateBadge(state = FeeDueState.PAID)
                                        if (summary.latestPayment != null) {
                                            IconButton(
                                                onClick = {
                                                    val phone = summary.student.parentPhone.ifBlank { summary.student.phone }
                                                    ReceiptPdfGenerator.generateAndShareReceipt(context, settings, summary.latestPayment, phone)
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
                            }
                        }
                    }
                }
                else -> {
                    when (paymentsState) {
                        is UiState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                        is UiState.Error -> ErrorBanner(paymentsState.message)
                        is UiState.Success -> {
                            val monthReceipts = paymentsState.data.filter { it.billingMonth == billingMonth }
                            val listToShow = monthReceipts.ifEmpty { paymentsState.data }
                            if (listToShow.isEmpty()) {
                                EmptyStateView(
                                    title = "No payment receipts yet",
                                    subtitle = "Collect your first fee to automatically generate shareable PDF receipts.",
                                    drawableRes = R.drawable.img_empty_fees_1798470989004
                                )
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(bottom = 28.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(listToShow, key = { it.id }) { payment ->
                                        val parentPhone = studentMap[payment.studentId]?.let { it.parentPhone.ifBlank { it.phone } }.orEmpty()
                                        ClassDeskCard(contentPadding = PaddingValues(14.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                    modifier = Modifier.size(40.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.ReceiptLong,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(payment.studentName, style = MaterialTheme.typography.titleSmall)
                                                    Text(
                                                        text = "${payment.receiptNumber} • ${CoachingFormatters.formatDateDisplay(payment.paidDate)}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    StatusBadge(
                                                        text = "${PaymentMode.fromRaw(payment.paymentMode).label} • ${CoachingFormatters.formatMonthDisplay(payment.billingMonth)}",
                                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(
                                                        text = CoachingFormatters.formatMoney(payment.amountPaid, sym),
                                                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Row {
                                                        IconButton(
                                                            onClick = {
                                                                ReceiptPdfGenerator.generateAndShareReceipt(context, settings, payment, parentPhone)
                                                            }
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.PictureAsPdf,
                                                                contentDescription = "Share PDF receipt",
                                                                tint = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                        IconButton(
                                                            onClick = { deletePaymentTarget = payment }
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Delete,
                                                                contentDescription = "Delete receipt",
                                                                tint = MaterialTheme.colorScheme.error
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deletePaymentTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Receipt?",
            message = "Delete payment receipt ${target.receiptNumber} (${CoachingFormatters.formatMoney(target.amountPaid, sym)}) for ${target.studentName}?",
            onConfirm = {
                onDeletePayment(target.id) { deletePaymentTarget = null }
            },
            onDismiss = { deletePaymentTarget = null }
        )
    }
}

@Composable
private fun FeeMiniStat(
    label: String,
    value: String,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.85f))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FeeSummaryCard(
    summary: StudentFeeSummary,
    sym: String,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit,
    onCollect: () -> Unit
) {
    ClassDeskCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarInitials(name = summary.student.name, size = 40.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(summary.student.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = "${summary.student.batchName} • Due ${CoachingFormatters.formatShortDate(summary.dueDate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (summary.paidThisMonth > 0L) {
                    Text(
                        text = "Paid ${CoachingFormatters.formatMoney(summary.paidThisMonth, sym)} of ${CoachingFormatters.formatMoney(summary.netDue, sym)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = CoachingFormatters.formatMoney(summary.remaining, sym),
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.height(2.dp))
                FeeStateBadge(state = summary.status)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row {
                IconButton(onClick = onCall) {
                    Icon(Icons.Rounded.Call, contentDescription = "Call", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onWhatsApp) {
                    Icon(Icons.Rounded.Chat, contentDescription = "WhatsApp reminder", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
            }
            FilledTonalButton(
                onClick = onCollect,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                modifier = Modifier.testTag("collect_fee_button")
            ) {
                Text("Collect Fee")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectFeeSheet(
    summary: StudentFeeSummary,
    settings: InstituteSettings,
    onDismiss: () -> Unit,
    onSubmit: (amountPaid: Long, extraDiscount: Long, mode: PaymentMode, paidDate: String, note: String, sharePdfAfter: Boolean) -> Unit
) {
    val sym = settings.currencySymbol.ifBlank { "₹" }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amountStr by remember {
        mutableStateOf(if (summary.remaining > 0L) summary.remaining.toString() else summary.netDue.toString())
    }
    var discountStr by remember { mutableStateOf("") }
    var selectedMode by remember { mutableStateOf(PaymentMode.UPI) }
    var paidDate by remember { mutableStateOf(CoachingFormatters.todayIso()) }
    var note by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Collect Fee", style = MaterialTheme.typography.headlineSmall)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(summary.student.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${summary.student.batchName} • ${CoachingFormatters.formatMonthDisplay(summary.billingMonth)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Balance Due: ${CoachingFormatters.formatMoney(summary.remaining, sym)}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (formError != null) {
                ErrorBanner(message = formError ?: "")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it.filter { c -> c.isDigit() } },
                    label = { Text("Amount Paid ($sym) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1.2f)
                )
                OutlinedTextField(
                    value = discountStr,
                    onValueChange = { discountStr = it.filter { c -> c.isDigit() } },
                    label = { Text("Extra Discount") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Column {
                Text("Payment Mode", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaymentMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = paidDate,
                onValueChange = { paidDate = it },
                label = { Text("Payment Date (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Transaction Ref / Note") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val amt = amountStr.toLongOrNull() ?: 0L
                    val disc = discountStr.toLongOrNull() ?: 0L
                    if (amt <= 0L) {
                        formError = "Enter an amount greater than 0."
                    } else {
                        formError = null
                        onSubmit(amt, disc, selectedMode, paidDate.trim(), note.trim(), false)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("confirm_collect_fee_button")
            ) {
                Text("Save Payment")
            }

            FilledTonalButton(
                onClick = {
                    val amt = amountStr.toLongOrNull() ?: 0L
                    val disc = discountStr.toLongOrNull() ?: 0L
                    if (amt <= 0L) {
                        formError = "Enter an amount greater than 0."
                    } else {
                        formError = null
                        onSubmit(amt, disc, selectedMode, paidDate.trim(), note.trim(), true)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save & Share PDF Receipt")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
