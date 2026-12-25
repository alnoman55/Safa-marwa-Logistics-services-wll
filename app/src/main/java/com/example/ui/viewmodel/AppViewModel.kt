package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Courier
import com.example.data.CourierSummary
import com.example.data.DailyRecord
import com.example.data.LogisticsRepository
import com.example.data.STATUS_ACTIVE
import com.example.data.STATUS_CANCELLED
import com.example.data.SecurityUtils
import com.example.data.UiState
import com.example.data.findFirestoreException
import com.example.data.userFriendlyFirestoreMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface RoleSession {
    data object Initializing : RoleSession
    data object LoggedOut : RoleSession
    data class Admin(val email: String) : RoleSession
    data class CourierSession(
        val courierId: String,
        val courierName: String,
        val courierUid: String,
    ) : RoleSession
}

data class AdminDashboardData(
    val couriers: List<CourierSummary>,
    val rawCouriers: List<Courier>,
    val records: List<DailyRecord>,
    val activeCourierCount: Int,
    val totalActiveOrders: Long,
    val totalActiveSalary: Double,
    val totalActiveSalaryAdvance: Double,
    val todayOrders: Long,
    val todaySalary: Double,
    val todaySalaryAdvance: Double,
    val monthOrders: Long,
    val monthSalary: Double,
    val monthSalaryAdvance: Double,
    val lastUpdatedMillis: Long,
) {
    val totalNetSalary: Double get() = totalActiveSalary - totalActiveSalaryAdvance
    val todayNetSalary: Double get() = todaySalary - todaySalaryAdvance
    val monthNetSalary: Double get() = monthSalary - monthSalaryAdvance
}

