package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DuesRepository
import com.example.data.Member
import com.example.data.PaymentConfig
import com.example.data.PaymentMethod
import com.example.data.PaymentRecord
import com.example.data.SupportedCurrency
import com.example.data.UiState
import com.example.data.currentBillingMonth
import com.example.data.formatBillingMonth
import com.example.data.formatCurrency
import com.example.data.formatTimestampShort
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

data class MemberPortalData(
    val member: Member,
    val config: PaymentConfig?,
    val payments: List<PaymentRecord>,
    val selectedMonth: String,
    val currentMonthPayment: PaymentRecord?,
)

class MemberViewModel(
    private val repository: DuesRepository,
    private val currentUserId: String,
    private val memberEmail: String,
    initialMember: Member,
) : ViewModel() {

    private val _selectedMonth = MutableStateFlow(currentBillingMonth())
    val selectedMonth: StateFlow<String> = _selectedMonth.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    val portalState: StateFlow<UiState<MemberPortalData>> = combine(
        repository.observeMemberByEmail(memberEmail),
        repository.observePaymentConfig(),
        repository.observeMemberPayments(memberEmail),
        _selectedMonth,
    ) { member, config, payments, month ->
        val resolvedMember = member ?: initialMember
        val monthPayment = payments.firstOrNull { it.billingMonth == month }
        UiState.Success(
            MemberPortalData(
                member = resolvedMember,
                config = config,
                payments = payments,
                selectedMonth = month,
                currentMonthPayment = monthPayment,
            )
        ) as UiState<MemberPortalData>
    }
        .catch { error ->
            val root = unwrapFirestoreThrowable(error) ?: throw error
            Log.w(TAG, "Error observing member portal", root)
            emit(UiState.Error(root.localizedMessage ?: "Failed to load your billing details."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    init {
        if (initialMember.linkedUid != currentUserId && initialMember.id.isNotBlank()) {
            viewModelScope.launch {
                repository.linkMemberUid(initialMember.id)
            }
        }
    }

    fun shiftMonth(delta: Int) {
        _selectedMonth.value = shiftBillingMonth(_selectedMonth.value, delta)
    }

    fun clearMessage() {
        _message.value = null
    }

    fun submitPaymentConfirmation(
        member: Member,
        config: PaymentConfig?,
        billingMonth: String,
        method: PaymentMethod,
        transactionRef: String,
        note: String,
        existingPayment: PaymentRecord?,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val currency = config?.currencyCode ?: SupportedCurrency.USD.code
            val amount = member.monthlyAmountCents.coerceAtLeast(100L)
            val result = repository.submitMemberPayment(
                member = member,
                billingMonth = billingMonth,
                amountCents = amount,
                currencyCode = currency,
                method = method,
                transactionRef = transactionRef,
                note = note,
                existingPayment = existingPayment,
            )
            _isSubmitting.value = false
            result.fold(
                onSuccess = {
                    _message.value = "Payment submitted for admin verification."
                    onDone()
                },
                onFailure = { error ->
                    _message.value = error.localizedMessage ?: "Could not submit payment."
                }
            )
        }
    }

    fun buildReceiptText(
        member: Member,
        config: PaymentConfig?,
        payment: PaymentRecord,
    ): String = buildString {
        appendLine("DUESLEDGER PAYMENT RECEIPT")
        appendLine("==========================")
        appendLine("Organization: ${config?.organizationName?.ifBlank { "DuesLedger" } ?: "DuesLedger"}")
        appendLine("Member: ${member.fullName} (${member.email})")
        if (!member.planLabel.isNullOrBlank()) {
            appendLine("Plan / Unit: ${member.planLabel}")
        }
        appendLine("Billing Cycle: ${formatBillingMonth(payment.billingMonth)}")
        appendLine("Amount: ${formatCurrency(payment.amountCents, payment.currencyCode)}")
        appendLine("Status: ${payment.parsedStatus().label}")
        appendLine("Method: ${payment.parsedMethod().label}")
        if (!payment.transactionRef.isNullOrBlank()) {
            appendLine("Reference: ${payment.transactionRef}")
        }
        appendLine("Recorded: ${formatTimestampShort(payment.paidAt ?: payment.updatedAt ?: payment.createdAt)}")
    }

    private companion object {
        const val TAG = "MemberVM"
    }
}
