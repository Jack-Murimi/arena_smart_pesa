package com.example.smartpesa.data.mpesa

import java.util.regex.Matcher
import java.util.regex.Pattern
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Parser for M-Pesa SMS messages.
 *
 * Design notes:
 * - Counterparty names are captured as a single lazy blob that stops at a *terminator*
 *   (" for account", " on <digit>", " via ", "New M-PESA", "Transaction cost", end of text)
 *   rather than by whitelisting characters. Character whitelists such as `[A-Z\s]` silently
 *   truncated multi-word names and broke on digits, hyphens and initials
 *   ("Equity Bulk Account 300600", "JAMII TELECOMMUNICATION-FIBER", "Jane W. Kamau").
 * - Any trailing MSISDN (plain or masked) is split off the blob afterwards, so the name and
 *   the phone number are both recovered from one match.
 * - Amounts are extracted with a *type specific* pattern first and only fall back to
 *   "first Ksh figure in the message", which used to pick up Fuliza/limit figures.
 * - Purely informational messages (overdraft advisories, balance enquiries, failures) return
 *   null so they are never persisted as expenses.
 */
@Singleton
class MpesaSmsParser @Inject constructor() {

    companion object {

        /** M-Pesa reference code at the start: "UG9QXAXODW Confirmed." (codes are 10 chars). */
        private val CODE_PATTERN = Pattern.compile(
            """^\s*([A-Z0-9]{8,12})\s+Confirmed""",
            Pattern.CASE_INSENSITIVE
        )

        /**
         * Where a counterparty name ends. Kept as one shared lookahead so every transaction
         * type terminates consistently. Note `\z` (end of input) instead of `$`.
         */
        private const val NAME_END =
            """(?=\s+for\s+account\b|\s+on\s+\d|\s+via\s|\s*\.?\s*New\s+M-PESA|\s*\.?\s*Transaction\s+cost|\s*\.\s*\z|\z)"""

        private const val MONEY = """[0-9,]+(?:\.[0-9]{1,2})?"""

        // Generic fallbacks -------------------------------------------------

        private val AMOUNT_PATTERN = Pattern.compile(
            """(?:Ksh|KES)\.?\s*($MONEY)""",
            Pattern.CASE_INSENSITIVE
        )

        /** "New M-PESA balance is Ksh0.00" and "Your M-PESA balance is 1218.98" (no Ksh prefix). */
        private val BALANCE_PATTERN = Pattern.compile(
            """(?:New|Your)\s+M-PESA\s+balance\s+(?:is|was)\s+(?:Ksh|KES)?\.?\s*($MONEY)""",
            Pattern.CASE_INSENSITIVE
        )

        private val FEE_PATTERN = Pattern.compile(
            """Transaction\s+cost[,:]?\s*(?:Ksh|KES)?\.?\s*($MONEY)""",
            Pattern.CASE_INSENSITIVE
        )

        private val ACCOUNT_PATTERN = Pattern.compile(
            """for\s+account\s+([^\s,.]+)""",
            Pattern.CASE_INSENSITIVE
        )

        /** Trailing Kenyan MSISDN, plain (0758625343) or masked (0758***343). */
        private val TRAILING_PHONE_PATTERN = Pattern.compile(
            """(?:^|[\s,])((?:\+?254|0)\d{2}[\d*]{3,8})\s*\z"""
        )

        // Transaction-type detection ----------------------------------------

        private val SENT_TO_PATTERN = Pattern.compile(
            """\bsent\s+to\s+(.+?)$NAME_END""",
            Pattern.CASE_INSENSITIVE
        )

        private val PAID_TO_PATTERN = Pattern.compile(
            """\bpaid\s+to\s+(.+?)$NAME_END""",
            Pattern.CASE_INSENSITIVE
        )

        private val RECEIVE_PATTERN = Pattern.compile(
            """You\s+have\s+received\s+(?:Ksh|KES)?\.?\s*$MONEY\s+from\s+(.+?)$NAME_END""",
            Pattern.CASE_INSENSITIVE
        )

        private val WITHDRAWAL_PATTERN = Pattern.compile(
            """Withdraw\s+(?:Ksh|KES)?\.?\s*$MONEY\s+from\s+(.+?)$NAME_END""",
            Pattern.CASE_INSENSITIVE
        )

        private val DEPOSIT_PATTERN = Pattern.compile(
            """Give\s+(?:Ksh|KES)?\.?\s*$MONEY\s+cash\s+to\s+(.+?)$NAME_END""",
            Pattern.CASE_INSENSITIVE
        )

        private val AIRTIME_PATTERN = Pattern.compile(
            """You\s+bought\s+(?:Ksh|KES)?\.?\s*$MONEY\s+of\s+airtime""",
            Pattern.CASE_INSENSITIVE
        )

        private val TOKEN_PATTERN = Pattern.compile(
            """(?:sent|paid)\s+to\s+(?:KPLC|Kenya\s+Power)""",
            Pattern.CASE_INSENSITIVE
        )

        private val FULIZA_REPAYMENT_PATTERN = Pattern.compile(
            """from\s+your\s+M-PESA\s+has\s+been\s+used\s+to\s+.*?pay.*?Fuliza""",
            Pattern.CASE_INSENSITIVE
        )

        private val REVERSAL_PATTERN = Pattern.compile(
            """\breversal\b|has\s+been\s+reversed""",
            Pattern.CASE_INSENSITIVE
        )

        /** Splits "3000431 - Unipros Agriculture" into agent number and agent name. */
        private val AGENT_PATTERN = Pattern.compile("""^(\d+)\s*-?\s*(.*)""")

        /**
         * Confirmations that are NOT money movements. Storing these was turning overdraft
         * advisories and balance enquiries into phantom expenses.
         */
        private val NON_TRANSACTIONAL_PATTERNS = listOf(
            Pattern.compile("""Fuliza\s+M-PESA\s+amount\s+is""", Pattern.CASE_INSENSITIVE),
            Pattern.compile("""balance\s+was\s+(?:Ksh|KES)""", Pattern.CASE_INSENSITIVE),
            Pattern.compile("""Your\s+M-PESA\s+(?:account|SIM)""", Pattern.CASE_INSENSITIVE),
            Pattern.compile(
                """failed|cancelled|is\s+not\s+registered|insufficient""",
                Pattern.CASE_INSENSITIVE
            )
        )

        // Type-specific amount patterns --------------------------------------

        private val AMOUNT_BEFORE_SENT_PATTERN = Pattern.compile(
            """(?:Ksh|KES)\.?\s*($MONEY)\s+(?:sent|paid)\s+to""",
            Pattern.CASE_INSENSITIVE
        )
        private val AMOUNT_RECEIVED_PATTERN = Pattern.compile(
            """received\s+(?:Ksh|KES)?\.?\s*($MONEY)""",
            Pattern.CASE_INSENSITIVE
        )
        private val AMOUNT_WITHDRAWN_PATTERN = Pattern.compile(
            """Withdraw\s+(?:Ksh|KES)?\.?\s*($MONEY)""",
            Pattern.CASE_INSENSITIVE
        )
        private val AMOUNT_DEPOSITED_PATTERN = Pattern.compile(
            """Give\s+(?:Ksh|KES)?\.?\s*($MONEY)""",
            Pattern.CASE_INSENSITIVE
        )
        private val AMOUNT_BOUGHT_PATTERN = Pattern.compile(
            """bought\s+(?:Ksh|KES)?\.?\s*($MONEY)""",
            Pattern.CASE_INSENSITIVE
        )
        private val AMOUNT_FULIZA_PATTERN = Pattern.compile(
            """(?:Ksh|KES)\.?\s*($MONEY)\s+from\s+your\s+M-PESA""",
            Pattern.CASE_INSENSITIVE
        )
    }

