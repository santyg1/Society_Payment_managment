package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Member
import com.example.data.MemberStatus
import com.example.data.PaymentRecord
import com.example.data.SupportedCurrency
import com.example.data.formatBillingMonth
import com.example.data.formatCurrency
import com.example.data.parseMajorAmountToCents
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.MemberInitialsAvatar
import com.example.ui.components.MemberStatusPill
import com.example.ui.components.PaymentStatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.AdminDashboardData
import java.util.Locale

private enum class MemberFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    PAUSED("Paused"),
}

@Composable
fun AdminMembersTab(
    data: AdminDashboardData,
    isBusy: Boolean,
    onAddMember: (
        fullName: String,
        email: String,
        phone: String,
        planLabel: String,
        monthlyAmountCents: Long,
        status: MemberStatus,
        notes: String,
        onDone: () -> Unit,
    ) -> Unit,
    onUpdateMember: (
        memberId: String,
        fullName: String,
        phone: String,
        planLabel: String,
        monthlyAmountCents: Long,
        status: MemberStatus,
        notes: String,
        onDone: () -> Unit,
    ) -> Unit,
    onDeleteMember: (Member, onDone: () -> Unit) -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(MemberFilter.ALL) }
    var showAddSheet by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<Member?>(null) }
    var viewingMember by remember { mutableStateOf<Member?>(null) }
    var deletingMember by remember { mutableStateOf<Member?>(null) }

    val currency = data.config?.currencyCode ?: SupportedCurrency.USD.code
    val defaultAmountCents = data.config?.defaultMonthlyAmountCents ?: 5000L

    val filteredMembers = remember(data.members, searchQuery, filter) {
        data.members.filter { member ->
            val matchesFilter = when (filter) {
                MemberFilter.ALL -> true
                MemberFilter.ACTIVE -> member.parsedStatus() == MemberStatus.ACTIVE
                MemberFilter.PAUSED -> member.parsedStatus() == MemberStatus.PAUSED
            }
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                member.fullName.lowercase().contains(q) ||
                member.email.lowercase().contains(q) ||
                (member.planLabel?.lowercase()?.contains(q) == true)
            matchesFilter && matchesQuery
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search name, email, or plan…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("members_search_input"),
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MemberFilter.entries.forEach { itemFilter ->
                        val count = when (itemFilter) {
                            MemberFilter.ALL -> data.members.size
                            MemberFilter.ACTIVE -> data.members.count { it.parsedStatus() == MemberStatus.ACTIVE }
                            MemberFilter.PAUSED -> data.members.count { it.parsedStatus() == MemberStatus.PAUSED }
                        }
                        FilterChip(
                            selected = filter == itemFilter,
                            onClick = { filter = itemFilter },
                            label = { Text("${itemFilter.label} ($count)") },
                        )
                    }
                }
            }

            if (filteredMembers.isEmpty()) {
                item {
                    EmptyLedgerCard(
                        title = if (data.members.isEmpty()) "No registered members yet" else "No matching members",
                        subtitle = if (data.members.isEmpty()) {
                            "Tap 'Add Member' below to register users by their Google email so they can access monthly payments."
                        } else {
                            "Try adjusting your search query or status filter."
                        },
                    )
                }
            } else {
                items(filteredMembers, key = { it.id }) { member ->
                    MemberRegistryCard(
                        member = member,
                        currencyCode = currency,
                        onClick = { viewingMember = member },
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showAddSheet = true },
            icon = { Icon(Icons.Filled.PersonAdd, contentDescription = null) },
            text = { Text("Add Member") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_member_fab"),
        )
    }

    if (showAddSheet) {
        MemberFormSheet(
            existingMember = null,
            defaultAmountCents = defaultAmountCents,
            currencyCode = currency,
            isBusy = isBusy,
            onDismiss = { showAddSheet = false },
            onSubmit = { name, email, phone, plan, amountCents, status, notes ->
                onAddMember(name, email, phone, plan, amountCents, status, notes) {
                    showAddSheet = false
                }
            },
        )
    }

    editingMember?.let { target ->
        MemberFormSheet(
            existingMember = target,
            defaultAmountCents = target.monthlyAmountCents,
            currencyCode = currency,
            isBusy = isBusy,
            onDismiss = { editingMember = null },
            onSubmit = { name, _, phone, plan, amountCents, status, notes ->
                onUpdateMember(target.id, name, phone, plan, amountCents, status, notes) {
                    editingMember = null
                }
            },
        )
    }

    viewingMember?.let { target ->
        val memberPayments = remember(data.payments, target.id) {
            data.payments.filter { it.memberId == target.id }
        }
        MemberDetailSheet(
            member = target,
            payments = memberPayments,
            currencyCode = currency,
            onDismiss = { viewingMember = null },
            onEdit = {
                viewingMember = null
                editingMember = target
            },
            onDelete = {
                viewingMember = null
                deletingMember = target
            },
        )
    }

    deletingMember?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingMember = null },
            title = { Text("Remove ${target.fullName}?") },
            text = {
                Text(
                    "Removing ${target.email} immediately revokes their members-only access to account details and payment submissions. Existing historical payment records remain intact for financial reporting."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMember(target) { deletingMember = null }
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("confirm_delete_member_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingMember = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun MemberRegistryCard(
    member: Member,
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
            .testTag("member_card_${member.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MemberInitialsAvatar(fullName = member.fullName)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = member.fullName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = member.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!member.planLabel.isNullOrBlank()) {
                    Text(
                        text = member.planLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "${formatCurrency(member.monthlyAmountCents, currencyCode)}/mo",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                MemberStatusPill(status = member.parsedStatus())
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MemberDetailSheet(
    member: Member,
    payments: List<PaymentRecord>,
    currencyCode: String,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MemberInitialsAvatar(fullName = member.fullName)
                Column(modifier = Modifier.weight(1f)) {
                    Text(member.fullName, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = member.email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MemberStatusPill(status = member.parsedStatus())
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Monthly Due: ${formatCurrency(member.monthlyAmountCents, currencyCode)}",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    if (!member.planLabel.isNullOrBlank()) {
                        Text(
                            text = "Plan / Unit: ${member.planLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!member.phone.isNullOrBlank()) {
                        Text(
                            text = "Phone: ${member.phone}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!member.notes.isNullOrBlank()) {
                        Text(
                            text = "Notes: ${member.notes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("edit_member_button")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Edit Member")
                }
                OutlinedButton(
                    onClick = onDelete,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("delete_member_button")
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "Payment History (${payments.size})",
                style = MaterialTheme.typography.titleMedium,
            )

            if (payments.isEmpty()) {
                Text(
                    text = "No payments recorded yet for this member.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                payments.take(12).forEach { payment ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = formatBillingMonth(payment.billingMonth),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = payment.parsedMethod().label +
                                    if (!payment.transactionRef.isNullOrBlank()) " • ${payment.transactionRef}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = formatCurrency(payment.amountCents, payment.currencyCode),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                            PaymentStatusPill(status = payment.parsedStatus())
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MemberFormSheet(
    existingMember: Member?,
    defaultAmountCents: Long,
    currencyCode: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        fullName: String,
        email: String,
        phone: String,
        planLabel: String,
        monthlyAmountCents: Long,
        status: MemberStatus,
        notes: String,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEdit = existingMember != null

    var fullName by remember { mutableStateOf(existingMember?.fullName.orEmpty()) }
    var email by remember { mutableStateOf(existingMember?.email.orEmpty()) }
    var phone by remember { mutableStateOf(existingMember?.phone.orEmpty()) }
    var planLabel by remember { mutableStateOf(existingMember?.planLabel.orEmpty()) }
    var amountText by remember {
        mutableStateOf(
            String.format(Locale.US, "%.2f", defaultAmountCents / 100.0)
        )
    }
    var status by remember { mutableStateOf(existingMember?.parsedStatus() ?: MemberStatus.ACTIVE) }
    var notes by remember { mutableStateOf(existingMember?.notes.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (isEdit) "Edit Registered Member" else "Register New Member",
                style = MaterialTheme.typography.headlineSmall,
            )

            OutlinedTextField(
                value = fullName,
                onValueChange = { if (it.length <= 100) fullName = it; errorMsg = null },
                label = { Text("Full Name *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("member_name_input"),
            )

            OutlinedTextField(
                value = email,
                onValueChange = { if (it.length <= 100) email = it; errorMsg = null },
                label = { Text("Google Email Address *") },
                placeholder = { Text("member@gmail.com") },
                enabled = !isEdit,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                supportingText = if (isEdit) {
                    { Text("Email is the unique login key for this member.") }
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("member_email_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorMsg = null },
                    label = { Text("Monthly Due ($currencyCode) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("member_amount_input"),
                )
                OutlinedTextField(
                    value = planLabel,
                    onValueChange = { if (it.length <= 60) planLabel = it },
                    label = { Text("Plan / Unit") },
                    placeholder = { Text("Apt 4B / Gold") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            OutlinedTextField(
                value = phone,
                onValueChange = { if (it.length <= 30) phone = it },
                label = { Text("Phone Number (Optional)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Membership Status:", style = MaterialTheme.typography.labelLarge)
                MemberStatus.entries.forEach { st ->
                    FilterChip(
                        selected = status == st,
                        onClick = { status = st },
                        label = { Text(st.label) },
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 300) notes = it },
                label = { Text("Notes (Optional)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            if (errorMsg != null) {
                Text(
                    text = errorMsg ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Button(
                onClick = {
                    val trimmedName = fullName.trim()
                    val trimmedEmail = email.trim()
                    val cents = parseMajorAmountToCents(amountText)
                    when {
                        trimmedName.length < 2 -> errorMsg = "Enter a full name (at least 2 characters)."
                        !isEdit && (trimmedEmail.length < 5 || !trimmedEmail.contains("@") || !trimmedEmail.contains(".")) ->
                            errorMsg = "Enter a valid Google email address."
                        cents == null -> errorMsg = "Enter a valid monthly due of at least 1.00."
                        else -> onSubmit(trimmedName, trimmedEmail, phone, planLabel, cents, status, notes)
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_member_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(if (isEdit) "Save Changes" else "Register Member")
                }
            }
        }
    }
}
