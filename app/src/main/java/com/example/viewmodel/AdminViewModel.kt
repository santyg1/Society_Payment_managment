package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DuesRepository
import com.example.data.Member
import com.example.data.MemberStatus
import com.example.data.PaymentConfig
import com.example.data.PaymentMethod
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.SupportedCurrency
import com.example.data.UiState
import com.example.data.currentBillingMonth
import com.example.data.formatBillingMonth
import com.example.data.formatCurrency
import com.example.data.recentBillingMonths
import com.example.data.shiftBillingMonth
import com.example.data.unwrapFirestoreThrowable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MemberMonthStatusRow(
    val member: Member,
    val payment: PaymentRecord?,
    val effectiveStatus: PaymentStatus,
    val expectedAmountCents: Long,
)

data class MonthlyTrendPoint(
    val billingMonth: String,
    val shortLabel: String,
    val collectedCents: Long,
    val expectedCents: Long,
)

data class MethodBreakdownItem(
    val method: PaymentMethod,
    val count: Int,
    val totalCents: Long,
)

data class FinancialReportData(
    val selectedMonth: String,
    val currencyCode: String,
    val expectedTotalCents: Long,
    val collectedTotalCents: Long,
    val pendingTotalCents: Long,
    val unpaidTotalCents: Long,
    val paidCount: Int,
    val pendingCount: Int,
    val unpaidCount: Int,
    val activeMemberCount: Int,
    val totalMemberCount: Int,
    val collectionRatePercent: Int,
    val sixMonthTrend: List<MonthlyTrendPoint>,
    val methodBreakdown: List<MethodBreakdownItem>,
)

data class AdminDashboardData(
    val config: PaymentConfig?,
    val members: List<Member>,
    val payments: List<PaymentRecord>,
    val selectedMonth: String,
    val memberRowsForMonth: List<MemberMonthStatusRow>,
    val pendingApprovals: List<MemberMonthStatusRow>,
    val report: FinancialReportData,
)

