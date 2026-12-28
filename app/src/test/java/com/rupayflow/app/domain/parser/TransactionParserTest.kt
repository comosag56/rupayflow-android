package com.rupayflow.app.domain.parser

import com.rupayflow.app.domain.model.TransactionSource
import com.rupayflow.app.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.File

class TransactionParserTest {

    private lateinit var parser: TransactionParser

    @Before
    fun setUp() {
        val rulesFile = listOf(
            File("src/main/assets/parser_rules.json"),
            File("app/src/main/assets/parser_rules.json")
        ).firstOrNull { it.exists() }
            ?: error("Could not locate parser_rules.json asset for unit tests")
        val config = ParserRulesConfig.fromJson(rulesFile.readText())
        parser = TransactionParser(config)
    }

    @Test
    fun parsesHdfcUpiDebitSms() {
        val sms = "Sent Rs.249.50 from HDFC Bank A/c XX4821 to SWIGGY on 25/12/26. UPI Ref 436012345678."
        val result = parser.parseSms("VM-HDFCBK", sms, 1_700_000_000_000L)
        assertNotNull(result)
        assertEquals(24_950L, result!!.amountPaise)
        assertEquals(TransactionType.DEBIT, result.type)
        assertEquals("4821", result.accountLast4)
        assertEquals("HDFC Bank", result.bankName)
        assertEquals("436012345678", result.utrRef)
        assertEquals(TransactionSource.SMS, result.sourceType)
        assertEquals("Swiggy", result.merchant)
    }

    @Test
    fun parsesSbiUpiDebitSms() {
        val sms = "Dear UPI user A/c X9104 debited by 180.00 on date 25Dec26 trf to CHAI POINT Refno 501234567890. If not u..."
        val result = parser.parseSms("AD-SBIUPI", sms, 1_700_000_000_000L)
        assertNotNull(result)
        assertEquals(18_000L, result!!.amountPaise)
        assertEquals(TransactionType.DEBIT, result.type)
        assertEquals("9104", result.accountLast4)
        assertEquals("501234567890", result.utrRef)
    }

    @Test
    fun parsesIciciUpiDebitSms() {
        val sms = "ICICI Bank Acct XX1122 debited for Rs 540.00 on 25-Dec-26; UBER INDIA credited. UPI:601234567890."
        val result = parser.parseSms("VK-ICICIT", sms, 1_700_000_000_000L)
        assertNotNull(result)
        assertEquals(54_000L, result!!.amountPaise)
        assertEquals(TransactionType.DEBIT, result.type)
        assertEquals("1122", result.accountLast4)
        assertEquals("601234567890", result.utrRef)
    }

    @Test
    fun parsesAxisUpiDebitSms() {
        val sms = "INR 1,299.00 debited from A/c no. XX7733 on 25-12-26. Info: UPI/P2M/701234567890/ZEPTO. Avl bal Rs 18420."
        val result = parser.parseSms("JX-AXISBK", sms, 1_700_000_000_000L)
        assertNotNull(result)
        assertEquals(129_900L, result!!.amountPaise)
        assertEquals(TransactionType.DEBIT, result.type)
        assertEquals("7733", result.accountLast4)
    }

    @Test
    fun parsesGpayPaidAndReceivedNotifications() {
        val paid = parser.parseNotification(
            packageName = "com.google.android.apps.nbu.paisa.user",
            title = "Google Pay",
            text = "You paid Blue Tokai Coffee ₹320.00",
            timestamp = 1_700_000_000_000L
        )
        assertNotNull(paid)
        assertEquals(32_000L, paid!!.amountPaise)
        assertEquals(TransactionType.DEBIT, paid.type)
        assertEquals("GPay", paid.sourceApp)
        assertEquals("Blue Tokai Coffee", paid.merchant)

        val received = parser.parseNotification(
            packageName = "com.google.android.apps.nbu.paisa.user",
            title = "Google Pay",
            text = "Rohan Sharma paid you ₹1,500",
            timestamp = 1_700_000_000_000L
        )
        assertNotNull(received)
        assertEquals(150_000L, received!!.amountPaise)
        assertEquals(TransactionType.CREDIT, received.type)
        assertEquals("Rohan Sharma", received.merchant)
    }

    @Test
    fun parsesPhonePeNotification() {
        val paid = parser.parseNotification(
            packageName = "com.phonepe.app",
            title = "PhonePe",
            text = "Paid ₹20 to Tea Stall via UPI Ref 881234567890",
            timestamp = 1_700_000_000_000L
        )
        assertNotNull(paid)
        assertEquals(2_000L, paid!!.amountPaise)
        assertEquals(TransactionType.DEBIT, paid.type)
        assertEquals("PhonePe", paid.sourceApp)
    }

    @Test
    fun ignoresOtpFailedPromoAndMandateMessages() {
        assertNull(parser.parseSms("VK-HDFCBK", "Your OTP is 482910 for Rs 500.00 txn. Do not share.", 1L))
        assertNull(parser.parseSms("AD-ICICIT", "Your UPI payment of Rs 299.00 has failed due to insufficient balance.", 1L))
        assertNull(parser.parseSms("VM-AXISBK", "Pre-approved loan offer of Rs 5,00,000! Apply now.", 1L))
        assertNull(parser.parseSms("JX-SBIUPI", "UPI Mandate created for Rs 199.00 autopay request.", 1L))
        assertNull(parser.parseSms("VM-HDFCBK", "Rahul has requested money Rs 500 on UPI.", 1L))
    }

    @Test
    fun ignoresUnsupportedNotificationPackages() {
        assertNull(
            parser.parseNotification(
                packageName = "com.example.randomgame",
                title = "You paid 500",
                text = "Rs 500 spent",
                timestamp = 1L
            )
        )
    }

