package com.example.smartpesa.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.smartpesa.data.local.entity.Category
import com.example.smartpesa.data.local.entity.Transaction
import com.example.smartpesa.data.local.entity.TransactionType
import com.example.smartpesa.ui.theme.IncomeGreen
import com.example.smartpesa.util.CurrencyFormatter
import java.time.format.DateTimeFormatter

private val DETAIL_DATE_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEEE, d MMM yyyy 'at' h:mm a")

/**
 * Bottom sheet showing everything the parser recovered for one transaction.
 *
 * Previously the list rows accepted an onClick that nothing ever passed, so the fee, the
 * M-Pesa code, the running balance and the original SMS were captured but unreachable from
 * the UI. This surfaces them, and lets the user copy the code for disputes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDetailSheet(
    transaction: Transaction,
    onDismiss: () -> Unit,
    categories: List<Category> = emptyList(),
    onCategorySelected: (Category?) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current
    var showRawSms by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }

    val isIncome = transaction.type == TransactionType.INCOME
    val visual = transactionVisual(transaction)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 32.dp)
        ) {
            // Header ------------------------------------------------------
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(visual.accent.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = visual.icon,
                        contentDescription = null,
                        tint = visual.accent
                    )
                }

                Spacer(Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = visual.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = transaction.description,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = CurrencyFormatter.formatSigned(transaction.amount, isIncome),
                style = MaterialTheme.typography.headlineMedium,
                color = if (isIncome) IncomeGreen else MaterialTheme.colorScheme.onSurface
            )

            Spacer(Modifier.height(20.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))

            // Detail rows -------------------------------------------------
            DetailRow(label = "Date", value = transaction.timestamp.format(DETAIL_DATE_FORMAT))

            DetailRow(
                label = "Transaction cost",
                value = if (transaction.feeAmount > 0.0) {
                    CurrencyFormatter.format(transaction.feeAmount)
                } else {
                    "Free"
                }
            )

            if (transaction.feeAmount > 0.0) {
                DetailRow(
                    label = "Total leaving M-Pesa",
                    value = CurrencyFormatter.format(transaction.amount + transaction.feeAmount)
                )
            }

            // Category ----------------------------------------------------
            // Budgets are keyed on categoryId, and until now nothing in the app could set it,
            // so every budget read 0% used. This is the assignment point.
            val currentCategory = categories.firstOrNull { it.id == transaction.categoryId }
            val assignableCategories = categories.filter { it.type == transaction.type }

            DetailRow(
                label = "Category",
                value = currentCategory?.name ?: "Uncategorised",
                trailing = {
                    if (assignableCategories.isNotEmpty()) {
                        TextButton(onClick = { showCategoryPicker = !showCategoryPicker }) {
                            Text(if (currentCategory == null) "Set" else "Change")
                        }
                    }
                }
            )

            if (showCategoryPicker && assignableCategories.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(assignableCategories, key = { it.id }) { category ->
                        FilterChip(
                            selected = category.id == transaction.categoryId,
                            onClick = {
                                val next = if (category.id == transaction.categoryId) null else category
                                onCategorySelected(next)
                                showCategoryPicker = false
                            },
                            label = { Text(category.name) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            DetailRow(label = "Captured via", value = transaction.source)

            transaction.mpesaCode?.let { code ->
                DetailRow(
                    label = "M-Pesa code",
                    value = code,
                    trailing = {
                        TextButton(
                            onClick = { clipboard.setText(AnnotatedString(code)) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Copy")
                        }
                    }
                )
            }

            // Original message -------------------------------------------
            transaction.originalSmsBody?.let { raw ->
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()

                TextButton(
                    onClick = { showRawSms = !showRawSms },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (showRawSms) "Hide original message" else "Show original message")
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = if (showRawSms) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null
                    )
                }

                if (showRawSms) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = raw,
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.End
            )
            trailing?.invoke()
        }
    }
}
