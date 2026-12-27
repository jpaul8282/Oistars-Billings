package com.example.data.model

/**
 * Validation, formatting and detection helpers for payout destinations.
 *
 * A *payout destination* is a saved place money is sent to (a SEPA bank
 * account, a PayPal account, a Stripe Connect account or a SWIFT account).
 * Destinations are entered once and then re-used with a single tap for every
 * future payout, so the input has to be trustworthy: IBANs are verified with
 * the ISO 13616 mod-97 checksum (not just a length check), BICs must follow
 * ISO 9362, and Dutch bank names are recognised from the IBAN bank code so
 * the user rarely has to type the bank name at all.
 */
object PayoutDestinationValidator {

    /** Field keys used in the maps returned by [validate]. */
    const val FIELD_LABEL = "label"
    const val FIELD_RECIPIENT = "recipient"
    const val FIELD_BANK = "bank"
    const val FIELD_ACCOUNT = "account"
    const val FIELD_BIC = "bic"

    /** Official IBAN lengths for the countries Oistars payouts commonly target. */
    private val ibanLengths = mapOf(
        "NL" to 18, "DE" to 22, "BE" to 16, "FR" to 27, "GB" to 22,
        "CH" to 21, "ES" to 24, "IT" to 27, "PL" to 28, "SE" to 24,
        "DK" to 18, "NO" to 15, "FI" to 18, "IE" to 22, "AT" to 20,
        "PT" to 25, "CZ" to 24, "HU" to 28, "LU" to 20, "GR" to 27
    )

    /** Dutch IBAN bank codes (positions 5-8) mapped to the bank's display name. */
    private val dutchBankCodes = mapOf(
        "INGB" to "ING Bank N.V.",
        "ABNA" to "ABN AMRO Bank",
        "RABO" to "Rabobank",
        "ASNB" to "ASN Bank",
        "SNSB" to "SNS Bank",
        "BUNQ" to "bunq",
        "KNAB" to "Knab",
        "TRIO" to "Triodos Bank",
        "FVLB" to "Van Lanschot"
    )

    private val bicRegex = Regex("^[A-Z]{6}[A-Z0-9]{2}([A-Z0-9]{3})?$")
    private val emailRegex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    /** True when this destination type sends money to an email-style account (PayPal). */
    fun usesEmailAccount(type: PayoutDestinationType): Boolean = type == PayoutDestinationType.PAYPAL

    /** True when this destination type needs an IBAN as its account identifier. */
    fun usesIbanAccount(type: PayoutDestinationType): Boolean = type != PayoutDestinationType.PAYPAL

    /** Strips all whitespace and upper-cases the value, e.g. for storing/comparing IBANs. */
    fun normalizeIban(raw: String): String = raw.replace(Regex("\\s+"), "").uppercase()

    /**
     * Normalizes a raw account value for storage: IBANs become compact
     * upper-case, PayPal e-mail addresses are trimmed and lower-cased.
     * Used for the stored value *and* for duplicate detection, so
     * "nl43 ingb ..." and "NL43INGB..." are recognised as the same account.
     */
    fun normalizeAccount(type: PayoutDestinationType, raw: String): String =
        if (usesEmailAccount(type)) raw.trim().lowercase() else normalizeIban(raw)

    /** Groups an IBAN in blocks of four for display/storage, e.g. "NL43 INGB 0006 3721 46". */
    fun formatIban(raw: String): String = normalizeIban(raw).chunked(4).joinToString(" ")

    /** Full ISO 13616 check: shape, country length and the mod-97 checksum == 1. */
    fun isValidIban(raw: String): Boolean {
        val iban = normalizeIban(raw)
        if (iban.length !in 15..34) return false
        if (!iban.matches(Regex("^[A-Z]{2}[0-9]{2}[A-Z0-9]+$"))) return false

        val expectedLength = ibanLengths[iban.substring(0, 2)]
        if (expectedLength != null && iban.length != expectedLength) return false

        // Mod-97: move the first four characters to the end, map letters to
        // numbers (A=10 ... Z=35) and require the result mod 97 == 1.
        val rearranged = iban.substring(4) + iban.substring(0, 4)
        var remainder = 0
        for (char in rearranged) {
            val digitString = if (char.isDigit()) char.toString() else (char.code - 55).toString()
            for (digit in digitString) {
                remainder = (remainder * 10 + (digit - '0')) % 97
            }
        }
        return remainder == 1
    }

