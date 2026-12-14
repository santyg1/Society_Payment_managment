package com.example.ui.screens

import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.formatBillingMonth
import com.example.data.formatCurrency
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.PaymentStatusPill
import com.example.ui.components.SixMonthCollectionChart
import com.example.ui.components.sharePlainText
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalDuesStatusColors
import com.example.viewmodel.AdminDashboardData
import com.example.viewmodel.MemberMonthStatusRow

@Composable
fun AdminReportsTab(
    data: AdminDashboardData,
    isBusy: Boolean,
    reportShareText: String,
    onShiftMonth: (Int) -> Unit,
    onQuickMarkPaid: (MemberMonthStatusRow) -> Unit,
) {
    val context = LocalContext.current
    val report = data.report
    val statusColors = LocalDuesStatusColors.current
    val outstandingRows = data.memberRowsForMonth.filter {
        it.effectiveStatus != PaymentStatus.PAID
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
            item {
                MonthSelectorBar(
                    billingMonth = data.selectedMonth,
                    onPreviousMonth = { onShiftMonth(-1) },
                    onNextMonth = { onShiftMonth(1) },
                )
            }

            // Share Financial Report CTA
            item {
                Button(
                    onClick = {
                        sharePlainText(
                            context = context,
                            subject = "Financial Report — ${formatBillingMonth(report.selectedMonth)}",
                            body = reportShareText,
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("share_financial_report_button"),
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Share ${formatBillingMonth(report.selectedMonth)} Report")
                }
            }

            // 2x2 Financial KPI Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ReportMetricCard(
                            label = "Collected (Verified)",
                            value = formatCurrency(report.collectedTotalCents, report.currencyCode),
                            caption = "${report.paidCount} of ${report.activeMemberCount} members",
                            accent = statusColors.paidContent,
                            modifier = Modifier.weight(1f),
                        )
                        ReportMetricCard(
                            label = "Outstanding",
                            value = formatCurrency(
                                report.unpaidTotalCents + report.pendingTotalCents,
                                report.currencyCode
                            ),
                            caption = "${report.unpaidCount} unpaid • ${report.pendingCount} pending",
                            accent = statusColors.unpaidContent,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ReportMetricCard(
                            label = "Expected Total",
                            value = formatCurrency(report.expectedTotalCents, report.currencyCode),
                            caption = "Active monthly roll",
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        ReportMetricCard(
                            label = "Collection Rate",
                            value = "${report.collectionRatePercent}%",
                            caption = "${report.totalMemberCount} total registered",
                            accent = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 6-Month Collection Trend Chart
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
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BarChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column {
                                Text(
                                    text = "6-Month Collection Trend",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "Verified collections compared against expected monthly roll",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        SixMonthCollectionChart(
                            points = report.sixMonthTrend,
                            currencyCode = report.currencyCode,
                        )
                    }
                }
            }

            // Payment Method Breakdown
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
                            text = "Settlement by Payment Method",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (report.methodBreakdown.isEmpty()) {
                            Text(
                                text = "No verified collections recorded for ${formatBillingMonth(report.selectedMonth)} yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            val totalCollected = report.collectedTotalCents.coerceAtLeast(1L)
                            report.methodBreakdown.forEach { item ->
                                val share = (item.totalCents.toFloat() / totalCollected.toFloat()).coerceIn(0f, 1f)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "${item.method.label} (${item.count})",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                        Text(
                                            text = formatCurrency(item.totalCents, report.currencyCode),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { share },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(50)),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Outstanding Balances List
            item {
                Text(
                    text = "Outstanding Balances (${outstandingRows.size})",
                    style = MaterialTheme.typography.titleLarge,
                )
            }

            if (outstandingRows.isEmpty()) {
                item {
                    EmptyLedgerCard(
                        title = if (report.activeMemberCount == 0) "No active members billed" else "All caught up!",
                        subtitle = if (report.activeMemberCount == 0) {
                            "Register active members to generate monthly financial reports."
                        } else {
                            "100% of active members are verified paid for ${formatBillingMonth(report.selectedMonth)}."
                        },
                    )
                }
            } else {
                items(outstandingRows, key = { "out_${it.member.id}" }) { row ->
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
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(row.member.fullName, style = MaterialTheme.typography.titleMedium)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = formatCurrency(row.expectedAmountCents, report.currencyCode),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                        ),
                                    )
                                    PaymentStatusPill(status = row.effectiveStatus)
                                }
                            }
                            FilledTonalButton(
                                onClick = { onQuickMarkPaid(row) },
                                enabled = !isBusy,
                                modifier = Modifier.testTag("report_mark_paid_${row.member.id}")
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Mark Paid")
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun ReportMetricCard(
    label: String,
    value: String,
    caption: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = accent,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
