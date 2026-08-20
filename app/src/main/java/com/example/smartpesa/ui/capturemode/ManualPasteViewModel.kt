package com.example.smartpesa.ui.capturemode

import androidx.lifecycle.ViewModel
import com.example.smartpesa.data.mpesa.MpesaSmsParser
import com.example.smartpesa.data.mpesa.ParsedTransaction
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/**
 * Backs the manual paste screen with a live parse preview.
 *
 * Pasting a message and being bounced back to Home with no idea what was recorded is a poor
 * trade for the "no permissions" path. Running the parser as the user types lets them confirm
 * the amount and counterparty *before* committing anything to the database.
 */
@HiltViewModel
class ManualPasteViewModel @Inject constructor(
    private val parser: MpesaSmsParser
) : ViewModel() {

    /** Parses without persisting. Returns null when the text is not a usable M-Pesa message. */
    fun preview(smsText: String): ParsedTransaction? {
        if (smsText.isBlank()) return null
        return parser.parse(smsText, System.currentTimeMillis())
    }
}
