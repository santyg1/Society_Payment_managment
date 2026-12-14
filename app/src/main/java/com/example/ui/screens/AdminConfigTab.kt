package com.example.ui.screens

import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.PaymentConfig
import com.example.data.SupportedCurrency
import com.example.data.parseMajorAmountToCents
import com.example.ui.components.ReceivingAccountCard
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminConfigTab(
    existingConfig: PaymentConfig?,
    adminEmail: String,
    isBusy: Boolean,
    onSaveConfiguration: (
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
    ) -> Unit,
    onSignOut: () -> Unit,
) {
    var orgName by remember { mutableStateOf(existingConfig?.organizationName.orEmpty()) }
    var holderName by remember { mutableStateOf(existingConfig?.accountHolderName.orEmpty()) }
    var bankName by remember { mutableStateOf(existingConfig?.bankName.orEmpty()) }
    var accountNumber by remember { mutableStateOf(existingConfig?.accountNumber.orEmpty()) }
    var routingCode by remember { mutableStateOf(existingConfig?.routingCode.orEmpty()) }
    var upiId by remember { mutableStateOf(existingConfig?.upiId.orEmpty()) }
    var instructions by remember { mutableStateOf(existingConfig?.paymentInstructions.orEmpty()) }
    var currency by remember {
        mutableStateOf(SupportedCurrency.fromCode(existingConfig?.currencyCode))
    }
    var defaultAmountText by remember {
        mutableStateOf(
            String.format(
                Locale.US,
                "%.2f",
                (existingConfig?.defaultMonthlyAmountCents ?: 5000L) / 100.0
            )
        )
    }
    var dueDayText by remember {
        mutableStateOf((existingConfig?.dueDayOfMonth ?: 5L).toString())
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(existingConfig?.updatedAt, existingConfig?.organizationName) {
        if (existingConfig != null && orgName.isBlank() && accountNumber.isBlank()) {
            orgName = existingConfig.organizationName
            holderName = existingConfig.accountHolderName
            bankName = existingConfig.bankName
            accountNumber = existingConfig.accountNumber
            routingCode = existingConfig.routingCode.orEmpty()
            upiId = existingConfig.upiId.orEmpty()
            instructions = existingConfig.paymentInstructions.orEmpty()
            currency = SupportedCurrency.fromCode(existingConfig.currencyCode)
            defaultAmountText = String.format(
                Locale.US,
                "%.2f",
                existingConfig.defaultMonthlyAmountCents / 100.0
            )
            dueDayText = existingConfig.dueDayOfMonth.toString()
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
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Single-Admin Identity Card
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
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
                            imageVector = Icons.Filled.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Authorized Administrator",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = adminEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Receiving Account & Billing Form
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Payment Account & Billing Rules",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "Only registered active members can view these receiving details.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        OutlinedTextField(
                            value = orgName,
                            onValueChange = { if (it.length <= 100) orgName = it; validationError = null },
                            label = { Text("Organization / Group Name *") },
                            placeholder = { Text("e.g., Emerald Heights Association") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("config_org_name_input"),
                        )

                        Text("Currency", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            SupportedCurrency.entries.forEach { curr ->
                                FilterChip(
                                    selected = currency == curr,
                                    onClick = { currency = curr },
                                    label = { Text(curr.displayName) },
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = defaultAmountText,
                                onValueChange = { defaultAmountText = it; validationError = null },
                                label = { Text("Default Monthly Fee *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("config_default_amount_input"),
                            )
                            OutlinedTextField(
                                value = dueDayText,
                                onValueChange = { if (it.length <= 2) dueDayText = it.filter(Char::isDigit); validationError = null },
                                label = { Text("Due Day (1–28) *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("config_due_day_input"),
                            )
                        }

                        OutlinedTextField(
                            value = holderName,
                            onValueChange = { if (it.length <= 100) holderName = it; validationError = null },
                            label = { Text("Account Holder Name *") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("config_holder_name_input"),
                        )

                        OutlinedTextField(
                            value = bankName,
                            onValueChange = { if (it.length <= 100) bankName = it; validationError = null },
                            label = { Text("Bank Name *") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("config_bank_name_input"),
                        )

                        OutlinedTextField(
                            value = accountNumber,
                            onValueChange = { if (it.length <= 64) accountNumber = it; validationError = null },
                            label = { Text("Account Number / IBAN *") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("config_account_number_input"),
                        )

                        OutlinedTextField(
                            value = routingCode,
                            onValueChange = { if (it.length <= 40) routingCode = it },
                            label = { Text("Routing / IFSC / SWIFT Code (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = upiId,
                            onValueChange = { if (it.length <= 100) upiId = it },
                            label = { Text("UPI ID / Digital Wallet Handle (Optional)") },
                            placeholder = { Text("e.g., treasury@okbank") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("config_upi_id_input"),
                        )

                        OutlinedTextField(
                            value = instructions,
                            onValueChange = { if (it.length <= 400) instructions = it },
                            label = { Text("Payment Instructions for Members (Optional)") },
                            placeholder = { Text("Include your name or unit number in the transfer memo.") },
                            maxLines = 3,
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
                                val cents = parseMajorAmountToCents(defaultAmountText)
                                val dueDay = dueDayText.toLongOrNull()
                                when {
                                    orgName.trim().isEmpty() -> validationError = "Enter an organization or group name."
                                    holderName.trim().isEmpty() -> validationError = "Enter the account holder name."
                                    bankName.trim().isEmpty() -> validationError = "Enter the receiving bank name."
                                    accountNumber.trim().length < 2 -> validationError = "Enter a valid account number."
                                    cents == null -> validationError = "Default monthly fee must be at least 1.00."
                                    dueDay == null || dueDay !in 1L..28L -> validationError = "Due day must be between 1 and 28."
                                    else -> onSaveConfiguration(
                                        orgName,
                                        holderName,
                                        bankName,
                                        accountNumber,
                                        routingCode,
                                        upiId,
                                        instructions,
                                        currency.code,
                                        cents,
                                        dueDay,
                                        existingConfig != null,
                                    )
                                }
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("save_config_button"),
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Save Account Configuration")
                            }
                        }
                    }
                }
            }

            // Live Preview of Member View
            if (orgName.isNotBlank() && holderName.isNotBlank() && bankName.isNotBlank() && accountNumber.isNotBlank()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Member View Preview",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        ReceivingAccountCard(
                            config = PaymentConfig(
                                organizationName = orgName.trim(),
                                accountHolderName = holderName.trim(),
                                bankName = bankName.trim(),
                                accountNumber = accountNumber.trim(),
                                routingCode = routingCode.trim().takeIf { it.isNotEmpty() },
                                upiId = upiId.trim().takeIf { it.isNotEmpty() },
                                paymentInstructions = instructions.trim().takeIf { it.isNotEmpty() },
                                currencyCode = currency.code,
                                defaultMonthlyAmountCents = parseMajorAmountToCents(defaultAmountText) ?: 5000L,
                                dueDayOfMonth = dueDayText.toLongOrNull()?.coerceIn(1L, 28L) ?: 5L,
                            ),
                            showUpiPayAction = false,
                        )
                    }
                }
            }

            // Sign Out Action
            item {
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("admin_config_sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out")
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}
