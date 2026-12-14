package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MemberStatus
import com.example.data.PaymentConfig
import com.example.data.PaymentStatus
import com.example.data.formatBillingMonth
import com.example.data.formatCurrency
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalDuesStatusColors
import com.example.viewmodel.MonthlyTrendPoint

fun copyToClipboard(context: Context, label: String, value: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
}

fun sharePlainText(context: Context, subject: String, body: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    try {
        context.startActivity(Intent.createChooser(intent, subject))
    } catch (_: Exception) {
        Toast.makeText(context, "No sharing app available", Toast.LENGTH_SHORT).show()
    }
}

fun launchUpiPaymentIntent(
    context: Context,
    upiId: String,
    payeeName: String,
    amountCents: Long,
    note: String,
) {
    val amountDecimal = String.format(java.util.Locale.US, "%.2f", amountCents / 100.0)
    val uri = Uri.Builder()
        .scheme("upi")
        .authority("pay")
        .appendQueryParameter("pa", upiId)
        .appendQueryParameter("pn", payeeName)
        .appendQueryParameter("am", amountDecimal)
        .appendQueryParameter("tn", note)
        .appendQueryParameter("cu", "INR")
        .build()
    val intent = Intent(Intent.ACTION_VIEW, uri)
    try {
        context.startActivity(Intent.createChooser(intent, "Pay with UPI"))
    } catch (_: Exception) {
        copyToClipboard(context, "UPI ID", upiId)
        Toast.makeText(
            context,
            "No UPI app found. UPI ID copied to clipboard.",
            Toast.LENGTH_LONG
        ).show()
    }
}

@Composable
fun PaymentStatusPill(
    status: PaymentStatus,
    modifier: Modifier = Modifier,
) {
    val statusColors = LocalDuesStatusColors.current
    val (bg, fg) = when (status) {
        PaymentStatus.PAID -> statusColors.paidContainer to statusColors.paidContent
        PaymentStatus.PENDING_VERIFICATION -> statusColors.pendingContainer to statusColors.pendingContent
        PaymentStatus.UNPAID -> statusColors.unpaidContainer to statusColors.unpaidContent
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        modifier = modifier,
    ) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun MemberStatusPill(
    status: MemberStatus,
    modifier: Modifier = Modifier,
) {
    val statusColors = LocalDuesStatusColors.current
    val (bg, fg) = when (status) {
        MemberStatus.ACTIVE -> statusColors.paidContainer to statusColors.paidContent
        MemberStatus.PAUSED -> statusColors.pendingContainer to statusColors.pendingContent
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        modifier = modifier,
    ) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun MonthSelectorBar(
    billingMonth: String,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = onPreviousMonth,
                modifier = Modifier.testTag("month_previous_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Previous billing month",
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = formatBillingMonth(billingMonth),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "BILLING CYCLE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onNextMonth,
                modifier = Modifier.testTag("month_next_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Next billing month",
                )
            }
        }
    }
}

@Composable
fun MemberInitialsAvatar(
    fullName: String,
    modifier: Modifier = Modifier,
) {
    val initials = fullName
        .trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }

    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
fun ReceivingAccountCard(
    config: PaymentConfig,
    dueAmountCents: Long? = null,
    billingMonthLabel: String? = null,
    showUpiPayAction: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalance,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Receiving Account Details",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${config.organizationName} • Due day ${config.dueDayOfMonth} monthly",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            AccountCopyRow(
                label = "Account Holder",
                value = config.accountHolderName,
                onCopy = { copyToClipboard(context, "Account Holder", config.accountHolderName) }
            )
            AccountCopyRow(
                label = "Bank",
                value = config.bankName,
                onCopy = { copyToClipboard(context, "Bank Name", config.bankName) }
            )
            AccountCopyRow(
                label = "Account Number",
                value = config.accountNumber,
                isMonospace = true,
                onCopy = { copyToClipboard(context, "Account Number", config.accountNumber) }
            )
            if (!config.routingCode.isNullOrBlank()) {
                AccountCopyRow(
                    label = "Routing / IFSC",
                    value = config.routingCode,
                    isMonospace = true,
                    onCopy = { copyToClipboard(context, "Routing / IFSC", config.routingCode) }
                )
            }
            if (!config.upiId.isNullOrBlank()) {
                AccountCopyRow(
                    label = "UPI / Wallet ID",
                    value = config.upiId,
                    isMonospace = true,
                    onCopy = { copyToClipboard(context, "UPI ID", config.upiId) }
                )
                if (showUpiPayAction && dueAmountCents != null) {
                    FilledTonalButton(
                        onClick = {
                            launchUpiPaymentIntent(
                                context = context,
                                upiId = config.upiId,
                                payeeName = config.accountHolderName,
                                amountCents = dueAmountCents,
                                note = "${config.organizationName} ${billingMonthLabel.orEmpty()}".trim(),
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pay_via_upi_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.QrCode2,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open UPI App to Pay")
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
            if (!config.paymentInstructions.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = config.paymentInstructions,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountCopyRow(
    label: String,
    value: String,
    isMonospace: Boolean = false,
    onCopy: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = if (isMonospace) {
                    MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                    )
                } else {
                    MaterialTheme.typography.titleSmall
                },
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onCopy) {
            Icon(
                imageVector = Icons.Filled.ContentCopy,
                contentDescription = "Copy $label",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun EmptyLedgerCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_ledger_1797234811260),
                contentDescription = "Empty ledger illustration",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(140.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun SixMonthCollectionChart(
    points: List<MonthlyTrendPoint>,
    currencyCode: String,
    modifier: Modifier = Modifier,
) {
    val barColor = MaterialTheme.colorScheme.primary
    val expectedTrackColor = MaterialTheme.colorScheme.surfaceVariant
    val accentGold = MaterialTheme.colorScheme.secondary
    val maxVal = points.maxOfOrNull { maxOf(it.expectedCents, it.collectedCents) }
        ?.coerceAtLeast(100L) ?: 100L

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
        ) {
            if (points.isEmpty()) return@Canvas
            val count = points.size
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.46f).coerceIn(14f, 56f)
            val topPadding = 12f
            val chartHeight = (size.height - topPadding).coerceAtLeast(1f)

            points.forEachIndexed { index, point ->
                val centerX = slotWidth * index + slotWidth / 2f
                val left = centerX - barWidth / 2f

                val expectedFraction = (point.expectedCents.toFloat() / maxVal.toFloat()).coerceIn(0.06f, 1f)
                val expectedHeight = chartHeight * expectedFraction
                drawRoundRect(
                    color = expectedTrackColor,
                    topLeft = Offset(left, size.height - expectedHeight),
                    size = Size(barWidth, expectedHeight),
                    cornerRadius = CornerRadius(12f, 12f),
                )

                val collectedFraction = (point.collectedCents.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                val collectedHeight = chartHeight * collectedFraction
                if (collectedHeight > 0f) {
                    val isLatest = index == points.lastIndex
                    drawRoundRect(
                        color = if (isLatest) barColor else barColor.copy(alpha = 0.72f),
                        topLeft = Offset(left, size.height - collectedHeight),
                        size = Size(barWidth, collectedHeight),
                        cornerRadius = CornerRadius(12f, 12f),
                    )
                    if (isLatest) {
                        drawCircle(
                            color = accentGold,
                            radius = 5f,
                            center = Offset(centerX, (size.height - collectedHeight - 8f).coerceAtLeast(6f)),
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            points.forEach { point ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = point.shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = formatCurrency(point.collectedCents, currencyCode),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
