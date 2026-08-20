package com.example.smartpesa.ui.capturemode

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.smartpesa.data.sms.SmsProcessingUtils
import com.example.smartpesa.util.CurrencyFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Manual paste screen for entering M-Pesa SMS manually
 * No permissions required - works immediately
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualPasteScreen(
    onBackPressed: () -> Unit,
    onSmsProcessed: () -> Unit,
    viewModel: ManualPasteViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var smsText by remember { mutableStateOf("") }
    var showSuccess by remember { mutableStateOf(false) }
    var showError by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    // Live parse preview - shows what will be saved before anything is written
    val preview = remember(smsText) { viewModel.preview(smsText) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Manual Paste") },
                navigationIcon = {
                    IconButton(onClick = onBackPressed) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Paste M-Pesa SMS",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "Copy any M-Pesa SMS message and paste it here. SmartPesa will automatically parse and save the transaction.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // SMS Text Field
            OutlinedTextField(
                value = smsText,
                onValueChange = {
                    smsText = it
                    showError = false
                    showSuccess = false
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                label = { Text("M-Pesa SMS Message") },
                placeholder = { Text("Paste your M-Pesa SMS here...") },
                supportingText = {
                    Text("Example: UG9QXAXODW Confirmed. Ksh50.00 sent to...")
                },
                isError = showError,
                maxLines = 8
            )

            // Paste from Clipboard Button
            OutlinedButton(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val clipData = clipboard.primaryClip
                    if (clipData != null && clipData.itemCount > 0) {
                        val text = clipData.getItemAt(0).text?.toString() ?: ""
                        if (text.isNotBlank()) {
                            smsText = text
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.ContentPaste,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Paste from Clipboard")
            }

            // Live preview of the parsed transaction
            if (preview != null && !showSuccess) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Preview",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = CurrencyFormatter.format(preview.amount),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = buildString {
                                append(preview.type.name.replace('_', ' ').lowercase()
                                    .replaceFirstChar { it.uppercase() })
                                preview.counterpartyName?.let {
                                    append(" • ")
                                    append(it)
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        preview.feeAmount?.takeIf { it > 0.0 }?.let { fee ->
                            Text(
                                text = "Transaction cost ${CurrencyFormatter.format(fee)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            // Success/Error Messages
            if (showSuccess) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    )
                ) {
                    Text(
                        text = "✓ Transaction saved successfully! Check the Home screen.",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }

            if (showError) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Text(
                        text = errorMessage,
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Submit Button
            Button(
                onClick = {
                    if (smsText.isBlank()) {
                        showError = true
                        errorMessage = "Please enter an M-Pesa SMS message"
                        return@Button
                    }

                    if (!SmsProcessingUtils.looksLikeMpesaSms(smsText) || preview == null) {
                        showError = true
                        errorMessage = "This doesn't look like an M-Pesa SMS. Make sure it contains 'Confirmed' and transaction details."
                        return@Button
                    }

                    // Process the SMS
                    SmsProcessingUtils.processManualSms(context, smsText)

                    showSuccess = true
                    showError = false

                    // Clear after a delay and navigate back
                    coroutineScope.launch {
                        delay(2000)
                        onSmsProcessed()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = smsText.isNotBlank() && preview != null
            ) {
                Text(if (preview != null) "Save this transaction" else "Process Transaction")
            }

            Text(
                text = "No permissions required • Works offline • Private",
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
