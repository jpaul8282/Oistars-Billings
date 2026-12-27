package com.example

import com.example.data.model.PayoutDestinationType
import com.example.data.model.PayoutDestinationValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PayoutDestinationValidatorTest {

    // --- IBAN (ISO 13616 mod-97) ---

    @Test
    fun `known-good IBANs pass the mod-97 check`() {
        assertTrue(PayoutDestinationValidator.isValidIban("NL43 INGB 0006 3721 46"))
        assertTrue(PayoutDestinationValidator.isValidIban("NL91ABNA0417164300"))
        assertTrue(PayoutDestinationValidator.isValidIban("DE89 3704 0044 0532 0130 00"))
        assertTrue(PayoutDestinationValidator.isValidIban("GB29 NWBK 6016 1331 9268 19"))
        assertTrue(PayoutDestinationValidator.isValidIban("FR14 2004 1010 0505 0001 3M02 606"))
        assertTrue(PayoutDestinationValidator.isValidIban("BE68 5390 0754 7034"))
    }

    @Test
    fun `wrong check digits fail even when length is right`() {
        assertFalse(PayoutDestinationValidator.isValidIban("NL44 INGB 0006 3721 46"))
        assertFalse(PayoutDestinationValidator.isValidIban("NL43 INGB 0006 3721 47"))
    }

    @Test
    fun `wrong country length and junk fail`() {
        // 17 chars with an NL prefix can never be a Dutch IBAN.
        assertFalse(PayoutDestinationValidator.isValidIban("NL43 INGB 0006 3721 4"))
        assertFalse(PayoutDestinationValidator.isValidIban(""))
        assertFalse(PayoutDestinationValidator.isValidIban("not an iban"))
        assertFalse(PayoutDestinationValidator.isValidIban("NL43INGB000637214!"))
    }

    @Test
    fun `lowercase and spacing are normalized away`() {
        assertEquals("NL43INGB0006372146", PayoutDestinationValidator.normalizeIban("nl43 ingb 0006 3721 46"))
        assertTrue(PayoutDestinationValidator.isValidIban("nl43ingb0006372146"))
        assertEquals("NL43 INGB 0006 3721 46", PayoutDestinationValidator.formatIban("NL43INGB0006372146"))
    }

    // --- Bank detection from IBAN ---

    @Test
    fun `bank name is recognised from the Dutch IBAN bank code`() {
        assertEquals("ING Bank N.V.", PayoutDestinationValidator.bankNameFromIban("NL43 INGB 0006 3721 46"))
        assertEquals("ABN AMRO Bank", PayoutDestinationValidator.bankNameFromIban("NL91 ABNA 0417 1643 00"))
        assertEquals("Rabobank", PayoutDestinationValidator.bankNameFromIban("NL39 RABO 0300 0652 64"))
        assertNull(PayoutDestinationValidator.bankNameFromIban("DE89 3704 0044 0532 0130 00"))
        assertNull(PayoutDestinationValidator.bankNameFromIban(""))
    }

    // --- BIC / e-mail ---

    @Test
    fun `BIC accepts 8 and 11 characters only`() {
        assertTrue(PayoutDestinationValidator.isValidBic("INGBNL2A"))
        assertTrue(PayoutDestinationValidator.isValidBic("ingbnl2a"))
        assertTrue(PayoutDestinationValidator.isValidBic("INGBNL2AXXX"))
        assertFalse(PayoutDestinationValidator.isValidBic("INGBNL2"))
        assertFalse(PayoutDestinationValidator.isValidBic("INGBNL2AX"))
        assertFalse(PayoutDestinationValidator.isValidBic("INGB NL2A"))
        assertFalse(PayoutDestinationValidator.isValidBic(""))
    }

    @Test
    fun `PayPal account must be an e-mail address`() {
        assertTrue(PayoutDestinationValidator.isValidEmail("westerveldjp@gmail.com"))
        assertFalse(PayoutDestinationValidator.isValidEmail("westerveldjp"))
        assertFalse(PayoutDestinationValidator.isValidEmail("a@b"))
        assertFalse(PayoutDestinationValidator.isValidEmail(""))
    }

    // --- Masking / normalization for storage + duplicate detection ---

    @Test
    fun `accounts are masked for lists and summaries`() {
        assertEquals(
            "NL43 INGB •••• 2146",
            PayoutDestinationValidator.maskAccount(PayoutDestinationType.SEPA_BANK, "NL43 INGB 0006 3721 46")
        )
        assertEquals(
            "w***@gmail.com",
            PayoutDestinationValidator.maskAccount(PayoutDestinationType.PAYPAL, "westerveldjp@gmail.com")
        )
        assertEquals("No account", PayoutDestinationValidator.maskAccount(PayoutDestinationType.SEPA_BANK, ""))
    }

    @Test
    fun `normalization makes differently-typed duplicates compare equal`() {
        val typed = PayoutDestinationValidator.normalizeAccount(PayoutDestinationType.SEPA_BANK, "nl43 ingb0006 372146")
        val stored = PayoutDestinationValidator.normalizeAccount(PayoutDestinationType.SEPA_BANK, "NL43 INGB 0006 3721 46")
        assertEquals(stored, typed)

        val typedMail = PayoutDestinationValidator.normalizeAccount(PayoutDestinationType.PAYPAL, "  WesterveldJP@Gmail.com ")
        assertEquals("westerveldjp@gmail.com", typedMail)
    }

    // --- Full destination validation per rail ---

    @Test
    fun `valid SEPA destination has no errors and BIC may be blank`() {
        val errors = PayoutDestinationValidator.validate(
            type = PayoutDestinationType.SEPA_BANK,
            label = "Main ING account",
            recipientName = "Oistars International B.V.",
            bankName = "",
            account = "NL43 INGB 0006 3721 46",
            bic = ""
        )
        assertTrue(errors.isEmpty())
    }

    @Test
    fun `SEPA destination rejects bad IBAN, short label and malformed BIC`() {
        val errors = PayoutDestinationValidator.validate(
            type = PayoutDestinationType.SEPA_BANK,
            label = "x",
            recipientName = "",
            bankName = "",
            account = "NL44 INGB 0006 3721 46",
            bic = "INGB"
        )
        assertTrue(errors.containsKey(PayoutDestinationValidator.FIELD_LABEL))
        assertTrue(errors.containsKey(PayoutDestinationValidator.FIELD_RECIPIENT))
        assertTrue(errors.containsKey(PayoutDestinationValidator.FIELD_ACCOUNT))
        assertTrue(errors.containsKey(PayoutDestinationValidator.FIELD_BIC))
    }

    @Test
    fun `SWIFT destination requires bank name and BIC`() {
        val errors = PayoutDestinationValidator.validate(
            type = PayoutDestinationType.SWIFT_INTERNATIONAL,
            label = "US supplier",
            recipientName = "Supplier LLC",
            bankName = "",
            account = "DE89 3704 0044 0532 0130 00",
            bic = ""
        )
        assertTrue(errors.containsKey(PayoutDestinationValidator.FIELD_BANK))
        assertTrue(errors.containsKey(PayoutDestinationValidator.FIELD_BIC))
        assertFalse(errors.containsKey(PayoutDestinationValidator.FIELD_ACCOUNT))
    }

    @Test
    fun `PayPal destination validates the e-mail instead of an IBAN`() {
        val ok = PayoutDestinationValidator.validate(
            type = PayoutDestinationType.PAYPAL,
            label = "PayPal Business",
            recipientName = "",
            bankName = "",
            account = "finance@example.com",
            bic = ""
        )
        assertTrue(ok.isEmpty())

        val bad = PayoutDestinationValidator.validate(
            type = PayoutDestinationType.PAYPAL,
            label = "PayPal Business",
            recipientName = "",
            bankName = "",
            account = "NL43 INGB 0006 3721 46",
            bic = ""
        )
        assertTrue(bad.containsKey(PayoutDestinationValidator.FIELD_ACCOUNT))
    }
}