class AdminViewModel(
    private val repository: DuesRepository,
    @Suppress("unused") private val adminUid: String,
) : ViewModel() {

    private val _selectedMonth = MutableStateFlow(currentBillingMonth())
    val selectedMonth: StateFlow<String> = _selectedMonth.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    val dashboardState: StateFlow<UiState<AdminDashboardData>> = combine(
        repository.observePaymentConfig(),
        repository.observeAllMembers(),
        repository.observeAllPayments(),
        _selectedMonth,
    ) { config, members, payments, month ->
        val currency = config?.currencyCode ?: SupportedCurrency.USD.code
        val activeMembers = members.filter { it.parsedStatus() == MemberStatus.ACTIVE }
        val paymentsForMonth = payments.filter { it.billingMonth == month }
        val paymentByMember = paymentsForMonth.associateBy { it.memberId }

        val rows = activeMembers.map { member ->
            val payment = paymentByMember[member.id]
            val status = payment?.parsedStatus() ?: PaymentStatus.UNPAID
            MemberMonthStatusRow(
                member = member,
                payment = payment,
                effectiveStatus = status,
                expectedAmountCents = payment?.amountCents ?: member.monthlyAmountCents,
            )
        }.sortedWith(
            compareBy<MemberMonthStatusRow> {
                when (it.effectiveStatus) {
                    PaymentStatus.PENDING_VERIFICATION -> 0
                    PaymentStatus.UNPAID -> 1
                    PaymentStatus.PAID -> 2
                }
            }.thenBy { it.member.fullName.lowercase() }
        )

        val pendingApprovals = rows.filter { it.effectiveStatus == PaymentStatus.PENDING_VERIFICATION }

        val expectedTotal = rows.sumOf { it.expectedAmountCents }
        val collectedTotal = rows
            .filter { it.effectiveStatus == PaymentStatus.PAID }
            .sumOf { it.payment?.amountCents ?: it.expectedAmountCents }
        val pendingTotal = rows
            .filter { it.effectiveStatus == PaymentStatus.PENDING_VERIFICATION }
            .sumOf { it.payment?.amountCents ?: it.expectedAmountCents }
        val unpaidTotal = (expectedTotal - collectedTotal - pendingTotal).coerceAtLeast(0L)

        val paidCount = rows.count { it.effectiveStatus == PaymentStatus.PAID }
        val pendingCount = pendingApprovals.size
        val unpaidCount = rows.count { it.effectiveStatus == PaymentStatus.UNPAID }
        val rate = if (expectedTotal > 0L) {
            ((collectedTotal * 100L) / expectedTotal).toInt().coerceIn(0, 100)
        } else {
            0
        }

        val activeBaselineExpected = activeMembers.sumOf { it.monthlyAmountCents }
        val trend = recentBillingMonths(month, count = 6).map { m ->
            val mPayments = payments.filter { it.billingMonth == m }
            val mCollected = mPayments
                .filter { it.parsedStatus() == PaymentStatus.PAID }
                .sumOf { it.amountCents }
            MonthlyTrendPoint(
                billingMonth = m,
                shortLabel = formatBillingMonth(m, short = true),
                collectedCents = mCollected,
                expectedCents = maxOf(activeBaselineExpected, mCollected),
            )
        }

        val paidForMonth = paymentsForMonth.filter { it.parsedStatus() == PaymentStatus.PAID }
        val methodBreakdown = PaymentMethod.entries.mapNotNull { method ->
            val matching = paidForMonth.filter { it.parsedMethod() == method }
            if (matching.isEmpty()) null
            else MethodBreakdownItem(
                method = method,
                count = matching.size,
                totalCents = matching.sumOf { it.amountCents },
            )
        }.sortedByDescending { it.totalCents }

        val report = FinancialReportData(
            selectedMonth = month,
            currencyCode = currency,
            expectedTotalCents = expectedTotal,
            collectedTotalCents = collectedTotal,
            pendingTotalCents = pendingTotal,
            unpaidTotalCents = unpaidTotal,
            paidCount = paidCount,
            pendingCount = pendingCount,
            unpaidCount = unpaidCount,
            activeMemberCount = activeMembers.size,
            totalMemberCount = members.size,
            collectionRatePercent = rate,
            sixMonthTrend = trend,
            methodBreakdown = methodBreakdown,
        )

        UiState.Success(
            AdminDashboardData(
                config = config,
                members = members,
                payments = payments,
                selectedMonth = month,
                memberRowsForMonth = rows,
                pendingApprovals = pendingApprovals,
                report = report,
            )
        ) as UiState<AdminDashboardData>
    }
        .catch { error ->
            val root = unwrapFirestoreThrowable(error) ?: throw error
            Log.w(TAG, "Error observing admin dashboard", root)
            emit(UiState.Error(root.localizedMessage ?: "Failed to load admin ledger."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    fun shiftMonth(delta: Int) {
        _selectedMonth.value = shiftBillingMonth(_selectedMonth.value, delta)
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun saveConfiguration(
        organizationName: String,
        accountHolderName: String,
        bankName: String,
        accountNumber: String,
        routingCode: String,
        upiId: String,
        paymentInstructions: String,
        currencyCode: String,
        defaultMonthlyAmountCents: Long,
        dueDayOfMonth: Long,
        isExisting: Boolean,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.savePaymentConfig(
                organizationName = organizationName,
                accountHolderName = accountHolderName,
                bankName = bankName,
                accountNumber = accountNumber,
                routingCode = routingCode,
                upiId = upiId,
                paymentInstructions = paymentInstructions,
                currencyCode = currencyCode,
                defaultMonthlyAmountCents = defaultMonthlyAmountCents,
                dueDayOfMonth = dueDayOfMonth,
                isExisting = isExisting,
            )
            _isBusy.value = false
            _snackbarMessage.value = result.fold(
                onSuccess = { "Account configuration saved and synced in real time." },
                onFailure = { it.localizedMessage ?: "Failed to save configuration." }
            )
        }
    }

    fun addMember(
        fullName: String,
        email: String,
        phone: String,
        planLabel: String,
        monthlyAmountCents: Long,
        status: MemberStatus,
        notes: String,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addMember(
                fullName = fullName,
                email = email,
                phone = phone,
                planLabel = planLabel,
                monthlyAmountCents = monthlyAmountCents,
                status = status,
                notes = notes,
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarMessage.value = "$fullName added to registered members."
                    onSuccess()
                },
                onFailure = {
                    _snackbarMessage.value = it.localizedMessage ?: "Failed to add member."
                }
            )
        }
    }

    fun updateMember(
        memberId: String,
        fullName: String,
        phone: String,
        planLabel: String,
        monthlyAmountCents: Long,
        status: MemberStatus,
        notes: String,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateMember(
                memberId = memberId,
                fullName = fullName,
                phone = phone,
                planLabel = planLabel,
                monthlyAmountCents = monthlyAmountCents,
                status = status,
                notes = notes,
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarMessage.value = "$fullName updated."
                    onSuccess()
                },
                onFailure = {
                    _snackbarMessage.value = it.localizedMessage ?: "Failed to update member."
                }
            )
        }
    }

    fun deleteMember(member: Member, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteMember(member.id)
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarMessage.value = "${member.fullName} removed from registry."
                    onSuccess()
                },
                onFailure = {
                    _snackbarMessage.value = it.localizedMessage ?: "Failed to delete member."
                }
            )
        }
    }

    fun recordOrUpdatePayment(
        member: Member,
        billingMonth: String,
        amountCents: Long,
        currencyCode: String,
        status: PaymentStatus,
        method: PaymentMethod,
        transactionRef: String,
        note: String,
        existingPayment: PaymentRecord?,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.adminRecordOrUpdatePayment(
                member = member,
                billingMonth = billingMonth,
                amountCents = amountCents,
                currencyCode = currencyCode,
                status = status,
                method = method,
                transactionRef = transactionRef,
                note = note,
                existingPayment = existingPayment,
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarMessage.value = when (status) {
                        PaymentStatus.PAID -> "${member.fullName} marked Paid for ${formatBillingMonth(billingMonth)}."
                        PaymentStatus.PENDING_VERIFICATION -> "${member.fullName} set to Pending Review."
                        PaymentStatus.UNPAID -> "${member.fullName} marked Unpaid."
                    }
                    onSuccess()
                },
                onFailure = {
                    _snackbarMessage.value = it.localizedMessage ?: "Failed to update payment status."
                }
            )
        }
    }

    fun buildFinancialReportText(data: AdminDashboardData): String {
        val r = data.report
        val org = data.config?.organizationName?.ifBlank { "DuesLedger" } ?: "DuesLedger"
        return buildString {
            appendLine("$org — Financial Collection Report")
            appendLine("Billing Month: ${formatBillingMonth(r.selectedMonth)}")
            appendLine("============================================")
            appendLine("Expected Monthly Total: ${formatCurrency(r.expectedTotalCents, r.currencyCode)}")
            appendLine("Collected (Verified):   ${formatCurrency(r.collectedTotalCents, r.currencyCode)}")
            appendLine("Pending Verification:   ${formatCurrency(r.pendingTotalCents, r.currencyCode)}")
            appendLine("Outstanding (Unpaid):   ${formatCurrency(r.unpaidTotalCents, r.currencyCode)}")
            appendLine("Collection Rate:        ${r.collectionRatePercent}%")
            appendLine("Members: ${r.paidCount} Paid / ${r.pendingCount} Pending / ${r.unpaidCount} Unpaid (${r.activeMemberCount} active)")
            if (r.methodBreakdown.isNotEmpty()) {
                appendLine()
                appendLine("Collection by Method:")
                r.methodBreakdown.forEach { item ->
                    appendLine("  - ${item.method.label}: ${formatCurrency(item.totalCents, r.currencyCode)} (${item.count})")
                }
            }
            val unpaidRows = data.memberRowsForMonth.filter { it.effectiveStatus != PaymentStatus.PAID }
            if (unpaidRows.isNotEmpty()) {
                appendLine()
                appendLine("Outstanding / Pending Members:")
                unpaidRows.forEach { row ->
                    appendLine("  - ${row.member.fullName} (${row.member.email}): ${formatCurrency(row.expectedAmountCents, r.currencyCode)} [${row.effectiveStatus.label}]")
                }
            }
        }
    }

    private companion object {
        const val TAG = "AdminVM"
    }
}
