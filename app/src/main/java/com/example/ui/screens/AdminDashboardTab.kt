package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.formatBillingMonth
import com.example.data.formatCurrency
import com.example.data.parseMajorAmountToCents
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.MemberInitialsAvatar
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.PaymentStatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.AdminDashboardData
import com.example.viewmodel.MemberMonthStatusRow
import java.util.Locale

private enum class StatusFilter(val label: String) {
    ALL("All"),
    PENDING("Pending"),
    UNPAID("Unpaid"),
    PAID("Paid"),
}

@Composable
fun AdminDashboardTab(
    data: AdminDashboardData,
    isBusy: Boolean,
    onShiftMonth: (Int) -> Unit,
    onNavigateToConfig: () -> Unit,
    onNavigateToMembers: () -> Unit,
    onRecordOrUpdatePayment: (
        row: MemberMonthStatusRow,
        amountCents: Long,
        status: PaymentStatus,
        method: PaymentMethod,
        ref: String,
        note: String,
        onDone: () -> Unit,
    ) -> Unit,
) {
    var statusFilter by remember { mutableStateOf(StatusFilter.ALL) }
    var activePaymentRow by remember { mutableStateOf<MemberMonthStatusRow?>(null) }

    val filteredRows = remember(data.memberRowsForMonth, statusFilter) {
        when (statusFilter) {
            StatusFilter.ALL -> data.memberRowsForMonth
            StatusFilter.PENDING -> data.memberRowsForMonth.filter {
                it.effectiveStatus == PaymentStatus.PENDING_VERIFICATION
            }
            StatusFilter.UNPAID -> data.memberRowsForMonth.filter {
                it.effectiveStatus == PaymentStatus.UNPAID
            }
            StatusFilter.PAID -> data.memberRowsForMonth.filter {
                it.effectiveStatus == PaymentStatus.PAID
            }
        }
    }

    val report = data.report

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Month Stepper
            item {
                MonthSelectorBar(
                    billingMonth = data.selectedMonth,
                    onPreviousMonth = { onShiftMonth(-1) },
                    onNextMonth = { onShiftMonth(1) },
                )
            }

            // Setup Account Callout if not configured yet
            if (data.config == null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f),
                                MaterialTheme.shapes.large
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccountBalance,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(28.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Configure Receiving Account",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Text(
                                    text = "Add your bank or UPI details so registered members know where to pay.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                            FilledTonalButton(
                                onClick = onNavigateToConfig,
                                modifier = Modifier.testTag("setup_account_cta_button")
                            ) {
                                Text("Set Up")
                            }
                        }
                    }
                }
            }

            // Hero Real-Time Treasury Summary Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(Color(0xFF0B3D2E), Color(0xFF145A44))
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
                                text = "LIVE COLLECTION STATUS",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFA7F3D0),
                            )
                            Surface(
                                color = Color(0x33FACC15),
                                shape = RoundedCornerShape(50),
                            ) {
                                Text(
                                    text = "${report.collectionRatePercent}% COLLECTED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFEF08A),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = formatCurrency(report.collectedTotalCents, report.currencyCode),
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                ),
                                color = Color.White,
                            )
                            Text(
                                text = "/ ${formatCurrency(report.expectedTotalCents, report.currencyCode)}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                ),
                                color = Color(0xFFA7F3D0),
                                modifier = Modifier.padding(bottom = 5.dp),
                            )
                        }

                        LinearProgressIndicator(
                            progress = { (report.collectionRatePercent / 100f).coerceIn(0f, 1f) },
                            color = Color(0xFFFACC15),
                            trackColor = Color(0x33FFFFFF),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50)),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            HeroKpiPill(
                                label = "Paid",
                                count = report.paidCount,
                                amount = formatCurrency(report.collectedTotalCents, report.currencyCode),
                                accent = Color(0xFF4ADE80),
                                modifier = Modifier.weight(1f),
                            )
                            HeroKpiPill(
                                label = "Pending",
                                count = report.pendingCount,
                                amount = formatCurrency(report.pendingTotalCents, report.currencyCode),
                                accent = Color(0xFFFBBF24),
                                modifier = Modifier.weight(1f),
                            )
                            HeroKpiPill(
                                label = "Unpaid",
                                count = report.unpaidCount,
                                amount = formatCurrency(report.unpaidTotalCents, report.currencyCode),
                                accent = Color(0xFFFCA5A5),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Pending Member Verification Spotlight
            if (data.pendingApprovals.isNotEmpty()) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Awaiting Verification (${data.pendingApprovals.size})",
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                }

                items(data.pendingApprovals, key = { "pending_${it.member.id}" }) { row ->
                    PendingApprovalCard(
                        row = row,
                        currencyCode = report.currencyCode,
                        isBusy = isBusy,
                        onApprove = {
                            onRecordOrUpdatePayment(
                                row,
                                row.expectedAmountCents,
                                PaymentStatus.PAID,
                                row.payment?.parsedMethod() ?: PaymentMethod.BANK_TRANSFER,
                                row.payment?.transactionRef.orEmpty(),
                                row.payment?.note.orEmpty(),
                                {}
                            )
                        },
                        onReject = {
                            onRecordOrUpdatePayment(
                                row,
                                row.expectedAmountCents,
                                PaymentStatus.UNPAID,
                                row.payment?.parsedMethod() ?: PaymentMethod.BANK_TRANSFER,
                                row.payment?.transactionRef.orEmpty(),
                                row.payment?.note.orEmpty(),
                                {}
                            )
                        },
                    )
                }
            }

            // Filter Chips Header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Real-Time Member Ledger",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(StatusFilter.entries) { filter ->
                            val count = when (filter) {
                                StatusFilter.ALL -> data.memberRowsForMonth.size
                                StatusFilter.PENDING -> report.pendingCount
                                StatusFilter.UNPAID -> report.unpaidCount
                                StatusFilter.PAID -> report.paidCount
                            }
                            FilterChip(
                                selected = statusFilter == filter,
                                onClick = { statusFilter = filter },
                                label = { Text("${filter.label} ($count)") },
                                modifier = Modifier.testTag("dashboard_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (data.members.isEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        EmptyLedgerCard(
                            title = "No registered members yet",
                            subtitle = "Register your first member to start tracking monthly collections in real time.",
                        )
                        Button(
                            onClick = onNavigateToMembers,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("dashboard_add_first_member_button")
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Go to Members to Register Users")
                        }
                    }
                }
            } else if (filteredRows.isEmpty()) {
                item {
                    EmptyLedgerCard(
                        title = "No members in this status",
                        subtitle = "No active members match the '${statusFilter.label}' filter for ${formatBillingMonth(data.selectedMonth)}.",
                    )
                }
            } else {
                items(filteredRows, key = { it.member.id }) { row ->
                    MemberLedgerRowCard(
                        row = row,
                        currencyCode = report.currencyCode,
                        onClick = { activePaymentRow = row },
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    activePaymentRow?.let { row ->
        RecordPaymentSheet(
            row = row,
            billingMonth = data.selectedMonth,
            currencyCode = report.currencyCode,
            isBusy = isBusy,
            onDismiss = { activePaymentRow = null },
            onSave = { amountCents, status, method, ref, note ->
                onRecordOrUpdatePayment(row, amountCents, status, method, ref, note) {
                    activePaymentRow = null
                }
            },
        )
    }
}

@Composable
private fun HeroKpiPill(
    label: String,
    count: Int,
    amount: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color(0x22FFFFFF),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "$label ($count)",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = amount,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PendingApprovalCard(
    row: MemberMonthStatusRow,
    currencyCode: String,
    isBusy: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.5.dp,
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f),
                MaterialTheme.shapes.large
            )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MemberInitialsAvatar(fullName = row.member.fullName)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.member.fullName,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "${row.payment?.parsedMethod()?.label ?: "Transfer"} • Ref: ${row.payment?.transactionRef?.ifBlank { "None" } ?: "None"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    row.payment?.note?.takeIf { it.isNotBlank() }?.let { note ->
                        Text(
                            text = "\"$note\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = formatCurrency(row.expectedAmountCents, currencyCode),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onReject,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("reject_payment_${row.member.id}")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Mark Unpaid")
                }
                Button(
                    onClick = onApprove,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("approve_payment_${row.member.id}")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Verify Paid")
                }
            }
        }
    }
}

