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
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Batch
import com.example.data.CoachingFormatters
import com.example.data.Inquiry
import com.example.data.InquirySource
import com.example.data.InquiryStatus
import com.example.data.InstituteSettings
import com.example.ui.components.ClassDeskCard
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorBanner
import com.example.ui.components.StatusBadge
import com.example.util.CommunicationUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InquiriesScreen(
    settings: InstituteSettings,
    inquiries: List<Inquiry>,
    batches: List<Batch>,
    onSaveInquiry: (Inquiry, () -> Unit) -> Unit,
    onConvertToStudent: (Inquiry, Batch, () -> Unit) -> Unit,
    onDeleteInquiry: (String, () -> Unit) -> Unit,
    onBack: () -> Unit,
    openAddInitially: Boolean = false,
    onAddConsumed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var statusFilter by remember { mutableStateOf<InquiryStatus?>(null) }
    var showSheet by remember { mutableStateOf(openAddInitially) }
    var editing by remember { mutableStateOf<Inquiry?>(null) }
    var convertTarget by remember { mutableStateOf<Inquiry?>(null) }
    var deleteTarget by remember { mutableStateOf<Inquiry?>(null) }

    if (openAddInitially) {
        if (!showSheet) showSheet = true
        onAddConsumed()
    }

    val filtered = inquiries.filter { statusFilter == null || it.status == statusFilter!!.name }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Admission Inquiries") },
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
                onClick = { editing = null; showSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_inquiry_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add inquiry")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    label = { Text("All (${inquiries.size})") }
                )
                InquiryStatus.entries.forEach { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = if (statusFilter == st) null else st },
                        label = { Text(st.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                EmptyStateView(
                    title = "No admission leads yet",
                    subtitle = "Log walk-in inquiries, demo class requests, and follow-ups. Convert any lead to a student in one tap.",
                    icon = Icons.Rounded.PersonSearch,
                    actionLabel = "Add Inquiry",
                    onAction = { editing = null; showSheet = true }
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(top = 6.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { inq ->
                        val st = InquiryStatus.fromRaw(inq.status)
                        val (bg, fg) = when (st) {
                            InquiryStatus.NEW -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                            InquiryStatus.FOLLOW_UP -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                            InquiryStatus.CONVERTED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                            InquiryStatus.CLOSED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val phone = inq.phone.ifBlank { inq.parentPhone }
                        ClassDeskCard(contentPadding = PaddingValues(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(inq.studentName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = listOfNotNull(
                                            inq.interestedBatch.takeIf { it.isNotBlank() },
                                            InquirySource.fromRaw(inq.source).label
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (inq.followUpDate.isNotBlank()) {
                                        Text(
                                            text = "Follow-up: ${CoachingFormatters.formatDateDisplay(inq.followUpDate)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (inq.notes.isNotBlank()) {
                                        Text(inq.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                StatusBadge(text = st.label, containerColor = bg, contentColor = fg)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row {
                                    IconButton(onClick = { CommunicationUtils.dialPhone(context, phone) }) {
                                        Icon(Icons.Rounded.Call, contentDescription = "Call lead", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    }
                                    IconButton(onClick = {
                                        CommunicationUtils.sendWhatsApp(
                                            context,
                                            phone,
                                            "Hello ${inq.studentName}, thank you for contacting ${settings.instituteName}. We'd love to invite you for a demo class for ${inq.interestedBatch.ifBlank { "our upcoming batch" }}."
                                        )
                                    }) {
                                        Icon(Icons.Rounded.Chat, contentDescription = "WhatsApp lead", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    }
                                    IconButton(onClick = { editing = inq; showSheet = true }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit inquiry", modifier = Modifier.size(20.dp))
                                    }
                                    IconButton(onClick = { deleteTarget = inq }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete inquiry", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                                    }
                                }
                                if (st != InquiryStatus.CONVERTED && batches.isNotEmpty()) {
                                    FilledTonalButton(
                                        onClick = { convertTarget = inq },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Rounded.PersonAddAlt1, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Admit", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSheet) {
        AddEditInquirySheet(
            initial = editing,
            ownerId = settings.ownerId,
            onDismiss = { showSheet = false; editing = null },
            onSave = { inq ->
                onSaveInquiry(inq) { showSheet = false; editing = null }
            }
        )
    }

    convertTarget?.let { inq ->
        var chosenBatch by remember(batches) { mutableStateOf(batches.firstOrNull()) }
        AlertDialog(
            onDismissRequest = { convertTarget = null },
            title = { Text("Convert to Student") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Choose a batch to admit ${inq.studentName}:")
                    batches.forEach { b ->
                        FilterChip(
                            selected = chosenBatch?.id == b.id,
                            onClick = { chosenBatch = b },
                            label = { Text("${b.name} (${CoachingFormatters.formatMoney(b.monthlyFee, settings.currencySymbol)})") }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = chosenBatch != null,
                    onClick = {
                        chosenBatch?.let { b ->
                            onConvertToStudent(inq, b) { convertTarget = null }
                        }
                    }
                ) {
                    Text("Admit Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { convertTarget = null }) { Text("Cancel") }
            }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Inquiry?",
            message = "Delete admission inquiry for ${target.studentName}?",
            onConfirm = { onDeleteInquiry(target.id) { deleteTarget = null } },
            onDismiss = { deleteTarget = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddEditInquirySheet(
    initial: Inquiry?,
    ownerId: String,
    onDismiss: () -> Unit,
    onSave: (Inquiry) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var studentName by remember { mutableStateOf(initial?.studentName ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var parentPhone by remember { mutableStateOf(initial?.parentPhone ?: "") }
    var interestedBatch by remember { mutableStateOf(initial?.interestedBatch ?: "") }
    var source by remember { mutableStateOf(InquirySource.fromRaw(initial?.source ?: InquirySource.WALK_IN.name)) }
    var status by remember { mutableStateOf(InquiryStatus.fromRaw(initial?.status ?: InquiryStatus.NEW.name)) }
    var followUpDate by remember { mutableStateOf(initial?.followUpDate ?: CoachingFormatters.shiftDate(CoachingFormatters.todayIso(), 2)) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(if (initial == null) "New Admission Inquiry" else "Edit Inquiry", style = MaterialTheme.typography.headlineSmall)
            if (error != null) ErrorBanner(error ?: "")
            OutlinedTextField(
                value = studentName,
                onValueChange = { studentName = it },
                label = { Text("Student Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter { c -> c.isDigit() || c == '+' } },
                    label = { Text("Phone") },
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
                value = interestedBatch,
                onValueChange = { interestedBatch = it },
                label = { Text("Interested Batch / Course") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = followUpDate,
                onValueChange = { followUpDate = it },
                label = { Text("Follow-up Date (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Lead Source", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InquirySource.entries.forEach { src ->
                    FilterChip(
                        selected = source == src,
                        onClick = { source = src },
                        label = { Text(src.label) }
                    )
                }
            }
            Text("Status", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InquiryStatus.entries.forEach { st ->
                    FilterChip(
                        selected = status == st,
                        onClick = { status = st },
                        label = { Text(st.label) }
                    )
                }
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes / Demo Feedback") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    if (studentName.trim().isEmpty()) {
                        error = "Student name is required."
                    } else {
                        error = null
                        onSave(
                            Inquiry(
                                id = initial?.id ?: "",
                                ownerId = ownerId,
                                studentName = studentName.trim(),
                                phone = phone.trim(),
                                parentPhone = parentPhone.trim(),
                                interestedBatch = interestedBatch.trim(),
                                source = source.name,
                                status = status.name,
                                followUpDate = followUpDate.trim(),
                                notes = notes.trim()
                            )
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_inquiry_button")
            ) {
                Text(if (initial == null) "Save Inquiry" else "Save Changes")
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