data class CourierDashboardData(
    val courierName: String,
    val isCourierActive: Boolean,
    val records: List<DailyRecord>,
    val totalOrders: Long,
    val totalSalary: Double,
    val totalSalaryAdvance: Double,
    val todayOrders: Long,
    val todaySalary: Double,
    val todaySalaryAdvance: Double,
    val monthOrders: Long,
    val monthSalary: Double,
    val monthSalaryAdvance: Double,
    val lastUpdatedMillis: Long,
) {
    val totalNetSalary: Double get() = totalSalary - totalSalaryAdvance
    val todayNetSalary: Double get() = todaySalary - todaySalaryAdvance
    val monthNetSalary: Double get() = monthSalary - monthSalaryAdvance
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(
    private val repository: LogisticsRepository,
    private val userUid: String,
    private val userEmail: String?,
    private val emailVerified: Boolean,
) : ViewModel() {

    private val isAuthorizedAdmin: Boolean =
        SecurityUtils.isBootstrappedAdminEmail(userEmail, emailVerified)

    private val _session = MutableStateFlow<RoleSession>(
        if (isAuthorizedAdmin && !userEmail.isNullOrBlank()) {
            RoleSession.Admin(email = userEmail)
        } else {
            RoleSession.Initializing
        }
    )
    val session: StateFlow<RoleSession> = _session.asStateFlow()

    private val _loginLoading = MutableStateFlow(false)
    val loginLoading: StateFlow<Boolean> = _loginLoading.asStateFlow()

    private val _loginError = MutableStateFlow<String?>(null)
    val loginError: StateFlow<String?> = _loginError.asStateFlow()

    private val _actionLoading = MutableStateFlow(false)
    val actionLoading: StateFlow<Boolean> = _actionLoading.asStateFlow()

    private val _actionFeedback = MutableStateFlow<String?>(null)
    val actionFeedback: StateFlow<String?> = _actionFeedback.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _refreshTick = MutableStateFlow(System.currentTimeMillis())

    init {
        if (!isAuthorizedAdmin) {
            restoreLinkedCourierIfPresent()
        }
    }

    private fun restoreLinkedCourierIfPresent() {
        viewModelScope.launch {
            val result = repository.findLinkedCourierForCurrentUser()
            val linked = result.getOrNull()
            _session.value = if (linked != null && linked.status == STATUS_ACTIVE) {
                RoleSession.CourierSession(
                    courierId = linked.idNumber,
                    courierName = linked.name,
                    courierUid = userUid,
                )
            } else {
                RoleSession.LoggedOut
            }
        }
    }

    val adminDashboardState: StateFlow<UiState<AdminDashboardData>> =
        session.flatMapLatest { currentSession ->
            if (currentSession !is RoleSession.Admin) {
                flowOf(UiState.Loading)
            } else {
                combine(
                    repository.observeAllCouriers(),
                    repository.observeAllDailyRecords(),
                    _refreshTick
                ) { couriers, records, _ ->
                    // Push linked courier UID to any records created before the courier first logged in.
                    syncStaleCourierUidsIfNeeded(couriers, records)

                    val activeRecordsByCourier = records
                        .filter { it.status == STATUS_ACTIVE }
                        .groupBy { it.courierId }

                    val summaries = couriers.map { courier ->
                        val courierActiveRecords = activeRecordsByCourier[courier.idNumber].orEmpty()
                        CourierSummary(
                            courier = courier,
                            totalOrders = courierActiveRecords.sumOf { it.orders },
                            totalSalary = courierActiveRecords.sumOf { it.salary },
                            totalSalaryAdvance = courierActiveRecords.sumOf { it.salaryAdvance },
                            activeRecordCount = courierActiveRecords.size,
                        )
                    }

                    val allActiveRecords = records.filter { it.status == STATUS_ACTIVE }
                    val todayPrefix = currentDateIso()
                    val monthPrefix = todayPrefix.take(7)
                    val todayRecords = allActiveRecords.filter { it.date == todayPrefix }
                    val monthRecords = allActiveRecords.filter { it.date.startsWith(monthPrefix) }

                    AdminDashboardData(
                        couriers = summaries,
                        rawCouriers = couriers,
                        records = records,
                        activeCourierCount = couriers.count { it.status == STATUS_ACTIVE },
                        totalActiveOrders = allActiveRecords.sumOf { it.orders },
                        totalActiveSalary = allActiveRecords.sumOf { it.salary },
                        totalActiveSalaryAdvance = allActiveRecords.sumOf { it.salaryAdvance },
                        todayOrders = todayRecords.sumOf { it.orders },
                        todaySalary = todayRecords.sumOf { it.salary },
                        todaySalaryAdvance = todayRecords.sumOf { it.salaryAdvance },
                        monthOrders = monthRecords.sumOf { it.orders },
                        monthSalary = monthRecords.sumOf { it.salary },
                        monthSalaryAdvance = monthRecords.sumOf { it.salaryAdvance },
                        lastUpdatedMillis = System.currentTimeMillis(),
                    )
                }.map<AdminDashboardData, UiState<AdminDashboardData>> { UiState.Success(it) }
                    .catch { error ->
                        val fsError = findFirestoreException(error)
                        if (error is CancellationException && fsError == null) throw error
                        emit(
                            UiState.Error(
                                userFriendlyFirestoreMessage(
                                    fsError ?: error,
                                    "Failed to load admin records."
                                )
                            )
                        )
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private var lastSyncedSignature: String = ""

    private fun syncStaleCourierUidsIfNeeded(
        couriers: List<Courier>,
        records: List<DailyRecord>,
    ) {
        val linkedById = couriers
            .mapNotNull { c -> c.linkedUid?.takeIf { it.isNotBlank() }?.let { c.idNumber to it } }
            .toMap()
        if (linkedById.isEmpty()) return

        val staleByUid = mutableMapOf<String, MutableList<String>>()
        for (record in records) {
            val expectedUid = linkedById[record.courierId] ?: continue
            if (record.courierUid != expectedUid) {
                staleByUid.getOrPut(expectedUid) { mutableListOf() }.add(record.id)
            }
        }
        if (staleByUid.isEmpty()) return

        val signature = staleByUid.entries
            .sortedBy { it.key }
            .joinToString("|") { "${it.key}:${it.value.sorted().joinToString(",")}" }
        if (signature == lastSyncedSignature) return
        lastSyncedSignature = signature

        viewModelScope.launch {
            staleByUid.forEach { (uid, ids) ->
                repository.syncCourierUidToRecords(ids, uid)
            }
        }
    }

    val courierDashboardState: StateFlow<UiState<CourierDashboardData>> =
        session.flatMapLatest { currentSession ->
            if (currentSession !is RoleSession.CourierSession) {
                flowOf(UiState.Loading)
            } else {
                combine(
                    repository.observeCourier(currentSession.courierId),
                    repository.observeCourierRecords(
                        courierId = currentSession.courierId,
                        courierUid = currentSession.courierUid,
                    ),
                    _refreshTick
                ) { courier, records, _ ->
                    val todayPrefix = currentDateIso()
                    val monthPrefix = todayPrefix.take(7)
                    val todayRecords = records.filter { it.date == todayPrefix }
                    val monthRecords = records.filter { it.date.startsWith(monthPrefix) }

                    CourierDashboardData(
                        courierName = courier?.name ?: currentSession.courierName,
                        isCourierActive = courier?.status == STATUS_ACTIVE,
                        records = records,
                        totalOrders = records.sumOf { it.orders },
                        totalSalary = records.sumOf { it.salary },
                        totalSalaryAdvance = records.sumOf { it.salaryAdvance },
                        todayOrders = todayRecords.sumOf { it.orders },
                        todaySalary = todayRecords.sumOf { it.salary },
                        todaySalaryAdvance = todayRecords.sumOf { it.salaryAdvance },
                        monthOrders = monthRecords.sumOf { it.orders },
                        monthSalary = monthRecords.sumOf { it.salary },
                        monthSalaryAdvance = monthRecords.sumOf { it.salaryAdvance },
                        lastUpdatedMillis = System.currentTimeMillis(),
                    )
                }.map<CourierDashboardData, UiState<CourierDashboardData>> { UiState.Success(it) }
                    .catch { error ->
                        val fsError = findFirestoreException(error)
                        if (error is CancellationException && fsError == null) throw error
                        emit(
                            UiState.Error(
                                userFriendlyFirestoreMessage(
                                    fsError ?: error,
                                    "Failed to load your daily records."
                                )
                            )
                        )
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val isOnline: StateFlow<Boolean> = repository.isOnline

    fun ensureOnline() {
        viewModelScope.launch {
            repository.ensureOnline()
        }
    }

    fun refreshNow() {
        viewModelScope.launch {
            _isRefreshing.value = true
            repository.ensureOnline()
            _refreshTick.value = System.currentTimeMillis()
            delay(350)
            _isRefreshing.value = false
        }
    }

    fun clearLoginError() {
        _loginError.value = null
    }

    fun clearActionFeedback() {
        _actionFeedback.value = null
    }

    private fun currentDateIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun loginAsAdmin(email: String, password: String) {
        _loginError.value = null
        val cleanEmail = email.trim()
        if (cleanEmail.isEmpty()) {
            _loginError.value = "Please enter your admin ID."
            return
        }
        if (password.isEmpty()) {
            _loginError.value = "Please enter your admin password."
            return
        }
        if (!SecurityUtils.verifyAdminCredentials(cleanEmail, password)) {
            _loginError.value = "Invalid admin ID or password."
            return
        }
        if (!isAuthorizedAdmin) {
            _loginError.value = "For live Admin sync across all phones, switch Google Cloud Sync to safamarwa.logistics@gmail.com."
            return
        }
        _session.value = RoleSession.Admin(email = userEmail ?: cleanEmail)
    }

    fun loginAsCourier(idNumber: String, password: String) {
        _loginError.value = null
        _loginLoading.value = true
        viewModelScope.launch {
            val result = repository.authenticateCourier(
                rawIdNumber = idNumber,
                password = password,
            )
            _loginLoading.value = false
            result.onSuccess { courier ->
                _session.value = RoleSession.CourierSession(
                    courierId = courier.idNumber,
                    courierName = courier.name,
                    courierUid = userUid,
                )
            }.onFailure { error ->
                _loginError.value = userFriendlyFirestoreMessage(error, "Courier login failed.")
            }
        }
    }

    fun registerCourier(
        idNumber: String,
        name: String,
        password: String,
        onSuccess: () -> Unit,
    ) {
        _actionLoading.value = true
        viewModelScope.launch {
            val result = repository.registerCourier(idNumber, name, password)
            _actionLoading.value = false
            result.onSuccess {
                _actionFeedback.value = "Courier ${idNumber.trim().uppercase()} saved & synced to all phones."
                onSuccess()
            }.onFailure { error ->
                _actionFeedback.value = userFriendlyFirestoreMessage(error, "Failed to register courier.")
            }
        }
    }

    fun updateCourier(
        courier: Courier,
        name: String,
        newPassword: String?,
        onSuccess: () -> Unit,
    ) {
        _actionLoading.value = true
        viewModelScope.launch {
            val result = repository.updateCourier(courier.idNumber, name, newPassword)
            _actionLoading.value = false
            result.onSuccess {
                val suffix = if (!newPassword.isNullOrEmpty()) " and password reset" else ""
                _actionFeedback.value = "Updated ${courier.idNumber}$suffix live on all phones."
                onSuccess()
            }.onFailure { error ->
                _actionFeedback.value = userFriendlyFirestoreMessage(error, "Failed to update courier.")
            }
        }
    }

    fun cancelCourierRegistration(courier: Courier) {
        _actionLoading.value = true
        viewModelScope.launch {
            val result = repository.updateCourierStatus(courier.idNumber, STATUS_CANCELLED)
            _actionLoading.value = false
            result.onSuccess {
                _actionFeedback.value = "Registration cancelled for ${courier.name} (${courier.idNumber})."
            }.onFailure { error ->
                _actionFeedback.value = userFriendlyFirestoreMessage(error, "Failed to cancel registration.")
            }
        }
    }

    fun reactivateCourierRegistration(courier: Courier) {
        _actionLoading.value = true
        viewModelScope.launch {
            val result = repository.updateCourierStatus(courier.idNumber, STATUS_ACTIVE)
            _actionLoading.value = false
            result.onSuccess {
                _actionFeedback.value = "Registration reactivated for ${courier.name} (${courier.idNumber})."
            }.onFailure { error ->
                _actionFeedback.value = userFriendlyFirestoreMessage(error, "Failed to reactivate registration.")
            }
        }
    }

    fun addDailyRecord(
        courier: Courier,
        date: String,
        ordersText: String,
        salaryText: String,
        salaryAdvanceText: String,
        notes: String?,
        onSuccess: () -> Unit,
    ) {
        val trimmedOrders = ordersText.trim()
        val trimmedSalary = salaryText.trim()
        val trimmedAdvance = salaryAdvanceText.trim()
        val advance = if (trimmedAdvance.isEmpty()) 0.0 else trimmedAdvance.toDoubleOrNull()
        val orders = if (trimmedOrders.isEmpty() && advance != null && advance > 0.0) 0L else trimmedOrders.toLongOrNull()
        val salary = if (trimmedSalary.isEmpty() && advance != null && advance > 0.0) 0.0 else trimmedSalary.toDoubleOrNull()
        if (orders == null || orders < 0L) {
            _actionFeedback.value = "Please enter a valid non-negative orders count."
            return
        }
        if (salary == null || salary < 0.0 || salary.isNaN() || salary.isInfinite()) {
            _actionFeedback.value = "Please enter a valid non-negative salary amount."
            return
        }
        if (advance == null || advance < 0.0 || advance.isNaN() || advance.isInfinite()) {
            _actionFeedback.value = "Please enter a valid non-negative salary advance amount."
            return
        }
        _actionLoading.value = true
        viewModelScope.launch {
            val result = repository.addDailyRecord(courier, date, orders, salary, advance, notes)
            _actionLoading.value = false
            result.onSuccess {
                _actionFeedback.value = "Daily record synced live for ${courier.name} ($date)."
                onSuccess()
            }.onFailure { error ->
                _actionFeedback.value = userFriendlyFirestoreMessage(error, "Failed to add daily record.")
            }
        }
    }

    fun addSalaryAdvance(
        courier: Courier,
        date: String,
        advanceText: String,
        notes: String?,
        onSuccess: () -> Unit,
    ) {
        val advance = advanceText.trim().toDoubleOrNull()
        if (advance == null || advance <= 0.0 || advance.isNaN() || advance.isInfinite()) {
            _actionFeedback.value = "Please enter a salary advance amount greater than 0."
            return
        }
        val effectiveNotes = notes?.trim()?.takeIf { it.isNotEmpty() } ?: "Salary advance"
        _actionLoading.value = true
        viewModelScope.launch {
            val result = repository.addDailyRecord(
                courier = courier,
                date = date,
                orders = 0L,
                salary = 0.0,
                salaryAdvance = advance,
                notes = effectiveNotes,
            )
            _actionLoading.value = false
            result.onSuccess {
                _actionFeedback.value = "Salary advance synced live for ${courier.name} ($date)."
                onSuccess()
            }.onFailure { error ->
                _actionFeedback.value = userFriendlyFirestoreMessage(error, "Failed to record salary advance.")
            }
        }
    }

    fun updateDailyRecord(
        record: DailyRecord,
        date: String,
        ordersText: String,
        salaryText: String,
        salaryAdvanceText: String,
        notes: String?,
        onSuccess: () -> Unit,
    ) {
        val trimmedOrders = ordersText.trim()
        val trimmedSalary = salaryText.trim()
        val trimmedAdvance = salaryAdvanceText.trim()
        val advance = if (trimmedAdvance.isEmpty()) 0.0 else trimmedAdvance.toDoubleOrNull()
        val orders = if (trimmedOrders.isEmpty()) 0L else trimmedOrders.toLongOrNull()
        val salary = if (trimmedSalary.isEmpty()) 0.0 else trimmedSalary.toDoubleOrNull()
        if (orders == null || orders < 0L) {
            _actionFeedback.value = "Please enter a valid non-negative orders count."
            return
        }
        if (salary == null || salary < 0.0 || salary.isNaN() || salary.isInfinite()) {
            _actionFeedback.value = "Please enter a valid non-negative salary amount."
            return
        }
        if (advance == null || advance < 0.0 || advance.isNaN() || advance.isInfinite()) {
            _actionFeedback.value = "Please enter a valid non-negative salary advance amount."
            return
        }
        _actionLoading.value = true
        viewModelScope.launch {
            val result = repository.updateDailyRecord(record.id, date, orders, salary, advance, notes)
            _actionLoading.value = false
            result.onSuccess {
                _actionFeedback.value = "Updated live for ${record.courierName} ($date)."
                onSuccess()
            }.onFailure { error ->
                _actionFeedback.value = userFriendlyFirestoreMessage(error, "Failed to update daily record.")
            }
        }
    }

    fun cancelDailyRecord(record: DailyRecord) {
        _actionLoading.value = true
        viewModelScope.launch {
            val result = repository.updateRecordStatus(record.id, STATUS_CANCELLED)
            _actionLoading.value = false
            result.onSuccess {
                _actionFeedback.value = "Cancelled entry for ${record.date} on all phones."
            }.onFailure { error ->
                _actionFeedback.value = userFriendlyFirestoreMessage(error, "Failed to cancel entry.")
            }
        }
    }

    fun restoreDailyRecord(record: DailyRecord) {
        _actionLoading.value = true
        viewModelScope.launch {
            val result = repository.updateRecordStatus(record.id, STATUS_ACTIVE)
            _actionLoading.value = false
            result.onSuccess {
                _actionFeedback.value = "Restored entry for ${record.date} on all phones."
            }.onFailure { error ->
                _actionFeedback.value = userFriendlyFirestoreMessage(error, "Failed to restore entry.")
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
