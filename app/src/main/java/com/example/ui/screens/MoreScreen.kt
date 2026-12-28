package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Class
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.data.InstituteSettings
import com.example.ui.components.ClassDeskCard

enum class MoreDestination {
    HUB, BATCHES, EXPENSES, INQUIRIES, REPORTS, SETTINGS
}

@Composable
fun MoreHubScreen(
    settings: InstituteSettings,
    userEmail: String,
    batchCount: Int,
    inquiryCount: Int,
    expenseCount: Int,
    onNavigate: (MoreDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "More Tools",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Manage batches, leads, expenses, reports & profile",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            ClassDeskCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(settings.instituteName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Lifetime Free • $userEmail",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        item {
            MoreMenuItem(
                icon = Icons.Rounded.Class,
                tint = MaterialTheme.colorScheme.primary,
                bg = MaterialTheme.colorScheme.primaryContainer,
                title = "Batches & Schedules",
                subtitle = "$batchCount batches configured",
                onClick = { onNavigate(MoreDestination.BATCHES) }
            )
        }
        item {
            MoreMenuItem(
                icon = Icons.Rounded.PersonSearch,
                tint = MaterialTheme.colorScheme.tertiary,
                bg = MaterialTheme.colorScheme.tertiaryContainer,
                title = "Admission Inquiries",
                subtitle = "$inquiryCount open follow-ups",
                onClick = { onNavigate(MoreDestination.INQUIRIES) }
            )
        }
        item {
            MoreMenuItem(
                icon = Icons.Rounded.AccountBalanceWallet,
                tint = MaterialTheme.colorScheme.secondary,
                bg = MaterialTheme.colorScheme.secondaryContainer,
                title = "Expense Ledger",
                subtitle = "$expenseCount recorded expenses",
                onClick = { onNavigate(MoreDestination.EXPENSES) }
            )
        }
        item {
            MoreMenuItem(
                icon = Icons.Rounded.BarChart,
                tint = MaterialTheme.colorScheme.primary,
                bg = MaterialTheme.colorScheme.primaryContainer,
                title = "Financial Reports",
                subtitle = "Income vs expense & payment modes",
                onClick = { onNavigate(MoreDestination.REPORTS) }
            )
        }
        item {
            MoreMenuItem(
                icon = Icons.Rounded.Settings,
                tint = MaterialTheme.colorScheme.onSurface,
                bg = MaterialTheme.colorScheme.surfaceVariant,
                title = "Institute Settings",
                subtitle = "Receipt header, prefix, due day & account",
                onClick = { onNavigate(MoreDestination.SETTINGS) }
            )
        }
    }
}

@Composable
private fun MoreMenuItem(
    icon: ImageVector,
    tint: Color,
    bg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    ClassDeskCard(onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = bg,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
