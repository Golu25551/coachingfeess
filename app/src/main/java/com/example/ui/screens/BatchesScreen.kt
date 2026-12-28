package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Class
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Batch
import com.example.data.CoachingFormatters
import com.example.data.FeePlanType
import com.example.data.InstituteSettings
import com.example.data.Student
import com.example.data.StudentStatus
import com.example.ui.components.ClassDeskCard
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorBanner
import com.example.ui.components.StatusBadge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchesScreen(
    settings: InstituteSettings,
    batches: List<Batch>,
    students: List<Student>,
    onSaveBatch: (Batch, () -> Unit) -> Unit,
    onDeleteBatch: (String, () -> Unit) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val sym = settings.currencySymbol.ifBlank { "₹" }
    var showSheet by remember { mutableStateOf(false) }
    var editingBatch by remember { mutableStateOf<Batch?>(null) }
    var deleteTarget by remember { mutableStateOf<Batch?>(null) }

    val activeCounts = remember(students) {
        students.filter { it.status == StudentStatus.ACTIVE.name }.groupingBy { it.batchId }.eachCount()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Batches & Schedules") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingBatch = null
                    showSheet = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_batch_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add batch")
            }
        }
    ) { innerPadding ->
        if (batches.isEmpty()) {
            EmptyStateView(
                title = "No batches created yet",
                subtitle = "Create batches like Class 10 Maths or NEET Morning with timings and default fee plans.",
                icon = Icons.Rounded.Class,
                actionLabel = "Create First Batch",
                onAction = {
                    editingBatch = null
                    showSheet = true
                },
                modifier = Modifier.padding(innerPadding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(batches, key = { it.id }) { batch ->
                    val count = activeCounts[batch.id] ?: 0
                    ClassDeskCard(contentPadding = PaddingValues(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(batch.name, style = MaterialTheme.typography.titleMedium)
                                if (batch.subject.isNotBlank()) {
                                    Text(
                                        batch.subject,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            StatusBadge(
                                text = if (batch.active) "Active" else "Paused",
                                containerColor = if (batch.active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (batch.active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = listOfNotNull(
                                    batch.scheduleDays.takeIf { it.isNotBlank() },
                                    batch.timing.takeIf { it.isNotBlank() }
                                ).joinToString(" • ").ifBlank { "Schedule not set" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${CoachingFormatters.formatMoney(batch.monthlyFee, sym)} / ${FeePlanType.fromRaw(batch.feePlanType).label}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "$count active students",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        editingBatch = batch
                                        showSheet = true
                                    }
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit batch")
                                }
                                IconButton(onClick = { deleteTarget = batch }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete batch", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSheet) {
        AddEditBatchSheet(
            initial = editingBatch,
            ownerId = settings.ownerId,
            sym = sym,
            onDismiss = {
                showSheet = false
                editingBatch = null
            },
            onSave = { batch ->
                onSaveBatch(batch) {
                    showSheet = false
                    editingBatch = null
                }
            }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Batch?",
            message = "Delete ${target.name}? Students previously assigned to this batch will remain saved.",
            onConfirm = {
                onDeleteBatch(target.id) { deleteTarget = null }
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddEditBatchSheet(
    initial: Batch?,
    ownerId: String,
    sym: String,
    onDismiss: () -> Unit,
    onSave: (Batch) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var subject by remember { mutableStateOf(initial?.subject ?: "") }
    var scheduleDays by remember { mutableStateOf(initial?.scheduleDays ?: "Mon–Sat") }
    var timing by remember { mutableStateOf(initial?.timing ?: "7:00 AM – 8:30 AM") }
    var feeStr by remember { mutableStateOf(initial?.monthlyFee?.toString() ?: "") }
    var planType by remember { mutableStateOf(FeePlanType.fromRaw(initial?.feePlanType ?: FeePlanType.MONTHLY.name)) }
    var active by remember { mutableStateOf(initial?.active ?: true) }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(if (initial == null) "Create Batch" else "Edit Batch", style = MaterialTheme.typography.headlineSmall)
            if (error != null) ErrorBanner(error ?: "")

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Batch Name * (e.g. Class 12 Physics)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = subject,
                onValueChange = { subject = it },
                label = { Text("Subject / Course") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = scheduleDays,
                    onValueChange = { scheduleDays = it },
                    label = { Text("Days") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = timing,
                    onValueChange = { timing = it },
                    label = { Text("Timing") },
                    singleLine = true,
                    modifier = Modifier.weight(1.2f)
                )
            }
            OutlinedTextField(
                value = feeStr,
                onValueChange = { feeStr = it.filter { c -> c.isDigit() } },
                label = { Text("Default Fee ($sym) *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FeePlanType.entries.forEach { plan ->
                    FilterChip(
                        selected = planType == plan,
                        onClick = { planType = plan },
                        label = { Text(plan.label) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Batch Active", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = active, onCheckedChange = { active = it })
            }
            Button(
                onClick = {
                    val trimmed = name.trim()
                    val fee = feeStr.toLongOrNull() ?: 0L
                    if (trimmed.isEmpty()) {
                        error = "Batch name is required."
                    } else {
                        error = null
                        onSave(
                            Batch(
                                id = initial?.id ?: "",
                                ownerId = ownerId,
                                name = trimmed,
                                subject = subject.trim(),
                                scheduleDays = scheduleDays.trim(),
                                timing = timing.trim(),
                                monthlyFee = fee,
                                feePlanType = planType.name,
                                active = active
                            )
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_batch_button")
            ) {
                Text(if (initial == null) "Create Batch" else "Save Changes")
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
