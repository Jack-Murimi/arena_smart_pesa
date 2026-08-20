package com.example.smartpesa.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.smartpesa.data.local.entity.Transaction
import com.example.smartpesa.ui.components.TransactionDetailSheet
import com.example.smartpesa.ui.theme.ExpenseRed
import com.example.smartpesa.ui.theme.IncomeGreen
import com.example.smartpesa.util.CurrencyFormatter
import kotlin.math.max

/**
 * Home screen: this month at a glance plus the most recent activity.
 *
 * UX changes over the previous version:
 * - A single hero figure (net) instead of three equally-weighted numbers, with money in/out as
 *   supporting tiles and a proportion bar so the split is readable without doing arithmetic.
 * - Rows are tappable and open a detail sheet.
 * - Skeleton placeholders instead of a bare spinner, so the layout does not jump on first load.
 * - An always-available "Paste SMS" action; previously the only route to capture was buried in
 *   the empty state, which disappeared as soon as one transaction existed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel = hiltViewModel(),
    onNavigateToPermissions: () -> Unit = {},
    onNavigateToPaste: () -> Unit = {},
    onSeeAllTransactions: () -> Unit = {}
) {
    val isLoading by viewModel.isLoading.collectAsState()
    val monthlyOverview by viewModel.monthlyOverview.collectAsState()
    val recentTransactions by viewModel.recentTransactions.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val monthName = viewModel.getCurrentMonthName()

    var selectedTransaction by remember { mutableStateOf<Transaction?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "SmartPesa",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = monthName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        floatingActionButton = {
            if (!isLoading && recentTransactions.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = onNavigateToPaste,
                    icon = { Icon(Icons.Default.ContentPaste, contentDescription = null) },
                    text = { Text("Paste SMS") }
                )
            }
        }
    ) { paddingValues ->
        when {
            isLoading -> LoadingSkeleton(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            )

            recentTransactions.isEmpty() -> EmptyState(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                onEnableCaptureClick = onNavigateToPermissions,
                onPasteClick = onNavigateToPaste
            )

            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "overview") {
                    MonthlyOverviewCard(overview = monthlyOverview)
                }

                item(key = "recent_header") {
                    SectionHeader(
                        title = "Recent activity",
                        actionLabel = "See all",
                        onActionClick = onSeeAllTransactions
                    )
                }

                items(recentTransactions, key = { it.id }) { transaction ->
                    TransactionListItem(
                        transaction = transaction,
                        onClick = { selectedTransaction = transaction }
                    )
                }
            }
        }
    }

    selectedTransaction?.let { transaction ->
        TransactionDetailSheet(
            transaction = transaction,
            onDismiss = { selectedTransaction = null },
            categories = categories,
            onCategorySelected = { category ->
                viewModel.assignCategory(transaction, category)
                selectedTransaction = null
            }
        )
    }
}

/**
 * Hero card: net position for the month, then money in / money out.
 */
@Composable
private fun MonthlyOverviewCard(overview: MonthlyOverview) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Text(
                text = if (overview.net >= 0) "Net saved this month" else "Net spent this month",
                style = MaterialTheme.typography.labelLarge
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = CurrencyFormatter.formatCompact(overview.net),
                style = MaterialTheme.typography.displaySmall
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = "${overview.transactionCount} " +
                    if (overview.transactionCount == 1) "transaction" else "transactions",
                style = MaterialTheme.typography.bodySmall
            )

            Spacer(Modifier.height(16.dp))

            ProportionBar(received = overview.totalReceived, spent = overview.totalSpent)

            Spacer(Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    modifier = Modifier.weight(1f),
                    label = "Money in",
                    amount = overview.totalReceived,
                    accent = IncomeGreen,
                    incoming = true
                )
                StatTile(
                    modifier = Modifier.weight(1f),
                    label = "Money out",
                    amount = overview.totalSpent,
                    accent = ExpenseRed,
                    incoming = false
                )
            }
        }
    }
}

/** Single bar showing the in/out split; avoids a chart dependency for a two-value ratio. */
@Composable
private fun ProportionBar(received: Double, spent: Double) {
    val total = max(received + spent, 0.01)
    val inWeight = (received / total).toFloat().coerceIn(0.02f, 0.98f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .background(
                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f),
                RoundedCornerShape(4.dp)
            )
    ) {
        Box(
            modifier = Modifier
                .weight(inWeight)
                .fillMaxHeight()
                .background(IncomeGreen, RoundedCornerShape(4.dp))
        )
        Spacer(Modifier.width(2.dp))
        Box(
            modifier = Modifier
                .weight(1f - inWeight)
                .fillMaxHeight()
                .background(ExpenseRed, RoundedCornerShape(4.dp))
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    amount: Double,
    accent: androidx.compose.ui.graphics.Color,
    incoming: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .background(accent.copy(alpha = 0.16f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (incoming) {
                            Icons.AutoMirrored.Filled.CallReceived
                        } else {
                            Icons.AutoMirrored.Filled.CallMade
                        },
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(4.dp))

            Text(
                text = CurrencyFormatter.format(amount),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onActionClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        if (actionLabel != null) {
            TextButton(onClick = onActionClick) {
                Text(actionLabel)
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/** Placeholder blocks that mirror the loaded layout so nothing jumps into place. */
@Composable
private fun LoadingSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SkeletonBlock(height = 180.dp)
        SkeletonBlock(height = 20.dp, widthFraction = 0.4f)
        repeat(4) {
            SkeletonBlock(height = 64.dp)
        }
    }
}

@Composable
private fun SkeletonBlock(height: androidx.compose.ui.unit.Dp, widthFraction: Float = 1f) {
    Box(
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .height(height)
            .background(
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                MaterialTheme.shapes.large
            )
    )
}

/**
 * Empty state. Leads with the zero-permission path, because that is the one that always works.
 */
@Composable
private fun EmptyState(
    modifier: Modifier = Modifier,
    onEnableCaptureClick: () -> Unit,
    onPasteClick: () -> Unit
) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Inbox,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(Modifier.height(24.dp))

        Text(
            text = "No transactions yet",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Paste any M-Pesa message to see it turned into a tracked transaction — no permissions needed.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(24.dp))

        ExtendedFloatingActionButton(
            onClick = onPasteClick,
            icon = { Icon(Icons.Default.ContentPaste, contentDescription = null) },
            text = { Text("Paste an M-Pesa SMS") }
        )

        Spacer(Modifier.height(12.dp))

        OutlinedButton(onClick = onEnableCaptureClick) {
            Text("Set up automatic capture")
        }
    }
}
