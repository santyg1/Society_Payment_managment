package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.PaymentMethod
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.SupportedCurrency
import com.example.data.UiState
import com.example.data.formatBillingMonth
import com.example.data.formatCurrency
import com.example.data.formatTimestampShort
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.PaymentStatusPill
import com.example.ui.components.ReceivingAccountCard
import com.example.ui.components.sharePlainText
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.MemberPortalData
import com.example.viewmodel.MemberViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MemberPortalScreen(
    viewModel: MemberViewModel,
    onSignOut: () -> Unit,
) {
    val portalState by viewModel.portalState.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var showSubmitSheet by remember { mutableStateOf(false) }

    LaunchedEffect(message) {
        val current = message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(current)
        viewModel.clearMessage()
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            val orgName = (portalState as? UiState.Success<MemberPortalData>)
                ?.data?.config?.organizationName?.ifBlank { "DuesLedger" } ?: "DuesLedger"
            val memberName = (portalState as? UiState.Success<MemberPortalData>)
                ?.data?.member?.fullName ?: "Member Portal"
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Column {
                        Text(
                            text = orgName,
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = memberName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("member_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sign out",
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            when (val state = portalState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                is UiState.Error -> {
                    Column(
                        modifier = Modifier
                            .padding(24.dp)
                            .widthIn(max = 520.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Unable to load billing",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                is UiState.Success -> {
                    val data = state.data
                    val currency = data.config?.currencyCode ?: SupportedCurrency.USD.code
                    val currentPayment = data.currentMonthPayment
                    val currentStatus = currentPayment?.parsedStatus() ?: PaymentStatus.UNPAID

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 640.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item {
                            MonthSelectorBar(
                                billingMonth = data.selectedMonth,
                                onPreviousMonth = { viewModel.shiftMonth(-1) },
                                onNextMonth = { viewModel.shiftMonth(1) },
                            )
                        }

                        // Hero Monthly Dues Card
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        brush = Brush.linearGradient(
                                            colors = listOf(
                                                Color(0xFF0B3D2E),
                                                Color(0xFF145A44),
                                            )
                                        ),
                                        shape = RoundedCornerShape(24.dp),
                                    )
                                    .padding(22.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "MONTHLY DUES",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFA7F3D0),
                                        )
                                        PaymentStatusPill(status = currentStatus)
                                    }

                                    Text(
                                        text = formatCurrency(
                                            currentPayment?.amountCents ?: data.member.monthlyAmountCents,
                                            currency
                                        ),
                                        style = MaterialTheme.typography.displaySmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                        ),
                                        color = Color.White,
                                    )

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (!data.member.planLabel.isNullOrBlank()) {
                                            Text(
                                                text = data.member.planLabel,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFFFEF3C7),
                                            )
                                            Text("•", color = Color(0x88FFFFFF))
                                        }
                                        val dueDay = data.config?.dueDayOfMonth ?: 5L
                                        Text(
                                            text = "Due day $dueDay • ${formatBillingMonth(data.selectedMonth)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFD1FAE5),
                                        )
                                    }

                                    if (currentStatus == PaymentStatus.PAID && currentPayment != null) {
                                        OutlinedButton(
                                            onClick = {
                                                val receipt = viewModel.buildReceiptText(
                                                    data.member,
                                                    data.config,
                                                    currentPayment
                                                )
                                                sharePlainText(
                                                    context,
                                                    "Payment Receipt — ${formatBillingMonth(currentPayment.billingMonth)}",
                                                    receipt
                                                )
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                contentColor = Color.White,
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("member_share_receipt_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Share,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Share Verified Receipt")
                                        }
                                    } else {
                                        Button(
                                            onClick = { showSubmitSheet = true },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color(0xFFEAB308),
                                                contentColor = Color(0xFF1F1600),
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp)
                                                .testTag("member_submit_payment_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Payments,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (currentStatus == PaymentStatus.PENDING_VERIFICATION) {
                                                    "Update Payment Reference"
                                                } else {
                                                    "I've Paid — Submit Confirmation"
                                                },
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Receiving Account Details configured by Admin
                        if (data.config != null) {
                            item {
                                ReceivingAccountCard(
                                    config = data.config,
                                    dueAmountCents = data.member.monthlyAmountCents,
                                    billingMonthLabel = formatBillingMonth(data.selectedMonth),
                                    showUpiPayAction = currentStatus != PaymentStatus.PAID,
                                )
                            }
                        } else {
                            item {
                                EmptyLedgerCard(
                                    title = "Receiving account not configured yet",
                                    subtitle = "Your administrator hasn't published the receiving bank or UPI account details yet.",
                                )
                            }
                        }

                        // Payment History Section
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "Your Payment History",
                                    style = MaterialTheme.typography.titleLarge,
                                )
                            }
                        }

                        if (data.payments.isEmpty()) {
                            item {
                                EmptyLedgerCard(
                                    title = "No payment submissions yet",
                                    subtitle = "Once you transfer your monthly dues and submit a confirmation, it appears here in real time.",
                                )
                            }
                        } else {
                            items(data.payments, key = { it.id }) { payment ->
                                MemberPaymentHistoryCard(
                                    payment = payment,
                                    onShareReceipt = {
                                        val receipt = viewModel.buildReceiptText(
                                            data.member,
                                            data.config,
                                            payment
                                        )
                                        sharePlainText(
                                            context,
                                            "Payment Receipt — ${formatBillingMonth(payment.billingMonth)}",
                                            receipt
                                        )
                                    }
                                )
                            }
                        }

                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }

                    if (showSubmitSheet) {
                        SubmitMemberPaymentSheet(
                            billingMonth = data.selectedMonth,
                            amountFormatted = formatCurrency(data.member.monthlyAmountCents, currency),
                            existingPayment = currentPayment,
                            isSubmitting = isSubmitting,
                            onDismiss = { showSubmitSheet = false },
                            onSubmit = { method, ref, note ->
                                viewModel.submitPaymentConfirmation(
                                    member = data.member,
                                    config = data.config,
                                    billingMonth = data.selectedMonth,
                                    method = method,
                                    transactionRef = ref,
                                    note = note,
                                    existingPayment = currentPayment,
                                    onDone = { showSubmitSheet = false }
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MemberPaymentHistoryCard(
    payment: PaymentRecord,
    onShareReceipt: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = formatBillingMonth(payment.billingMonth),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    PaymentStatusPill(status = payment.parsedStatus())
                }
                Text(
                    text = "${payment.parsedMethod().label} • ${formatTimestampShort(payment.paidAt ?: payment.updatedAt ?: payment.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!payment.transactionRef.isNullOrBlank()) {
                    Text(
                        text = "Ref: ${payment.transactionRef}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatCurrency(payment.amountCents, payment.currencyCode),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(onClick = onShareReceipt) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "Share payment receipt",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SubmitMemberPaymentSheet(
    billingMonth: String,
    amountFormatted: String,
    existingPayment: PaymentRecord?,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (PaymentMethod, String, String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedMethod by remember {
        mutableStateOf(existingPayment?.parsedMethod() ?: PaymentMethod.BANK_TRANSFER)
    }
    var transactionRef by remember { mutableStateOf(existingPayment?.transactionRef.orEmpty()) }
    var note by remember { mutableStateOf(existingPayment?.note.orEmpty()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Confirm ${formatBillingMonth(billingMonth)} Payment",
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = "Amount: $amountFormatted • Your administrator will verify and mark this paid in real time.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text(
                text = "Payment Method",
                style = MaterialTheme.typography.labelLarge,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PaymentMethod.entries.forEach { method ->
                    FilterChip(
                        selected = selectedMethod == method,
                        onClick = { selectedMethod = method },
                        label = { Text(method.label) },
                    )
                }
            }

            OutlinedTextField(
                value = transactionRef,
                onValueChange = { if (it.length <= 120) transactionRef = it },
                label = { Text("Transaction Reference / UTR (Optional)") },
                placeholder = { Text("e.g., UTR992817263 or Bank Ref #") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("member_payment_ref_input"),
            )

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 300) note = it },
                label = { Text("Note for Administrator (Optional)") },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("member_payment_note_input"),
            )

            Button(
                onClick = { onSubmit(selectedMethod, transactionRef, note) },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_submit_payment_button"),
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Submit for Verification")
                }
            }
        }
    }
}
