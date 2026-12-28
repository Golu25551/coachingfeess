package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceMark
import com.example.data.AttendanceRecord
import com.example.data.Batch
import com.example.data.CoachingFormatters
import com.example.data.Student
import com.example.data.StudentStatus
import com.example.ui.components.AvatarInitials
import com.example.ui.components.ClassDeskCard
import com.example.ui.components.DateSwitcherBar
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusBadge

@Composable
fun AttendanceScreen(
    batches: List<Batch>,
    students: List<Student>,
    attendanceRecords: List<AttendanceRecord>,
    selectedDate: String,
    onShiftDate: (Int) -> Unit,
    onPickDate: (String) -> Unit,
    onSaveAttendance: (Batch, String, List<String>, List<String>, List<String>) -> Unit,
    onGoToBatches: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0=Mark Daily, 1=History
    var selectedBatchId by remember(batches) { mutableStateOf(batches.firstOrNull()?.id ?: "") }
    val selectedBatch = batches.firstOrNull { it.id == selectedBatchId } ?: batches.firstOrNull()
    val batchStudents = remember(students, selectedBatch?.id) {
        students.filter { it.batchId == selectedBatch?.id && it.status == StudentStatus.ACTIVE.name }
            .sortedBy { it.name.lowercase() }
    }

    val existingRecord = remember(attendanceRecords, selectedBatch?.id, selectedDate) {
        attendanceRecords.firstOrNull { it.batchId == selectedBatch?.id && it.date == selectedDate }
    }

    val markMap = remember { mutableStateMapOf<String, AttendanceMark>() }

    LaunchedEffect(selectedBatch?.id, selectedDate, existingRecord, batchStudents) {
        markMap.clear()
        batchStudents.forEach { student ->
            val savedMark = when {
                existingRecord?.absentIds?.contains(student.id) == true -> AttendanceMark.ABSENT
                existingRecord?.lateIds?.contains(student.id) == true -> AttendanceMark.LATE
                else -> AttendanceMark.PRESENT
            }
            markMap[student.id] = savedMark
        }
    }

    val presentCount = batchStudents.count { (markMap[it.id] ?: AttendanceMark.PRESENT) == AttendanceMark.PRESENT }
    val absentCount = batchStudents.count { markMap[it.id] == AttendanceMark.ABSENT }
    val lateCount = batchStudents.count { markMap[it.id] == AttendanceMark.LATE }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (activeTab == 0 && selectedBatch != null && batchStudents.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "P:$presentCount  •  A:$absentCount  •  L:$lateCount",
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (existingRecord != null) "Updating saved sheet" else "Ready to save",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = {
                                val pIds = batchStudents.filter { (markMap[it.id] ?: AttendanceMark.PRESENT) == AttendanceMark.PRESENT }.map { it.id }
                                val aIds = batchStudents.filter { markMap[it.id] == AttendanceMark.ABSENT }.map { it.id }
                                val lIds = batchStudents.filter { markMap[it.id] == AttendanceMark.LATE }.map { it.id }
                                onSaveAttendance(selectedBatch, selectedDate, pIds, aIds, lIds)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("save_attendance_button")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save")
                        }
                    }
                }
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
            Text(
                text = "Attendance",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Quick daily roll call & attendance history",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            PrimaryTabRow(
                selectedTabIndex = activeTab,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Mark Daily") }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("History (${attendanceRecords.size})") }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (activeTab == 0) {
                DateSwitcherBar(
                    dateIso = selectedDate,
                    onPrevious = { onShiftDate(-1) },
                    onNext = { onShiftDate(1) },
                    onPickDate = onPickDate
                )

                Spacer(modifier = Modifier.height(10.dp))

                if (batches.isEmpty()) {
                    EmptyStateView(
                        title = "No batches created yet",
                        subtitle = "Create a coaching batch first to take daily attendance.",
                        icon = Icons.Rounded.FactCheck,
                        actionLabel = "Manage Batches",
                        onAction = onGoToBatches
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        batches.forEach { batch ->
                            FilterChip(
                                selected = selectedBatch?.id == batch.id,
                                onClick = { selectedBatchId = batch.id },
                                label = { Text(batch.name) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    if (batchStudents.isEmpty()) {
                        EmptyStateView(
                            title = "No active students in ${selectedBatch?.name}",
                            subtitle = "Admit students to this batch to start marking daily attendance.",
                            icon = Icons.Rounded.FactCheck
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { batchStudents.forEach { markMap[it.id] = AttendanceMark.PRESENT } },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("All Present")
                            }
                            TextButton(
                                onClick = { batchStudents.forEach { markMap[it.id] = AttendanceMark.ABSENT } }
                            ) {
                                Text("All Absent", color = MaterialTheme.colorScheme.error)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(batchStudents, key = { it.id }) { student ->
                                val mark = markMap[student.id] ?: AttendanceMark.PRESENT
                                AttendanceStudentRow(
                                    student = student,
                                    selectedMark = mark,
                                    onMarkChange = { markMap[student.id] = it }
                                )
                            }
                        }
                    }
                }
            } else {
                // History tab
                if (attendanceRecords.isEmpty()) {
                    EmptyStateView(
                        title = "No attendance history yet",
                        subtitle = "Saved daily sheets will appear here with present, absent, and late totals.",
                        icon = Icons.Rounded.History
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(attendanceRecords, key = { it.id }) { rec ->
                            val pct = if (rec.totalCount > 0L) {
                                ((rec.presentCount + rec.lateCount) * 100 / rec.totalCount).toInt()
                            } else 0
                            ClassDeskCard(
                                onClick = {
                                    selectedBatchId = rec.batchId
                                    onPickDate(rec.date)
                                    activeTab = 0
                                },
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rec.batchName, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = CoachingFormatters.formatDateDisplay(rec.date),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusBadge(
                                        text = "$pct% Present",
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    StatusBadge(
                                        text = "P: ${rec.presentCount}",
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    StatusBadge(
                                        text = "A: ${rec.absentCount}",
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    StatusBadge(
                                        text = "L: ${rec.lateCount}",
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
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

@Composable
private fun AttendanceStudentRow(
    student: Student,
    selectedMark: AttendanceMark,
    onMarkChange: (AttendanceMark) -> Unit
) {
    ClassDeskCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarInitials(name = student.name, size = 36.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = student.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (student.rollNumber.isNotBlank()) {
                    Text(
                        text = "Roll #${student.rollNumber}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                AttendanceTogglePill(
                    label = "P",
                    selected = selectedMark == AttendanceMark.PRESENT,
                    selectedBg = MaterialTheme.colorScheme.primary,
                    selectedFg = MaterialTheme.colorScheme.onPrimary,
                    onClick = { onMarkChange(AttendanceMark.PRESENT) }
                )
                AttendanceTogglePill(
                    label = "A",
                    selected = selectedMark == AttendanceMark.ABSENT,
                    selectedBg = MaterialTheme.colorScheme.error,
                    selectedFg = MaterialTheme.colorScheme.onError,
                    onClick = { onMarkChange(AttendanceMark.ABSENT) }
                )
                AttendanceTogglePill(
                    label = "L",
                    selected = selectedMark == AttendanceMark.LATE,
                    selectedBg = MaterialTheme.colorScheme.secondary,
                    selectedFg = MaterialTheme.colorScheme.onSecondary,
                    onClick = { onMarkChange(AttendanceMark.LATE) }
                )
            }
        }
    }
}

@Composable
private fun AttendanceTogglePill(
    label: String,
    selected: Boolean,
    selectedBg: androidx.compose.ui.graphics.Color,
    selectedFg: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) selectedBg else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.size(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = if (selected) selectedFg else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
