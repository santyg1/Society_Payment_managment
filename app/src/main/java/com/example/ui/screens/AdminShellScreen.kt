package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.UiState
import com.example.viewmodel.AdminDashboardData
import com.example.viewmodel.AdminViewModel

private enum class AdminTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
) {
    DASHBOARD("Dashboard", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
    MEMBERS("Members", Icons.Filled.Group, Icons.Outlined.Group, "nav_members"),
    REPORTS("Reports", Icons.Filled.Assessment, Icons.Outlined.Assessment, "nav_reports"),
    ACCOUNT("Account", Icons.Filled.AccountBalance, Icons.Outlined.AccountBalance, "nav_account"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminShellScreen(
    viewModel: AdminViewModel,
    adminEmail: String,
    onSignOut: () -> Unit,
) {
    val state by viewModel.dashboardState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(AdminTab.DASHBOARD) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val current = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(current)
        viewModel.clearSnackbar()
    }

    // Return to Dashboard tab on system back press from secondary tabs
    BackHandler(enabled = selectedTab != AdminTab.DASHBOARD) {
        selectedTab = AdminTab.DASHBOARD
    }

    val orgTitle = (state as? UiState.Success<AdminDashboardData>)
        ?.data?.config?.organizationName?.ifBlank { "DuesLedger" } ?: "DuesLedger"

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = orgTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    text = selectedTab.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    actions = {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            Text(
                                text = "ADMIN",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("admin_top_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Sign out",
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        AdminTab.entries.forEach { tab ->
                            val isSelected = selectedTab == tab
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag),
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        AdminTab.entries.forEach { tab ->
                            val isSelected = selectedTab == tab
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (val uiState = state) {
                        is UiState.Loading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }

                        is UiState.Error -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = uiState.message,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }

                        is UiState.Success -> {
                            val data = uiState.data
                            when (selectedTab) {
                                AdminTab.DASHBOARD -> AdminDashboardTab(
                                    data = data,
                                    isBusy = isBusy,
                                    onShiftMonth = viewModel::shiftMonth,
                                    onNavigateToConfig = { selectedTab = AdminTab.ACCOUNT },
                                    onNavigateToMembers = { selectedTab = AdminTab.MEMBERS },
                                    onRecordOrUpdatePayment = { row, amountCents, status, method, ref, note, onDone ->
                                        viewModel.recordOrUpdatePayment(
                                            member = row.member,
                                            billingMonth = data.selectedMonth,
                                            amountCents = amountCents,
                                            currencyCode = data.report.currencyCode,
                                            status = status,
                                            method = method,
                                            transactionRef = ref,
                                            note = note,
                                            existingPayment = row.payment,
                                            onSuccess = onDone,
                                        )
                                    },
                                )

                                AdminTab.MEMBERS -> AdminMembersTab(
                                    data = data,
                                    isBusy = isBusy,
                                    onAddMember = viewModel::addMember,
                                    onUpdateMember = viewModel::updateMember,
                                    onDeleteMember = viewModel::deleteMember,
                                )

                                AdminTab.REPORTS -> AdminReportsTab(
                                    data = data,
                                    isBusy = isBusy,
                                    reportShareText = remember(data) {
                                        viewModel.buildFinancialReportText(data)
                                    },
                                    onShiftMonth = viewModel::shiftMonth,
                                    onQuickMarkPaid = { row ->
                                        viewModel.recordOrUpdatePayment(
                                            member = row.member,
                                            billingMonth = data.selectedMonth,
                                            amountCents = row.expectedAmountCents,
                                            currencyCode = data.report.currencyCode,
                                            status = PaymentStatus.PAID,
                                            method = row.payment?.parsedMethod() ?: PaymentMethod.BANK_TRANSFER,
                                            transactionRef = row.payment?.transactionRef.orEmpty(),
                                            note = row.payment?.note.orEmpty(),
                                            existingPayment = row.payment,
                                        )
                                    },
                                )

                                AdminTab.ACCOUNT -> AdminConfigTab(
                                    existingConfig = data.config,
                                    adminEmail = adminEmail,
                                    isBusy = isBusy,
                                    onSaveConfiguration = viewModel::saveConfiguration,
                                    onSignOut = onSignOut,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