@Composable
private fun MemberLedgerRowCard(
    row: MemberMonthStatusRow,
    currencyCode: String,
    onClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("ledger_row_${row.member.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MemberInitialsAvatar(fullName = row.member.fullName)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = row.member.fullName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        if (!row.member.planLabel.isNullOrBlank()) {
                            append(row.member.planLabel)
                            append(" • ")
                        }
                        append(row.member.email)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val pay = row.payment
                if (pay != null && !pay.transactionRef.isNullOrBlank()) {
                    Text(
                        text = "${pay.parsedMethod().label} • Ref ${pay.transactionRef}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = formatCurrency(row.expectedAmountCents, currencyCode),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                PaymentStatusPill(status = row.effectiveStatus)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RecordPaymentSheet(
    row: MemberMonthStatusRow,
    billingMonth: String,
    currencyCode: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Long, PaymentStatus, PaymentMethod, String, String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedStatus by remember {
        mutableStateOf(
            if (row.effectiveStatus == PaymentStatus.UNPAID) PaymentStatus.PAID else row.effectiveStatus
        )
    }
    var selectedMethod by remember {
        mutableStateOf(row.payment?.parsedMethod() ?: PaymentMethod.BANK_TRANSFER)
    }
    var amountInput by remember {
        mutableStateOf(
            String.format(Locale.US, "%.2f", row.expectedAmountCents / 100.0)
        )
    }
    var refInput by remember { mutableStateOf(row.payment?.transactionRef.orEmpty()) }
    var noteInput by remember { mutableStateOf(row.payment?.note.orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = row.member.fullName,
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = "${formatBillingMonth(billingMonth)} • ${row.member.email}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text("Payment Status", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaymentStatus.entries.forEach { st ->
                    FilterChip(
                        selected = selectedStatus == st,
                        onClick = { selectedStatus = st },
                        label = { Text(st.label) },
                    )
                }
            }

            OutlinedTextField(
                value = amountInput,
                onValueChange = { amountInput = it; validationError = null },
                label = { Text("Amount ($currencyCode)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("record_payment_amount_input"),
            )

            Text("Payment Method", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PaymentMethod.entries.forEach { m ->
                    FilterChip(
                        selected = selectedMethod == m,
                        onClick = { selectedMethod = m },
                        label = { Text(m.label) },
                    )
                }
            }

            OutlinedTextField(
                value = refInput,
                onValueChange = { if (it.length <= 120) refInput = it },
                label = { Text("Transaction Reference / Receipt # (Optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = noteInput,
                onValueChange = { if (it.length <= 300) noteInput = it },
                label = { Text("Admin Note (Optional)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            if (validationError != null) {
                Text(
                    text = validationError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Button(
                onClick = {
                    val cents = parseMajorAmountToCents(amountInput)
                    if (cents == null) {
                        validationError = "Enter a valid amount of at least 1.00."
                    } else {
                        onSave(cents, selectedStatus, selectedMethod, refInput, noteInput)
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_payment_status_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save Payment Status")
                }
            }
        }
    }
}