    /** ISO 9362 BIC/SWIFT: 4-letter bank, 2-letter country, 2-char location, optional 3-char branch. */
    fun isValidBic(raw: String): Boolean = bicRegex.matches(raw.trim().uppercase())

    fun isValidEmail(raw: String): Boolean = emailRegex.matches(raw.trim())

    /**
     * Recognises the bank from a Dutch IBAN's bank code (e.g. INGB -> ING).
     * Returns null for foreign or unrecognised IBANs; the UI then simply
     * leaves the bank name for the user to type.
     */
    fun bankNameFromIban(raw: String): String? {
        val iban = normalizeIban(raw)
        if (!iban.startsWith("NL") || iban.length < 8) return null
        return dutchBankCodes[iban.substring(4, 8)]
    }

    /** A sensible starter label so the friendly-name field is rarely required. */
    fun suggestedLabel(type: PayoutDestinationType, bankName: String, account: String): String = when {
        bankName.isNotBlank() -> "$bankName account"
        type == PayoutDestinationType.PAYPAL -> "PayPal Business"
        type == PayoutDestinationType.STRIPE_CONNECT -> "Stripe Connect"
        type == PayoutDestinationType.SWIFT_INTERNATIONAL -> "International account"
        else -> "SEPA bank account"
    }

    /**
     * Masks an account for lists and summaries: IBANs keep only country/bank
     * and the last four digits, e-mail addresses keep the first character and
     * the domain. Full account numbers never need to be shown outside the editor.
     */
    fun maskAccount(type: PayoutDestinationType, account: String): String {
        if (account.isBlank()) return "No account"
        return if (usesEmailAccount(type)) {
            val email = account.trim()
            val at = email.indexOf('@')
            if (at > 0) "${email.first()}***${email.substring(at)}" else "***"
        } else {
            val compact = normalizeIban(account)
            if (compact.length <= 8) return formatIban(compact)
            "${compact.substring(0, 4)} ${compact.substring(4, 8)} •••• ${compact.takeLast(4)}"
        }
    }

    /** Short human arrival-time hint shown next to a destination type. */
    fun arrivalHint(type: PayoutDestinationType): String = when (type) {
        PayoutDestinationType.SEPA_BANK -> "Arrives in ~1 business day"
        PayoutDestinationType.PAYPAL -> "Arrives instantly"
        PayoutDestinationType.STRIPE_CONNECT -> "Arrives instantly"
        PayoutDestinationType.SWIFT_INTERNATIONAL -> "Arrives in 2-5 business days"
    }

    /**
     * Validates every field of a destination and returns one message per
     * failing field (keyed by the FIELD_* constants); an empty map means the
     * destination can be saved. Rules differ per rail:
     *  - PayPal: a valid e-mail account; bank/BIC are derived, never typed.
     *  - SWIFT: bank name + IBAN + BIC are all mandatory.
     *  - SEPA / Stripe Connect: IBAN mandatory (mod-97 checked); bank name is
     *    optional because it is recognised from the IBAN when possible; BIC
     *    is optional but must be well-formed when given.
     */
    fun validate(
        type: PayoutDestinationType,
        label: String,
        recipientName: String,
        bankName: String,
        account: String,
        bic: String
    ): Map<String, String> {
        val errors = mutableMapOf<String, String>()

        if (label.trim().length < 2) {
            errors[FIELD_LABEL] = "Give this destination a short name (e.g. Main account)"
        }

        if (!usesEmailAccount(type) && recipientName.isBlank()) {
            errors[FIELD_RECIPIENT] = "Beneficiary name is required"
        }

        if (usesEmailAccount(type)) {
            if (!isValidEmail(account)) {
                errors[FIELD_ACCOUNT] = "Enter the e-mail address of the PayPal account"
            }
        } else {
            if (!isValidIban(account)) {
                errors[FIELD_ACCOUNT] = "Enter a valid IBAN - check digits failed" 
            }
            if (type == PayoutDestinationType.SWIFT_INTERNATIONAL && bankName.isBlank()) {
                errors[FIELD_BANK] = "Bank name is required for international payouts"
            }
            val cleanBic = bic.trim().uppercase()
            if (type == PayoutDestinationType.SWIFT_INTERNATIONAL) {
                if (!isValidBic(cleanBic)) {
                    errors[FIELD_BIC] = "Enter a valid 8 or 11 character BIC (e.g. INGBNL2A)"
                }
            } else if (cleanBic.isNotEmpty() && !isValidBic(cleanBic)) {
                errors[FIELD_BIC] = "BIC must be 8 or 11 characters (e.g. INGBNL2A)"
            }
        }

        return errors
    }
}