    /**
     * Parse an M-Pesa SMS message.
     *
     * @param smsBody the SMS message body
     * @param timestamp SMS timestamp in milliseconds
     * @return a [ParsedTransaction], or null when the message is not an M-Pesa money movement
     */
    fun parse(smsBody: String, timestamp: Long): ParsedTransaction? {
        val body = smsBody.trim()
        if (body.isBlank() || !body.contains("Confirmed", ignoreCase = true)) return null

        val code = firstGroup(CODE_PATTERN, body) ?: return null

        // Informational confirmations are acknowledged but never stored.
        if (NON_TRANSACTIONAL_PATTERNS.any { it.matcher(body).find() }) return null

        val balance = amountOrNull(BALANCE_PATTERN, body)
        val fee = amountOrNull(FEE_PATTERN, body)
        val account = firstGroup(ACCOUNT_PATTERN, body)

        fun build(
            type: TransactionType,
            amount: Double,
            feeAmount: Double? = null,
            name: String? = null,
            phone: String? = null,
            counterpartyAccount: String? = null
        ) = ParsedTransaction(
            type = type,
            amount = amount,
            feeAmount = feeAmount,
            counterpartyName = name,
            counterpartyPhone = phone,
            counterpartyAccount = counterpartyAccount,
            mpesaCode = code,
            balance = balance,
            rawSmsBody = smsBody,
            timestamp = timestamp
        )

        // Order matters: the most specific formats are tested first.

        if (FULIZA_REPAYMENT_PATTERN.matcher(body).find()) {
            return build(
                type = TransactionType.FULIZA_REPAYMENT,
                amount = amount(body, AMOUNT_FULIZA_PATTERN),
                name = "Fuliza M-PESA"
            )
        }

        if (REVERSAL_PATTERN.matcher(body).find()) {
            return build(
                type = TransactionType.REVERSAL,
                amount = amount(body),
                name = "M-PESA Reversal"
            )
        }

        firstGroup(WITHDRAWAL_PATTERN, body)?.let { blob ->
            val agent = clean(blob).orEmpty()
            val agentMatcher = AGENT_PATTERN.matcher(agent)
            val (agentNumber, agentName) = if (agentMatcher.find()) {
                agentMatcher.group(1) to clean(agentMatcher.group(2))
            } else {
                null to clean(agent)
            }
            return build(
                type = TransactionType.WITHDRAWAL,
                amount = amount(body, AMOUNT_WITHDRAWN_PATTERN),
                feeAmount = fee,
                name = agentName ?: agentNumber
            )
        }

        firstGroup(DEPOSIT_PATTERN, body)?.let { blob ->
            return build(
                type = TransactionType.DEPOSIT,
                amount = amount(body, AMOUNT_DEPOSITED_PATTERN),
                feeAmount = fee,
                name = clean(blob)
            )
        }

        if (AIRTIME_PATTERN.matcher(body).find()) {
            return build(
                type = TransactionType.AIRTIME,
                amount = amount(body, AMOUNT_BOUGHT_PATTERN),
                feeAmount = fee,
                name = "Airtime"
            )
        }

        if (TOKEN_PATTERN.matcher(body).find()) {
            return build(
                type = TransactionType.TOKEN_PURCHASE,
                amount = amount(body, AMOUNT_BEFORE_SENT_PATTERN),
                feeAmount = fee,
                name = "KPLC",
                counterpartyAccount = account
            )
        }

        firstGroup(RECEIVE_PATTERN, body)?.let { blob ->
            val (name, phone) = splitTrailingPhone(blob)
            return build(
                type = TransactionType.RECEIVE,
                amount = amount(body, AMOUNT_RECEIVED_PATTERN),
                name = name,
                phone = phone
            )
        }

        val sentTo = firstGroup(SENT_TO_PATTERN, body)
        val paidTo = firstGroup(PAID_TO_PATTERN, body)

        // "sent to X for account Y" / "paid to X for account Y" is a paybill.
        if (account != null && (sentTo != null || paidTo != null)) {
            val (name, _) = splitTrailingPhone(sentTo ?: paidTo)
            return build(
                type = TransactionType.PAYBILL,
                amount = amount(body, AMOUNT_BEFORE_SENT_PATTERN),
                feeAmount = fee,
                name = name ?: account,
                counterpartyAccount = account
            )
        }

        // "paid to X" with no account number is a Lipa na M-PESA till (buy goods).
        if (paidTo != null) {
            val (name, phone) = splitTrailingPhone(paidTo)
            return build(
                type = TransactionType.BUY_GOODS,
                amount = amount(body, AMOUNT_BEFORE_SENT_PATTERN),
                feeAmount = fee,
                name = name,
                phone = phone
            )
        }

        // "sent to X" with no account number is a person-to-person send.
        if (sentTo != null) {
            val (name, phone) = splitTrailingPhone(sentTo)
            return build(
                type = TransactionType.SEND,
                amount = amount(body, AMOUNT_BEFORE_SENT_PATTERN),
                feeAmount = fee,
                name = name,
                phone = phone
            )
        }

        return build(type = TransactionType.UNKNOWN, amount = amount(body))
    }

