package com.example.smartpesa.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.LocalAtm
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Undo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.MaterialTheme
import com.example.smartpesa.data.local.entity.Transaction
import com.example.smartpesa.data.local.entity.TransactionType
import com.example.smartpesa.ui.theme.ExpenseRed
import com.example.smartpesa.ui.theme.IncomeGreen
import com.example.smartpesa.ui.theme.WarningAmber

/**
 * Presentation metadata for a transaction: the glyph, a short human label for the kind of
 * movement, and the accent colour used for its avatar.
 *
 * Kept in one place so the list row, the detail sheet and any future widget stay consistent.
 */
data class TransactionVisual(
    val icon: ImageVector,
    val label: String,
    val accent: Color
)

@Composable
@ReadOnlyComposable
fun transactionVisual(transaction: Transaction): TransactionVisual {
    val description = transaction.description.lowercase()
    val isIncome = transaction.type == TransactionType.INCOME
    val neutral = MaterialTheme.colorScheme.primary

    return when {
        description.startsWith("received") ->
            TransactionVisual(Icons.AutoMirrored.Filled.CallReceived, "Money in", IncomeGreen)

        description.startsWith("sent to") ->
            TransactionVisual(Icons.AutoMirrored.Filled.CallMade, "Sent", ExpenseRed)

        description.startsWith("paid to") ->
            TransactionVisual(Icons.Default.Storefront, "Paybill", neutral)

        description.startsWith("bought from") ->
            TransactionVisual(Icons.Default.Storefront, "Buy goods", neutral)

        description.startsWith("withdrawal") ->
            TransactionVisual(Icons.Default.LocalAtm, "Withdrawal", WarningAmber)

        description.startsWith("deposit") ->
            TransactionVisual(Icons.Default.AccountBalance, "Deposit", IncomeGreen)

        description.contains("airtime") ->
            TransactionVisual(Icons.Default.PhoneAndroid, "Airtime", neutral)

        description.contains("token") ->
            TransactionVisual(Icons.Default.ElectricBolt, "Tokens", WarningAmber)

        description.contains("fuliza") ->
            TransactionVisual(Icons.Default.CreditCard, "Fuliza", ExpenseRed)

        description.contains("reversal") ->
            TransactionVisual(Icons.Default.Undo, "Reversal", IncomeGreen)

        isIncome ->
            TransactionVisual(Icons.AutoMirrored.Filled.CallReceived, "Money in", IncomeGreen)

        else ->
            TransactionVisual(Icons.Default.SwapHoriz, "Payment", neutral)
    }
}
