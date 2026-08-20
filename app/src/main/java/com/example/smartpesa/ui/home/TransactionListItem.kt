package com.example.smartpesa.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.smartpesa.data.local.entity.Transaction
import com.example.smartpesa.data.local.entity.TransactionType
import com.example.smartpesa.ui.components.transactionVisual
import com.example.smartpesa.ui.theme.IncomeGreen
import com.example.smartpesa.util.CurrencyFormatter
import com.example.smartpesa.util.RelativeTimeFormatter

/**
 * A single transaction row.
 *
 * UX notes:
 * - The avatar carries the colour, not the amount. Painting every expense red made an ordinary
 *   month look alarming; expenses are now neutral and only income is tinted green.
 * - Secondary line folds in the M-Pesa fee, which was previously invisible anywhere in the app
 *   despite being parsed and stored.
 * - The whole row is one tap target with a single merged content description for TalkBack.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun TransactionListItem(
    transaction: Transaction,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isIncome = transaction.type == TransactionType.INCOME
    val visual = transactionVisual(transaction)
    val relativeTime = RelativeTimeFormatter.format(transaction.timestamp)

    val amountText = CurrencyFormatter.formatSigned(transaction.amount, isIncome)
    val amountColor = if (isIncome) IncomeGreen else MaterialTheme.colorScheme.onSurface

    val secondaryLine = buildString {
        append(relativeTime)
        if (transaction.feeAmount > 0.0) {
            append("  •  Fee ")
            append(CurrencyFormatter.format(transaction.feeAmount))
        }
    }

    val readOut = "${visual.label}. ${transaction.description}. $amountText. $relativeTime"

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = readOut },
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(visual.accent.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = visual.icon,
                    contentDescription = null,
                    tint = visual.accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = transaction.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = secondaryLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = amountText,
                style = MaterialTheme.typography.titleMedium,
                color = amountColor,
                textAlign = TextAlign.End,
                maxLines = 1
            )
        }
    }
}
