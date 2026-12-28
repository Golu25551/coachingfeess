package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CoachingFormatters
import com.example.data.Expense
import com.example.data.FeePayment
import com.example.data.InstituteSettings
import com.example.data.PaymentMode
import com.example.data.StudentFeeSummary
import com.example.ui.components.ClassDeskCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.MonthSwitcherBar
import com.example.ui.components.StatusBadge
import com.example.viewmodel.BatchMetric

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    settings: InstituteSettings,
    billingMonth: String,
    payments: List<FeePayment>,
    expenses: List<Expense>,
    feeSummaries: List<StudentFeeSummary>,
    batchMetrics: List<BatchMetric>,
    onShiftMonth: (Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val sym = settings.currencySymbol.ifBlank { "₹" }
    val monthPayments = payments.filter { it.billingMonth == billingMonth }
    val monthExpenses = expenses.filter { it.date.startsWith(billingMonth) }
    val totalIncome = monthPayments.sumOf { it.amountPaid }
    val totalExpense = monthExpenses.sumOf { it.amount }
    val netProfit = totalIncome - totalExpense
    val totalPending = feeSummaries.sumOf { it.remaining }

    val modeTotals = remember(monthPayments) {
        PaymentMode.entries.map { mode ->
            mode to monthPayments.filter { it.paymentMode == mode.name }.sumOf { it.amountPaid }
        }
    }

    val incomeColor = MaterialTheme.colorScheme.primary
    val expenseColor = MaterialTheme.colorScheme.error
    val pendingColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Financial Reports") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                MonthSwitcherBar(
                    billingMonth = billingMonth,
                    onPrevious = { onShiftMonth(-1) },
                    onNext = { onShiftMonth(1) }
                )
            }

            item {
                ClassDeskCard {
                    Text("Monthly Summary", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Fee Income", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                CoachingFormatters.formatMoney(totalIncome, sym),
                                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                color = incomeColor
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Expenses", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                CoachingFormatters.formatMoney(totalExpense, sym),
                                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                color = expenseColor
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Net Profit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                CoachingFormatters.formatMoney(netProfit, sym),
                                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                color = if (netProfit >= 0L) incomeColor else expenseColor
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    val maxVal = maxOf(totalIncome, totalExpense, totalPending, 1L).toFloat()
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                    ) {
                        val barWidth = size.width / 5f
                        val gap = (size.width - barWidth * 3f) / 4f
                        val h = size.height
                        val bars = listOf(
                            totalIncome.toFloat() / maxVal to incomeColor,
                            totalExpense.toFloat() / maxVal to expenseColor,
                            totalPending.toFloat() / maxVal to pendingColor
                        )
                        bars.forEachIndexed { idx, (ratio, color) ->
                            val x = gap + idx * (barWidth + gap)
                            drawRoundRect(
                                color = trackColor,
                                topLeft = Offset(x, 0f),
                                size = Size(barWidth, h),
                                cornerRadius = CornerRadius(12f, 12f)
                            )
                            val bh = (h * ratio).coerceAtLeast(if (ratio > 0f) 10f else 0f)
                            if (bh > 0f) {
                                drawRoundRect(
                                    color = color,
                                    topLeft = Offset(x, h - bh),
                                    size = Size(barWidth, bh),
                                    cornerRadius = CornerRadius(12f, 12f)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        Text("Income", style = MaterialTheme.typography.labelSmall, color = incomeColor)
                        Text("Expense", style = MaterialTheme.typography.labelSmall, color = expenseColor)
                        Text("Pending", style = MaterialTheme.typography.labelSmall, color = pendingColor)
                    }
                }
            }

            item {
                ClassDeskCard {
                    Text("Collection by Payment Mode", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(10.dp))
                    modeTotals.forEach { (mode, amt) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(mode.label, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                CoachingFormatters.formatMoney(amt, sym),
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (batchMetrics.isNotEmpty()) {
                item {
                    ClassDeskCard {
                        Text("Batch-wise Summary", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(10.dp))
                        batchMetrics.forEach { bm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bm.batch.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${bm.studentCount} active students",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    "${CoachingFormatters.formatMoney(bm.monthlyCollected, sym)} / ${CoachingFormatters.formatMoney(bm.monthlyExpected, sym)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            val defaulters = feeSummaries.filter { it.remaining > 0L }.sortedByDescending { it.remaining }.take(5)
            if (defaulters.isNotEmpty()) {
                item {
                    ClassDeskCard {
                        Text("Top Pending Dues", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(10.dp))
                        defaulters.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.student.name, style = MaterialTheme.typography.titleSmall)
                                    Text(item.student.batchName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    CoachingFormatters.formatMoney(item.remaining, sym),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: InstituteSettings,
    userEmail: String,
    onSaveSettings: (InstituteSettings) -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    var instituteName by remember(settings) { mutableStateOf(settings.instituteName) }
    var ownerName by remember(settings) { mutableStateOf(settings.ownerName) }
    var phone by remember(settings) { mutableStateOf(settings.phone) }
    var address by remember(settings) { mutableStateOf(settings.address) }
    var receiptPrefix by remember(settings) { mutableStateOf(settings.receiptPrefix) }
    var dueDayStr by remember(settings) { mutableStateOf(settings.defaultDueDay.toString()) }
    var error by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Institute Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ClassDeskCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("ClassDesk Lifetime Free", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Signed in as $userEmail • Auto cloud backup enabled",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            if (error != null) ErrorBanner(error ?: "")

            OutlinedTextField(
                value = instituteName,
                onValueChange = { instituteName = it },
                label = { Text("Institute / Coaching Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = ownerName,
                onValueChange = { ownerName = it },
                label = { Text("Owner / Director Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it.filter { c -> c.isDigit() || c == '+' } },
                label = { Text("Institute Phone (for PDF receipts)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Institute Address (for PDF receipts)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = receiptPrefix,
                    onValueChange = { receiptPrefix = it.take(8) },
                    label = { Text("Receipt Prefix") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = dueDayStr,
                    onValueChange = { dueDayStr = it.filter { c -> c.isDigit() } },
                    label = { Text("Default Due Day (1–28)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Button(
                onClick = {
                    if (instituteName.trim().isEmpty()) {
                        error = "Institute name cannot be empty."
                    } else {
                        error = null
                        onSaveSettings(
                            settings.copy(
                                instituteName = instituteName.trim(),
                                ownerName = ownerName.trim(),
                                phone = phone.trim(),
                                address = address.trim(),
                                receiptPrefix = receiptPrefix.trim().ifBlank { "CD" },
                                defaultDueDay = (dueDayStr.toLongOrNull() ?: 10L).coerceIn(1L, 28L)
                            )
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_settings_button")
            ) {
                Text("Save Institute Details")
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out")
            }

            StatusBadge(
                text = "Your PDF receipts update immediately with these details",
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
