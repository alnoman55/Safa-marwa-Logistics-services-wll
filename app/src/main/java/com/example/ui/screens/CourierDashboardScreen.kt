package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.DailyRecord
import com.example.data.UiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.InfoBanner
import com.example.ui.components.PeriodBreakdownRow
import com.example.ui.components.SafaMarwaLogoBadge
import com.example.ui.components.TotalsHeroCard
import com.example.ui.components.formatDisplayDate
import com.example.ui.components.formatOrders
import com.example.ui.components.formatSalary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.viewmodel.CourierDashboardData

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourierDashboardScreen(
    courierId: String,
    courierName: String,
    dashboardState: UiState<CourierDashboardData>,
    isRefreshing: Boolean,
    isOnline: Boolean = true,
    onRefresh: () -> Unit,
    aiMessages: List<AiChatMessage>,
    aiResponseState: AiResponseState,
    onSendAiPrompt: (prompt: String, liveContextSnapshot: String) -> Unit,
    onClearAiChat: () -> Unit,
    onDismissAiError: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAiAssistant by rememberSaveable { mutableStateOf(false) }
    if (showAiAssistant) {
        BackHandler { showAiAssistant = false }
    } else {
        BackHandler(onBack = onLogout)
    }
    val liveName = (dashboardState as? UiState.Success)?.data?.courierName ?: courierName
    val successData = (dashboardState as? UiState.Success)?.data

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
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
                    if (showAiAssistant) {
                        IconButton(
                            onClick = { showAiAssistant = false },
                            modifier = Modifier.testTag("courier_ai_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to dashboard",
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
                        if (!showAiAssistant) {
                            SafaMarwaLogoBadge(size = 38.dp)
                        }
                        Column {
                            Text(
                                text = if (showAiAssistant) "AI Assistant" else liveName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Courier ID: $courierId • ${if (isOnline) "Online" else "Syncing..."}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.90f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    if (!showAiAssistant) {
                        IconButton(
                            onClick = { showAiAssistant = true },
                            modifier = Modifier.testTag("courier_ai_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Open AI Assistant",
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("courier_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh records",
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(
                        onClick = onLogout,
                        modifier = Modifier.testTag("courier_logout_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Log out",
                            tint = Color.White
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        if (showAiAssistant) {
            val courierSnapshot = remember(successData, courierId, liveName) {
                if (successData == null) {
                    "Courier $liveName (ID $courierId)"
                } else {
                    buildString {
                        appendLine("Courier: $liveName (ID $courierId)")
                        appendLine("Status: ${if (successData.isCourierActive) "active" else "cancelled"}")
                        appendLine("All-time Totals -> Orders: ${successData.totalOrders}, Gross Salary: ${formatSalary(successData.totalSalary)}, Salary Advance: ${formatSalary(successData.totalSalaryAdvance)}, Net Salary: ${formatSalary(successData.totalNetSalary)}")
                        appendLine("Today -> Orders: ${successData.todayOrders}, Salary: ${formatSalary(successData.todaySalary)}, Advance: ${formatSalary(successData.todaySalaryAdvance)}, Net: ${formatSalary(successData.todayNetSalary)}")
                        appendLine("This Month -> Orders: ${successData.monthOrders}, Salary: ${formatSalary(successData.monthSalary)}, Advance: ${formatSalary(successData.monthSalaryAdvance)}, Net: ${formatSalary(successData.monthNetSalary)}")
                        if (successData.records.isNotEmpty()) {
                            appendLine("Recent records:")
                            successData.records.take(15).forEach { r ->
                                appendLine("- ${r.date}: orders=${r.orders}, salary=${formatSalary(r.salary)}, advance=${formatSalary(r.salaryAdvance)}, net=${formatSalary(r.netSalary)}${r.notes?.let { " ($it)" } ?: ""}")
                            }
                        }
                    }
                }
            }
            AiAssistantContent(
                title = "Gemini Courier Helper",
                subtitle = "Ask about your orders, salary & advances",
                quickPrompts = listOf(
                    "Explain my net salary breakdown",
                    "Summarize my recent deliveries",
                    "How much salary advance have I taken?",
                    "বাংলায় আমার হিসাব বুঝিয়ে বলুন"
                ),
                messages = aiMessages,
                responseState = aiResponseState,
                onSendPrompt = { prompt -> onSendAiPrompt(prompt, courierSnapshot) },
                onClearChat = onClearAiChat,
                onDismissError = onDismissAiError,
                modifier = Modifier.padding(innerPadding)
            )
            return@Scaffold
        }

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
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                        LazyColumn(
                            modifier = Modifier
                                .widthIn(max = 600.dp)
                                .fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 16.dp,
                                bottom = 32.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            if (!data.isCourierActive) {
                                item {
                                    InfoBanner(
                                        icon = Icons.Rounded.ErrorOutline,
                                        message = "Your courier registration was cancelled by Admin. Contact 37990077.",
                                        isError = true
                                    )
                                }
                            }

                            item {
                                TotalsHeroCard(
                                    title = "Your Summary",
                                    subtitle = "$liveName • ID $courierId",
                                    totalOrders = data.totalOrders,
                                    totalSalary = data.totalSalary,
                                    totalSalaryAdvance = data.totalSalaryAdvance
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

                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Daily Records",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "${data.records.size} entries",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        if (data.records.isEmpty()) {
                            item {
                                EmptyStateView(
                                    icon = Icons.Rounded.ReceiptLong,
                                    title = "No Daily Records Yet",
                                    message = "Your daily order counts and salary entries will appear here once recorded by Admin."
                                )
                            }
                            } else {
                                items(
                                    items = data.records,
                                    key = { it.id }
                                ) { record ->
                                    CourierDailyRecordCard(record = record)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CourierDailyRecordCard(
    record: DailyRecord,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = formatDisplayDate(record.date),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = record.date,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (record.salaryAdvance > 0.0 && record.orders == 0L && record.salary == 0.0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = StatusDangerContainer
                    ) {
                        Text(
                            text = "Salary Advance",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = StatusDanger,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Orders",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatOrders(record.orders),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Payments,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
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
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (record.salaryAdvance > 0.0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = StatusDangerContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                tint = StatusDanger,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Salary Advance",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusDanger
                                )
                                Text(
                                    text = formatSalary(record.salaryAdvance),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = StatusDanger
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Net Salary",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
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
                }
            }

            if (!record.notes.isNullOrBlank()) {
                Text(
                    text = record.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
