package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val STATUS_ACTIVE = "active"
const val STATUS_CANCELLED = "cancelled"

@Keep
@IgnoreExtraProperties
data class Courier(
    @DocumentId
    val id: String = "",
    val idNumber: String = "",
    val name: String = "",
    val passwordSalt: String = "",
    val passwordHash: String = "",
    val status: String = STATUS_ACTIVE,
    val linkedUid: String? = null,
    val createdByUid: String = "",
    @ServerTimestamp
    val createdAt: Timestamp? = null,
    @ServerTimestamp
    val updatedAt: Timestamp? = null,
) {
    val activeStatus: Boolean
        get() = status == STATUS_ACTIVE
}

@Keep
@IgnoreExtraProperties
data class DailyRecord(
    @DocumentId
    val id: String = "",
    val courierId: String = "",
    val courierUid: String = "",
    val courierName: String = "",
    val date: String = "",
    val orders: Long = 0L,
    val salary: Double = 0.0,
    val salaryAdvance: Double = 0.0,
    val notes: String? = null,
    val status: String = STATUS_ACTIVE,
    val createdByUid: String = "",
    @ServerTimestamp
    val createdAt: Timestamp? = null,
    @ServerTimestamp
    val updatedAt: Timestamp? = null,
) {
    val activeStatus: Boolean
        get() = status == STATUS_ACTIVE
    val netSalary: Double
        get() = salary - salaryAdvance
}

data class CourierSummary(
    val courier: Courier,
    val totalOrders: Long,
    val totalSalary: Double,
    val totalSalaryAdvance: Double = 0.0,
    val activeRecordCount: Int,
) {
    val netSalary: Double
        get() = totalSalary - totalSalaryAdvance
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