    // Helpers ---------------------------------------------------------------

    /** Runs [pattern] and returns group 1, or null when there is no match. */
    private fun firstGroup(pattern: Pattern, text: String): String? {
        val matcher: Matcher = pattern.matcher(text)
        return if (matcher.find()) matcher.group(1) else null
    }

    private fun amountOrNull(pattern: Pattern, text: String): Double? =
        firstGroup(pattern, text)?.replace(",", "")?.toDoubleOrNull()

    /**
     * Extracts an amount, trying the type-specific patterns in order before falling back to
     * the first currency figure anywhere in the message.
     */
    private fun amount(text: String, vararg preferred: Pattern): Double {
        preferred.forEach { pattern ->
            amountOrNull(pattern, text)?.let { return it }
        }
        return amountOrNull(AMOUNT_PATTERN, text) ?: 0.0
    }

    /** Trims surrounding whitespace and trailing punctuation, preserving inner spacing. */
    private fun clean(value: String?): String? =
        value?.trim()?.trimEnd(' ', ',', ';', ':', '.', '-')?.trim()?.takeIf { it.isNotEmpty() }

    /**
     * Splits a counterparty blob such as "TORY RUKWARO, 0758***343" into name and phone.
     * Numbers that are not Kenyan MSISDNs (bank/agent short codes) are left in the name.
     */
    private fun splitTrailingPhone(blob: String?): Pair<String?, String?> {
        if (blob == null) return null to null
        val matcher = TRAILING_PHONE_PATTERN.matcher(blob)
        return if (matcher.find()) {
            clean(blob.substring(0, matcher.start(1))) to matcher.group(1)
        } else {
            clean(blob) to null
        }
    }
}
