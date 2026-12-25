package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AiChatMessage
import com.example.ai.AiResponseState
import com.example.data.Courier
import com.example.data.CourierSummary
import com.example.data.DailyRecord
import com.example.data.STATUS_ACTIVE
import com.example.data.STATUS_CANCELLED
import com.example.data.UiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.InfoBanner
import com.example.ui.components.PeriodBreakdownRow
import com.example.ui.components.SafaMarwaLogoBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.TotalsHeroCard
import com.example.ui.components.formatDisplayDate
import com.example.ui.components.formatOrders
import com.example.ui.components.formatSalary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.viewmodel.AdminDashboardData

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    adminEmail: String,
    dashboardState: UiState<AdminDashboardData>,
    actionLoading: Boolean,
    actionFeedback: String?,
    isRefreshing: Boolean,
    isOnline: Boolean = true,
    onRefresh: () -> Unit,
    onClearFeedback: () -> Unit,
    onRegisterCourier: (idNumber: String, name: String, password: String, onSuccess: () -> Unit) -> Unit,
    onEditCourier: (courier: Courier, name: String, newPassword: String?, onSuccess: () -> Unit) -> Unit,
    onCancelCourier: (Courier) -> Unit,
    onReactivateCourier: (Courier) -> Unit,
    onAddDailyRecord: (courier: Courier, date: String, ordersText: String, salaryText: String, salaryAdvanceText: String, notes: String?, onSuccess: () -> Unit) -> Unit,
    onAddSalaryAdvance: (courier: Courier, date: String, advanceText: String, notes: String?, onSuccess: () -> Unit) -> Unit,
    onEditDailyRecord: (record: DailyRecord, date: String, ordersText: String, salaryText: String, salaryAdvanceText: String, notes: String?, onSuccess: () -> Unit) -> Unit,
    onCancelRecord: (DailyRecord) -> Unit,
    onRestoreRecord: (DailyRecord) -> Unit,
    aiMessages: List<AiChatMessage>,
    aiResponseState: AiResponseState,
    onSendAiPrompt: (prompt: String, liveContextSnapshot: String) -> Unit,
    onClearAiChat: () -> Unit,
    onDismissAiError: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Couriers, 1 = Daily Records, 2 = AI Assistant
    var selectedCourierId by rememberSaveable { mutableStateOf<String?>(null) }

    var showRegisterDialog by remember { mutableStateOf(false) }
    var showAddRecordDialog by remember { mutableStateOf(false) }
    var showAddAdvanceDialog by remember { mutableStateOf(false) }
    var courierToEdit by remember { mutableStateOf<Courier?>(null) }
    var courierToCancel by remember { mutableStateOf<Courier?>(null) }
    var courierToReactivate by remember { mutableStateOf<Courier?>(null) }
    var recordToEdit by remember { mutableStateOf<DailyRecord?>(null) }
    var recordToCancel by remember { mutableStateOf<DailyRecord?>(null) }
    var recordToRestore by remember { mutableStateOf<DailyRecord?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionFeedback) {
        if (actionFeedback != null) {
            snackbarHostState.showSnackbar(actionFeedback)
            onClearFeedback()
        }
    }

    if (selectedCourierId != null) {
        BackHandler { selectedCourierId = null }
    } else if (selectedTab != 0) {
        BackHandler { selectedTab = 0 }
    } else {
        BackHandler(onBack = onLogout)
    }

    val successData = (dashboardState as? UiState.Success)?.data
    val activeCouriers = remember(successData) {
        successData?.rawCouriers?.filter { it.status == STATUS_ACTIVE }.orEmpty()
    }
    val inspectedSummary = remember(successData, selectedCourierId) {
        selectedCourierId?.let { id ->
            successData?.couriers?.firstOrNull { it.courier.idNumber == id }
        }
    }

    if (showRegisterDialog) {
        RegisterCourierDialog(
            isLoading = actionLoading,
            onDismiss = { showRegisterDialog = false },
            onSubmit = { idNumber, name, password ->
                onRegisterCourier(idNumber, name, password) {
                    showRegisterDialog = false
                }
            }
        )
    }

    if (showAddRecordDialog) {
        AddDailyRecordDialog(
            activeCouriers = activeCouriers,
            preselectedCourier = inspectedSummary?.courier?.takeIf { it.status == STATUS_ACTIVE },
            isLoading = actionLoading,
            onDismiss = { showAddRecordDialog = false },
            onSubmit = { courier, date, ordersText, salaryText, salaryAdvanceText, notes ->
                onAddDailyRecord(courier, date, ordersText, salaryText, salaryAdvanceText, notes) {
                    showAddRecordDialog = false
                }
            }
        )
    }

    if (showAddAdvanceDialog) {
        AddSalaryAdvanceDialog(
            activeCouriers = activeCouriers,
            preselectedCourier = inspectedSummary?.courier?.takeIf { it.status == STATUS_ACTIVE },
            isLoading = actionLoading,
            onDismiss = { showAddAdvanceDialog = false },
            onSubmit = { courier, date, advanceText, notes ->
                onAddSalaryAdvance(courier, date, advanceText, notes) {
                    showAddAdvanceDialog = false
                }
            }
        )
    }

    courierToEdit?.let { target ->
        EditCourierDialog(
            courier = target,
            isLoading = actionLoading,
            onDismiss = { courierToEdit = null },
            onSubmit = { name, newPassword ->
                onEditCourier(target, name, newPassword) {
                    courierToEdit = null
                }
            }
        )
    }

    recordToEdit?.let { target ->
        EditDailyRecordDialog(
            record = target,
            isLoading = actionLoading,
            onDismiss = { recordToEdit = null },
            onSubmit = { date, ordersText, salaryText, salaryAdvanceText, notes ->
                onEditDailyRecord(target, date, ordersText, salaryText, salaryAdvanceText, notes) {
                    recordToEdit = null
                }
            }
        )
    }

    courierToCancel?.let { target ->
        ConfirmActionDialog(
            title = "Cancel Courier Registration",
            message = "Cancel registration for ${target.name} (ID: ${target.idNumber})? They will no longer be able to log in.",
            confirmLabel = "Cancel Registration",
            isDestructive = true,
            isLoading = actionLoading,
            onDismiss = { courierToCancel = null },
            onConfirm = {
                onCancelCourier(target)
                courierToCancel = null
            }
        )
    }

    courierToReactivate?.let { target ->
        ConfirmActionDialog(
            title = "Reactivate Courier",
            message = "Restore active login access for ${target.name} (ID: ${target.idNumber})?",
            confirmLabel = "Reactivate",
            isDestructive = false,
            isLoading = actionLoading,
            onDismiss = { courierToReactivate = null },
            onConfirm = {
                onReactivateCourier(target)
                courierToReactivate = null
            }
        )
    }

    recordToCancel?.let { target ->
        ConfirmActionDialog(
            title = "Cancel Daily Entry",
            message = "Cancel entry on ${target.date} for ${target.courierName} (${target.orders} orders, salary ${formatSalary(target.salary)}${if (target.salaryAdvance > 0.0) ", advance ${formatSalary(target.salaryAdvance)}" else ""})? It will be excluded from totals.",
            confirmLabel = "Cancel Entry",
            isDestructive = true,
            isLoading = actionLoading,
            onDismiss = { recordToCancel = null },
            onConfirm = {
                onCancelRecord(target)
                recordToCancel = null
            }
        )
    }

    recordToRestore?.let { target ->
        ConfirmActionDialog(
            title = "Restore Daily Entry",
            message = "Restore entry on ${target.date} for ${target.courierName} back to active totals?",
            confirmLabel = "Restore",
            isDestructive = false,
            isLoading = actionLoading,
            onDismiss = { recordToRestore = null },
            onConfirm = {
                onRestoreRecord(target)
                recordToRestore = null
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                navigationIcon = {
                    if (inspectedSummary != null) {
                        IconButton(
                            onClick = { selectedCourierId = null },
                            modifier = Modifier.testTag("admin_detail_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to couriers",
                                tint = Color.White
                            )
                        }
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (inspectedSummary == null) {
                            SafaMarwaLogoBadge(size = 38.dp)
                        }
                        Column {
                            Text(
                                text = inspectedSummary?.courier?.name ?: "Admin Console",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val baseSubtitle = inspectedSummary?.let { "Courier ID: ${it.courier.idNumber}" }
                                ?: "Admin ID: $adminEmail"
                            Text(
                                text = "$baseSubtitle • ${if (isOnline) "Online" else "Syncing..."}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.90f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("admin_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh dashboard",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = onLogout,
                        modifier = Modifier.testTag("admin_logout_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Log out",
                            tint = Color.White
                        )
                    }
                }
            )
        },
        bottomBar = {
            if (inspectedSummary == null) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    windowInsets = WindowInsets.navigationBars
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Rounded.Group, contentDescription = null) },
                        label = { Text("Couriers") },
                        modifier = Modifier.testTag("nav_couriers")
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Rounded.ReceiptLong, contentDescription = null) },
                        label = { Text("Records") },
                        modifier = Modifier.testTag("nav_records")
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                        label = { Text("AI") },
                        modifier = Modifier.testTag("nav_ai_assistant")
                    )
                }
            }
        },
        floatingActionButton = {
            if (successData != null && selectedTab != 2) {
                if (inspectedSummary != null) {
                    if (inspectedSummary.courier.status == STATUS_ACTIVE) {
                        ExtendedFloatingActionButton(
                            onClick = { showAddRecordDialog = true },
                            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            text = { Text("Add Entry") },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White,
                            modifier = Modifier.testTag("fab_add_courier_record")
                        )
                    }
                } else if (selectedTab == 0) {
                    ExtendedFloatingActionButton(
                        onClick = { showRegisterDialog = true },
                        icon = { Icon(Icons.Rounded.PersonAdd, contentDescription = null) },
                        text = { Text("Register Courier") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                        modifier = Modifier.testTag("fab_register_courier")
                    )
                } else {
                    ExtendedFloatingActionButton(
                        onClick = { showAddRecordDialog = true },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text("Add Entry") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                        modifier = Modifier.testTag("fab_add_record")
                    )
                }
            }
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                when (dashboardState) {
                    is UiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    is UiState.Error -> {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 600.dp)
                                .fillMaxWidth()
                                .padding(20.dp)
                        ) {
                            InfoBanner(
                                icon = Icons.Rounded.ErrorOutline,
                                message = dashboardState.message,
                                isError = true
                            )
                        }
                    }

                    is UiState.Success -> {
                        val data = dashboardState.data
                        if (inspectedSummary != null) {
                            val courierRecords = remember(data.records, inspectedSummary.courier.idNumber) {
                                data.records.filter {
                                    it.courierId == inspectedSummary.courier.idNumber
                                }
                            }
                            CourierDetailContent(
                                summary = inspectedSummary,
                                records = courierRecords,
                                lastUpdatedMillis = data.lastUpdatedMillis,
                                onAddSalaryAdvance = { showAddAdvanceDialog = true },
                                onEditCourier = { courierToEdit = inspectedSummary.courier },
                                onCancelCourier = { courierToCancel = inspectedSummary.courier },
                                onReactivateCourier = { courierToReactivate = inspectedSummary.courier },
                                onEditRecord = { recordToEdit = it },
                                onCancelRecord = { recordToCancel = it },
                                onRestoreRecord = { recordToRestore = it }
                            )
                        } else if (selectedTab == 0) {
                            CouriersTabContent(
                                data = data,
                                hasActiveCouriers = activeCouriers.isNotEmpty(),
                                onAddSalaryAdvance = { showAddAdvanceDialog = true },
                                onSelectCourier = { selectedCourierId = it.idNumber },
                                onEditCourier = { courierToEdit = it },
                                onCancelCourier = { courierToCancel = it },
                                onReactivateCourier = { courierToReactivate = it }
                            )
                        } else if (selectedTab == 1) {
                            DailyRecordsTabContent(
                                data = data,
                                hasActiveCouriers = activeCouriers.isNotEmpty(),
                                onAddSalaryAdvance = { showAddAdvanceDialog = true },
                                onEditRecord = { recordToEdit = it },
                                onCancelRecord = { recordToCancel = it },
                                onRestoreRecord = { recordToRestore = it }
                            )
                        } else {
                            val fleetSnapshot = remember(data) {
                                buildAdminAiSnapshot(data)
                            }
                            AiAssistantContent(
                                title = "Gemini Fleet Assistant",
                                subtitle = "Live insights for orders, salary & advances",
                                quickPrompts = listOf(
                                    "Summarize fleet orders, salary & advances",
                                    "Who are the top performing couriers?",
                                    "Check pending salary advance deductions",
                                    "বাংলায় আজকের এবং এই মাসের হিসাব দিন"
                                ),
                                messages = aiMessages,
                                responseState = aiResponseState,
                                onSendPrompt = { prompt -> onSendAiPrompt(prompt, fleetSnapshot) },
                                onClearChat = onClearAiChat,
                                onDismissError = onDismissAiError
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CouriersTabContent(
    data: AdminDashboardData,
    hasActiveCouriers: Boolean,
    onAddSalaryAdvance: () -> Unit,
    onSelectCourier: (Courier) -> Unit,
    onEditCourier: (Courier) -> Unit,
    onCancelCourier: (Courier) -> Unit,
    onReactivateCourier: (Courier) -> Unit,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var statusFilter by rememberSaveable { mutableStateOf("all") }

    val filteredCouriers = remember(data.couriers, searchQuery, statusFilter) {
        val q = searchQuery.trim().lowercase()
        data.couriers.filter { item ->
            val matchesFilter = when (statusFilter) {
                STATUS_ACTIVE -> item.courier.status == STATUS_ACTIVE
                STATUS_CANCELLED -> item.courier.status == STATUS_CANCELLED
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                item.courier.idNumber.lowercase().contains(q) ||
                item.courier.name.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TotalsHeroCard(
                title = "Fleet Overview",
                subtitle = "All active couriers & daily entries",
                totalOrders = data.totalActiveOrders,
                totalSalary = data.totalActiveSalary,
                totalSalaryAdvance = data.totalActiveSalaryAdvance,
                activeCouriers = data.activeCourierCount
            )
        }

        item {
            PeriodBreakdownRow(
                todayOrders = data.todayOrders,
                todaySalary = data.todaySalary,
                todaySalaryAdvance = data.todaySalaryAdvance,
                monthOrders = data.monthOrders,
                monthSalary = data.monthSalary,
                monthSalaryAdvance = data.monthSalaryAdvance
            )
        }

        if (hasActiveCouriers) {
            item {
                OutlinedButton(
                    onClick = onAddSalaryAdvance,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_add_advance_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Add Salary Advance",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search by ID number or name") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_courier_search")
            )
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilterChip(
                    selected = statusFilter == "all",
                    onClick = { statusFilter = "all" },
                    label = { Text("All (${data.couriers.size})") }
                )
                FilterChip(
                    selected = statusFilter == STATUS_ACTIVE,
                    onClick = { statusFilter = STATUS_ACTIVE },
                    label = { Text("Active (${data.activeCourierCount})") }
                )
                FilterChip(
                    selected = statusFilter == STATUS_CANCELLED,
                    onClick = { statusFilter = STATUS_CANCELLED },
                    label = {
                        Text("Cancelled (${data.couriers.size - data.activeCourierCount})")
                    }
                )
            }
        }

        if (filteredCouriers.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Rounded.LocalShipping,
                    title = "No Couriers Found",
                    message = if (data.couriers.isEmpty()) {
                        "Tap Register Courier below to add your first driver with an ID number, name, and password."
                    } else {
                        "No couriers match the current search or filter."
                    }
                )
            }
        } else {
            items(
                items = filteredCouriers,
                key = { it.courier.idNumber }
            ) { summary ->
                CourierSummaryCard(
                    summary = summary,
                    onClick = { onSelectCourier(summary.courier) },
                    onEditClick = { onEditCourier(summary.courier) },
                    onCancelClick = { onCancelCourier(summary.courier) },
                    onReactivateClick = { onReactivateCourier(summary.courier) }
                )
            }
        }
    }
}

@Composable
private fun CourierSummaryCard(
    summary: CourierSummary,
    onClick: () -> Unit,
    onEditClick: () -> Unit,
    onCancelClick: () -> Unit,
    onReactivateClick: () -> Unit,
) {
    val courier = summary.courier
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("courier_card_${courier.idNumber}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = courier.idNumber,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Column {
                        Text(
                            text = courier.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Login ID: ${courier.idNumber} • ${summary.activeRecordCount} active records",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusPill(status = courier.status)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Orders",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatOrders(summary.totalOrders),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column {
                    Text(
                        text = "Salary",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatSalary(summary.totalSalary),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Column {
                    Text(
                        text = "Advance",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatSalary(summary.totalSalaryAdvance),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (summary.totalSalaryAdvance > 0.0) StatusDanger else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column {
                    Text(
                        text = "Net",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatSalary(summary.netSalary),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = StatusSuccess
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier.testTag("edit_courier_${courier.idNumber}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit courier ${courier.name}",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (courier.status == STATUS_ACTIVE) {
                        OutlinedButton(
                            onClick = onCancelClick,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                            modifier = Modifier.testTag("cancel_courier_${courier.idNumber}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Block,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Cancel",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = onReactivateClick,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("reactivate_courier_${courier.idNumber}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Restore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reactivate")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyRecordsTabContent(
    data: AdminDashboardData,
    hasActiveCouriers: Boolean,
    onAddSalaryAdvance: () -> Unit,
    onEditRecord: (DailyRecord) -> Unit,
    onCancelRecord: (DailyRecord) -> Unit,
    onRestoreRecord: (DailyRecord) -> Unit,
) {
    var selectedCourierFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var statusFilter by rememberSaveable { mutableStateOf(STATUS_ACTIVE) }

    val filteredRecords = remember(data.records, selectedCourierFilter, statusFilter) {
        data.records.filter { record ->
            val matchesCourier = selectedCourierFilter == null || record.courierId == selectedCourierFilter
            val matchesStatus = when (statusFilter) {
                STATUS_ACTIVE -> record.status == STATUS_ACTIVE
                STATUS_CANCELLED -> record.status == STATUS_CANCELLED
                else -> true
            }
            matchesCourier && matchesStatus
        }
    }

    val activeSubset = remember(data.records, selectedCourierFilter) {
        data.records.filter {
            it.status == STATUS_ACTIVE &&
                (selectedCourierFilter == null || it.courierId == selectedCourierFilter)
        }
    }
    val subsetOrders = remember(activeSubset) { activeSubset.sumOf { it.orders } }
    val subsetSalary = remember(activeSubset) { activeSubset.sumOf { it.salary } }
    val subsetAdvance = remember(activeSubset) { activeSubset.sumOf { it.salaryAdvance } }
    val todayIso = remember(data.lastUpdatedMillis) {
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(data.lastUpdatedMillis))
    }
    val monthPrefix = remember(todayIso) { todayIso.take(7) }
    val subsetToday = remember(activeSubset, todayIso) { activeSubset.filter { it.date == todayIso } }
    val subsetMonth = remember(activeSubset, monthPrefix) { activeSubset.filter { it.date.startsWith(monthPrefix) } }
    val selectedCourierName = remember(data.rawCouriers, selectedCourierFilter) {
        selectedCourierFilter?.let { id ->
            data.rawCouriers.firstOrNull { it.idNumber == id }?.let { "${it.name} ($id)" } ?: id
        } ?: "All Couriers"
    }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TotalsHeroCard(
                title = "Records Totals",
                subtitle = selectedCourierName,
                totalOrders = subsetOrders,
                totalSalary = subsetSalary,
                totalSalaryAdvance = subsetAdvance
            )
        }

        item {
            PeriodBreakdownRow(
                todayOrders = subsetToday.sumOf { it.orders },
                todaySalary = subsetToday.sumOf { it.salary },
                todaySalaryAdvance = subsetToday.sumOf { it.salaryAdvance },
                monthOrders = subsetMonth.sumOf { it.orders },
                monthSalary = subsetMonth.sumOf { it.salary },
                monthSalaryAdvance = subsetMonth.sumOf { it.salaryAdvance }
            )
        }

        if (hasActiveCouriers) {
            item {
                OutlinedButton(
                    onClick = onAddSalaryAdvance,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("records_add_advance_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Add Salary Advance",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (data.rawCouriers.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCourierFilter == null,
                            onClick = { selectedCourierFilter = null },
                            label = { Text("All Couriers") }
                        )
                    }
                    items(data.rawCouriers, key = { it.idNumber }) { courier ->
                        FilterChip(
                            selected = selectedCourierFilter == courier.idNumber,
                            onClick = { selectedCourierFilter = courier.idNumber },
                            label = { Text("${courier.name} (${courier.idNumber})") }
                        )
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = statusFilter == STATUS_ACTIVE,
                    onClick = { statusFilter = STATUS_ACTIVE },
                    label = { Text("Active") }
                )
                FilterChip(
                    selected = statusFilter == STATUS_CANCELLED,
                    onClick = { statusFilter = STATUS_CANCELLED },
                    label = { Text("Cancelled") }
                )
                FilterChip(
                    selected = statusFilter == "all",
                    onClick = { statusFilter = "all" },
                    label = { Text("All") }
                )
            }
        }

        if (filteredRecords.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "No Daily Records",
                    message = "Tap Add Entry below to log a courier's daily orders and salary."
                )
            }
        } else {
            items(
                items = filteredRecords,
                key = { it.id }
            ) { record ->
                AdminRecordCard(
                    record = record,
                    onEditClick = { onEditRecord(record) },
                    onCancelClick = { onCancelRecord(record) },
                    onRestoreClick = { onRestoreRecord(record) }
                )
            }
        }
    }
}

@Composable
private fun CourierDetailContent(
    summary: CourierSummary,
    records: List<DailyRecord>,
    lastUpdatedMillis: Long,
    onAddSalaryAdvance: () -> Unit,
    onEditCourier: () -> Unit,
    onCancelCourier: () -> Unit,
    onReactivateCourier: () -> Unit,
    onEditRecord: (DailyRecord) -> Unit,
    onCancelRecord: (DailyRecord) -> Unit,
    onRestoreRecord: (DailyRecord) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TotalsHeroCard(
                title = summary.courier.name,
                subtitle = "Courier ID: ${summary.courier.idNumber}",
                totalOrders = summary.totalOrders,
                totalSalary = summary.totalSalary,
                totalSalaryAdvance = summary.totalSalaryAdvance
            )
        }

        if (summary.courier.status == STATUS_ACTIVE) {
            item {
                OutlinedButton(
                    onClick = onAddSalaryAdvance,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("detail_add_advance_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Add Salary Advance",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Registration:",
                            style = MaterialTheme.typography.titleMedium
                        )
                        StatusPill(status = summary.courier.status)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = onEditCourier,
                            modifier = Modifier.testTag("detail_edit_courier_${summary.courier.idNumber}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit courier ${summary.courier.name}",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (summary.courier.status == STATUS_ACTIVE) {
                            OutlinedButton(
                                onClick = onCancelCourier,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                            ) {
                                Text("Cancel Registration", color = MaterialTheme.colorScheme.error)
                            }
                        } else {
                            OutlinedButton(onClick = onReactivateCourier) {
                                Text("Reactivate")
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Daily Entries (${records.size})",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (records.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "No Entries Yet",
                    message = "Add daily order and salary entries for ${summary.courier.name}."
                )
            }
        } else {
            items(
                items = records,
                key = { it.id }
            ) { record ->
                AdminRecordCard(
                    record = record,
                    onEditClick = { onEditRecord(record) },
                    onCancelClick = { onCancelRecord(record) },
                    onRestoreClick = { onRestoreRecord(record) }
                )
            }
        }
    }
}

@Composable
private fun AdminRecordCard(
    record: DailyRecord,
    onEditClick: () -> Unit,
    onCancelClick: () -> Unit,
    onRestoreClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = formatDisplayDate(record.date),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${record.courierName} • ID ${record.courierId}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusPill(status = record.status)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Orders",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatOrders(record.orders),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column {
                    Text(
                        text = "Salary",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatSalary(record.salary),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Column {
                    Text(
                        text = "Advance",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatSalary(record.salaryAdvance),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (record.salaryAdvance > 0.0) StatusDanger else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (record.salaryAdvance > 0.0) {
                    Column {
                        Text(
                            text = "Net",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatSalary(record.netSalary),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = StatusSuccess
                        )
                    }
                }
            }

            if (record.salaryAdvance > 0.0 && record.orders == 0L && record.salary == 0.0) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = StatusDangerContainer
                ) {
                    Text(
                        text = "Salary Advance Entry",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = StatusDanger,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier.testTag("edit_record_${record.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit entry for ${record.date}",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (record.status == STATUS_ACTIVE) {
                        OutlinedButton(
                            onClick = onCancelClick,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                            modifier = Modifier.testTag("cancel_record_${record.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Block,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Cancel", color = MaterialTheme.colorScheme.error)
                        }
                    } else {
                        OutlinedButton(
                            onClick = onRestoreClick,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("restore_record_${record.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircleOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Restore")
                        }
                    }
                }
            }

            if (!record.notes.isNullOrBlank()) {
                Text(
                    text = record.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun buildAdminAiSnapshot(data: AdminDashboardData): String = buildString {
    appendLine("Active couriers: ${data.activeCourierCount} / Total registered: ${data.couriers.size}")
    appendLine("All-time active totals -> Orders: ${data.totalActiveOrders}, Gross Salary: ${formatSalary(data.totalActiveSalary)}, Salary Advance: ${formatSalary(data.totalActiveSalaryAdvance)}, Net Salary: ${formatSalary(data.totalNetSalary)}")
    appendLine("Today -> Orders: ${data.todayOrders}, Salary: ${formatSalary(data.todaySalary)}, Advance: ${formatSalary(data.todaySalaryAdvance)}, Net: ${formatSalary(data.todayNetSalary)}")
    appendLine("This Month -> Orders: ${data.monthOrders}, Salary: ${formatSalary(data.monthSalary)}, Advance: ${formatSalary(data.monthSalaryAdvance)}, Net: ${formatSalary(data.monthNetSalary)}")
    if (data.couriers.isNotEmpty()) {
        appendLine("Couriers breakdown:")
        data.couriers.take(30).forEach { summary ->
            appendLine("- ${summary.courier.name} (ID ${summary.courier.idNumber}, ${summary.courier.status}): orders=${summary.totalOrders}, salary=${formatSalary(summary.totalSalary)}, advance=${formatSalary(summary.totalSalaryAdvance)}, net=${formatSalary(summary.netSalary)}")
        }
    }
}