    @Test
    fun ignoresWhatsAppMediaAndChatFalsePositives() {
        // The exact bug reported by user: friend sends 3 videos on WhatsApp
        assertNull(
            parser.parseNotification(
                packageName = "com.whatsapp",
                title = "Rohan",
                text = "Sent 3 videos",
                timestamp = 1_700_000_000_000L
            )
        )
        assertNull(
            parser.parseNotification(
                packageName = "com.whatsapp",
                title = "Priya",
                text = "Sent 5 photos",
                timestamp = 1_700_000_000_000L
            )
        )
        assertNull(
            parser.parseNotification(
                packageName = "com.whatsapp",
                title = "Mom",
                text = "Received 2 messages",
                timestamp = 1_700_000_000_000L
            )
        )
        // Regular chat message mentioning rupees must NOT trigger a payment popup
        assertNull(
            parser.parseNotification(
                packageName = "com.whatsapp",
                title = "Flatmates Group",
                text = "Bro I sent ₹500 for electricity bill yesterday",
                timestamp = 1_700_000_000_000L
            )
        )
        assertNull(
            parser.parseNotification(
                packageName = "com.whatsapp",
                title = "Rahul",
                text = "Paid 2 weeks ago bro",
                timestamp = 1_700_000_000_000L
            )
        )
    }

    @Test
    fun parsesGenuineWhatsAppPayNotifications() {
        val paid = parser.parseNotification(
            packageName = "com.whatsapp",
            title = "WhatsApp Pay",
            text = "You paid ₹250.00 to Chai Corner",
            timestamp = 1_700_000_000_000L
        )
        assertNotNull(paid)
        assertEquals(25_000L, paid!!.amountPaise)
        assertEquals(TransactionType.DEBIT, paid.type)

        val recv = parser.parseNotification(
            packageName = "com.whatsapp",
            title = "WhatsApp",
            text = "Rohan paid you ₹1,200 via WhatsApp Pay",
            timestamp = 1_700_000_000_000L
        )
        assertNotNull(recv)
        assertEquals(120_000L, recv!!.amountPaise)
        assertEquals(TransactionType.CREDIT, recv.type)
    }

    @Test
    fun ignoresCurrencyLessCountsAcrossAllAppsAndSms() {
        assertNull(
            parser.parseNotification(
                packageName = "com.phonepe.app",
                title = "PhonePe",
                text = "Sent 3 stickers in chat",
                timestamp = 1_700_000_000_000L
            )
        )
        assertNull(
            parser.parseNotification(
                packageName = "com.google.android.apps.nbu.paisa.user",
                title = "Google Pay",
                text = "Received 2 rewards from scratch card",
                timestamp = 1_700_000_000_000L
            )
        )
        assertNull(
            parser.parseSms(
                sender = "VM-HDFCBK",
                body = "You received 50 reward points credited to your account.",
                timestamp = 1_700_000_000_000L
            )
        )
    }

    @Test
    fun parsesBankAlertEmailAndRejectsPromoEmails() {
        val debit = parser.parseEmail(
            sender = "alerts@hdfcbank.net",
            subject = "Transaction alert on your HDFC Bank account",
            body = "Sent Rs.450.00 from HDFC Bank A/c XX4821 to ZOMATO on 28/12/26. UPI Ref 912345678901.",
            timestamp = 1_700_000_000_000L
        )
        assertNotNull(debit)
        assertEquals(45_000L, debit!!.amountPaise)
        assertEquals(TransactionType.DEBIT, debit.type)
        assertEquals(TransactionSource.EMAIL, debit.sourceType)
        assertEquals("912345678901", debit.utrRef)

        assertNull(
            parser.parseEmail(
                sender = "offers@hdfcbank.net",
                subject = "Pre-approved loan offer of Rs 5,00,000",
                body = "Apply now for instant cashback offer!",
                timestamp = 1_700_000_000_000L
            )
        )
    }

    @Test
    fun parsesIciciSavingsDebitAndCreditWithoutClippingMerchantOrGrabbingApp() {
        val debit = parser.parseSms(
            sender = "VM-ICICIB",
            body = "ICICI Bank Savings Account XX123 is debited for Rs 95.00 on 28-Dec-26 at 20:29:07 for payment to SHOP ROLLS from UPI App. UPI Ref. No.: 000000000001. Call 18002662 for dispute.",
            timestamp = 1_700_000_000_000L
        )
        assertNotNull(debit)
        assertEquals(9_500L, debit!!.amountPaise)
        assertEquals(TransactionType.DEBIT, debit.type)
        assertEquals("123", debit.accountLast4)
        assertEquals("Shop Rolls", debit.merchant)
        assertEquals("000000000001", debit.utrRef)

        val credit = parser.parseSms(
            sender = "VM-ICICIB",
            body = "ICICI Bank Savings Account XX123 is credited with Rs 235.00 on 26-Dec-26 at 16:16:14 for payment received from Gatik Example via UPI App. UPI Ref. No.: 000000000002.",
            timestamp = 1_700_000_000_000L
        )
        assertNotNull(credit)
        assertEquals(23_500L, credit!!.amountPaise)
        assertEquals(TransactionType.CREDIT, credit.type)
        assertEquals("123", credit.accountLast4)
        // Must NOT clip on "at" inside "Gatik" (previously returned "ik Example")
        assertEquals("Gatik Example", credit.merchant)
        assertEquals("000000000002", credit.utrRef)
    }

    @Test
    fun ignoresTelecomRechargePromoSms() {
        assertNull(
            parser.parseSms(
                sender = "JD-AIRTEL",
                body = "Paid advantage. Plans start at Rs 499 with unlimited 5G data and 28 days validity.",
                timestamp = 1_700_000_000_000L
            )
        )
    }
}
