package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Currency
import java.util.Locale

const val BOOTSTRAPPED_ADMIN_EMAIL = "santosh.shrivastava@gmail.com"
const val CONFIG_DOC_ID = "main"

enum class MemberStatus(val label: String) {
    ACTIVE("Active"),
    PAUSED("Paused");

    companion object {
        fun fromRaw(raw: String?): MemberStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class PaymentStatus(val label: String) {
    PAID("Paid"),
    PENDING_VERIFICATION("Pending Review"),
    UNPAID("Unpaid");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: UNPAID
    }
}

enum class PaymentMethod(val label: String) {
    BANK_TRANSFER("Bank Transfer"),
    UPI("UPI"),
    CASH("Cash"),
    CARD("Card"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: BANK_TRANSFER
    }
}

enum class SupportedCurrency(val code: String, val symbol: String, val displayName: String) {
    USD("USD", "$", "USD ($)"),
    INR("INR", "₹", "INR (₹)"),
    EUR("EUR", "€", "EUR (€)"),
    GBP("GBP", "£", "GBP (£)"),
    CAD("CAD", "CA$", "CAD (CA$)"),
    AUD("AUD", "A$", "AUD (A$)");

    companion object {
        fun fromCode(code: String?): SupportedCurrency =
            entries.firstOrNull { it.code == code } ?: USD
    }
}

@Keep
@IgnoreExtraProperties
data class PaymentConfig(
    @DocumentId val id: String = "",
    val organizationName: String = "",
    val accountHolderName: String = "",
    val bankName: String = "",
    val accountNumber: String = "",
    val routingCode: String? = null,
    val upiId: String? = null,
    val paymentInstructions: String? = null,
    val currencyCode: String = SupportedCurrency.USD.code,
    val defaultMonthlyAmountCents: Long = 5000L,
    val dueDayOfMonth: Long = 5L,
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Member(
    @DocumentId val id: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String? = null,
    val planLabel: String? = null,
    val monthlyAmountCents: Long = 5000L,
    val status: String = MemberStatus.ACTIVE.name,
    val notes: String? = null,
    val linkedUid: String? = null,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedStatus(): MemberStatus = MemberStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val memberEmail: String = "",
    val billingMonth: String = "",
    val amountCents: Long = 0L,
    val currencyCode: String = SupportedCurrency.USD.code,
    val status: String = PaymentStatus.PENDING_VERIFICATION.name,
    val paymentMethod: String = PaymentMethod.BANK_TRANSFER.name,
    val transactionRef: String? = null,
    val note: String? = null,
    val submittedByUid: String = "",
    val verifiedByUid: String? = null,
    @ServerTimestamp val paidAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedStatus(): PaymentStatus = PaymentStatus.fromRaw(status)
    fun parsedMethod(): PaymentMethod = PaymentMethod.fromRaw(paymentMethod)
}

fun normalizeEmail(email: String): String = email.trim().lowercase(Locale.ROOT)

fun emailKey(email: String): String =
    normalizeEmail(email).replace(Regex("[^a-z0-9]"), "_")

fun paymentDocId(memberId: String, billingMonth: String): String =
    "${memberId}_${billingMonth.replace('-', '_')}"

fun currentBillingMonth(): String {
    val cal = Calendar.getInstance()
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH) + 1
    return String.format(Locale.ROOT, "%04d-%02d", year, month)
}

fun shiftBillingMonth(billingMonth: String, deltaMonths: Int): String {
    val parts = billingMonth.split("-")
    val year = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
    val month = parts.getOrNull(1)?.toIntOrNull() ?: (Calendar.getInstance().get(Calendar.MONTH) + 1)
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, deltaMonths)
    }
    return String.format(
        Locale.ROOT,
        "%04d-%02d",
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1
    )
}

fun recentBillingMonths(anchorMonth: String, count: Int = 6): List<String> =
    (count - 1 downTo 0).map { offset -> shiftBillingMonth(anchorMonth, -offset) }

fun formatBillingMonth(billingMonth: String, short: Boolean = false): String {
    val parts = billingMonth.split("-")
    val year = parts.getOrNull(0)?.toIntOrNull() ?: return billingMonth
    val month = parts.getOrNull(1)?.toIntOrNull() ?: return billingMonth
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val pattern = if (short) "MMM" else "MMMM yyyy"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(cal.time)
}

fun formatCurrency(amountCents: Long, currencyCode: String): String {
    val major = amountCents / 100.0
    val supported = SupportedCurrency.fromCode(currencyCode)
    return try {
        val formatter = NumberFormat.getCurrencyInstance(Locale.getDefault())
        formatter.currency = Currency.getInstance(supported.code)
        formatter.maximumFractionDigits = if (amountCents % 100L == 0L) 0 else 2
        formatter.format(major)
    } catch (_: Exception) {
        if (amountCents % 100L == 0L) {
            "${supported.symbol}${amountCents / 100L}"
        } else {
            String.format(Locale.getDefault(), "%s%.2f", supported.symbol, major)
        }
    }
}

fun parseMajorAmountToCents(raw: String): Long? {
    val cleaned = raw.trim().replace(",", "")
    val value = cleaned.toDoubleOrNull() ?: return null
    if (value < 1.0 || value > 1_000_000.0) return null
    return Math.round(value * 100.0)
}

fun formatTimestampShort(timestamp: Timestamp?): String {
    val date = (timestamp ?: Timestamp.now()).toDate()
    return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(date)
}
