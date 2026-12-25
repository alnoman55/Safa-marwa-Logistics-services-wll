package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.Courier
import com.example.data.DailyRecord
import com.example.data.SecurityUtils
import com.example.ui.components.formatSalary
import com.example.ui.components.todayIsoDate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun RegisterCourierDialog(
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (idNumber: String, name: String, password: String) -> Unit,
) {
    var idNumber by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        title = { Text("Register New Courier") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Enter the courier's ID number, full name, and login password.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = idNumber,
                    onValueChange = {
                        idNumber = it
                        validationError = null
                    },
                    label = { Text("ID Number") },
                    placeholder = { Text("e.g. SM101") },
                    leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_courier_id_input")
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        validationError = null
                    },
                    label = { Text("Full Name") },
                    placeholder = { Text("e.g. Ahmed Ali") },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_courier_name_input")
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        validationError = null
                    },
                    label = { Text("Password") },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_courier_password_input")
                )

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanId = idNumber.trim().uppercase()
                    val cleanName = name.trim()
                    when {
                        !SecurityUtils.isValidCourierId(cleanId) ->
                            validationError = "ID must be 1–40 letters, numbers, '-' or '_'."
                        cleanName.length !in 2..80 ->
                            validationError = "Name must be 2–80 characters."
                        password.length !in 4..64 ->
                            validationError = "Password must be at least 4 characters."
                        else -> onSubmit(cleanId, cleanName, password)
                    }
                },
                enabled = !isLoading,
                modifier = Modifier.testTag("dialog_register_courier_confirm")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Register")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isLoading
            ) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddDailyRecordDialog(
    activeCouriers: List<Courier>,
    preselectedCourier: Courier?,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        courier: Courier,
        date: String,
        ordersText: String,
        salaryText: String,
        salaryAdvanceText: String,
        notes: String?,
    ) -> Unit,
) {
    var selectedCourier by remember(preselectedCourier, activeCouriers) {
        mutableStateOf(preselectedCourier ?: activeCouriers.firstOrNull())
    }
    var courierDropdownExpanded by remember { mutableStateOf(false) }

    var dateText by remember { mutableStateOf(todayIsoDate()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var ordersText by remember { mutableStateOf("") }
    var salaryText by remember { mutableStateOf("") }
    var salaryAdvanceText by remember { mutableStateOf("") }
    var notesText by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            dateText = fmt.format(Date(millis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Select")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        title = { Text("Add Daily Record") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (activeCouriers.isEmpty()) {
                    Text(
                        text = "No active couriers available. Register a courier first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    ExposedDropdownMenuBox(
                        expanded = courierDropdownExpanded,
                        onExpandedChange = { courierDropdownExpanded = !courierDropdownExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedCourier?.let { "${it.name} (${it.idNumber})" } ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Courier") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(
                                    expanded = courierDropdownExpanded
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("dialog_record_courier_picker")
                        )
                        ExposedDropdownMenu(
                            expanded = courierDropdownExpanded,
                            onDismissRequest = { courierDropdownExpanded = false }
                        ) {
                            activeCouriers.forEach { courier ->
                                DropdownMenuItem(
                                    text = { Text("${courier.name} (${courier.idNumber})") },
                                    onClick = {
                                        selectedCourier = courier
                                        courierDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = dateText,
                            onValueChange = {
                                dateText = it
                                validationError = null
                            },
                            label = { Text("Date (YYYY-MM-DD)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dialog_record_date_input")
                        )
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "Pick date"
                            )
                        }
                    }

                    OutlinedTextField(
                        value = ordersText,
                        onValueChange = {
                            ordersText = it
                            validationError = null
                        },
                        label = { Text("Orders") },
                        placeholder = { Text("e.g. 25") },
                        leadingIcon = { Icon(Icons.Rounded.Inventory2, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_record_orders_input")
                    )

                    OutlinedTextField(
                        value = salaryText,
                        onValueChange = {
                            salaryText = it
                            validationError = null
                        },
                        label = { Text("Salary") },
                        placeholder = { Text("e.g. 45.50") },
                        leadingIcon = { Icon(Icons.Rounded.Payments, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_record_salary_input")
                    )

                    OutlinedTextField(
                        value = salaryAdvanceText,
                        onValueChange = {
                            salaryAdvanceText = it
                            validationError = null
                        },
                        label = { Text("Salary Advance (optional)") },
                        placeholder = { Text("e.g. 10.00") },
                        leadingIcon = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_record_advance_input")
                    )

                    val previewSalary = salaryText.trim().toDoubleOrNull() ?: 0.0
                    val previewAdvance = salaryAdvanceText.trim().toDoubleOrNull() ?: 0.0
                    if (previewSalary > 0.0 || previewAdvance > 0.0) {
                        NetSalaryPreviewStrip(
                            salary = previewSalary,
                            salaryAdvance = previewAdvance
                        )
                    }

                    OutlinedTextField(
                        value = notesText,
                        onValueChange = {
                            notesText = it
                            validationError = null
                        },
                        label = { Text("Notes (optional)") },
                        leadingIcon = { Icon(Icons.Rounded.Notes, contentDescription = null) },
                        maxLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_record_notes_input")
                    )
                }

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = selectedCourier
                    val trimmedOrders = ordersText.trim()
                    val trimmedSalary = salaryText.trim()
                    val trimmedAdvance = salaryAdvanceText.trim()
                    val advance = if (trimmedAdvance.isEmpty()) 0.0 else trimmedAdvance.toDoubleOrNull()
                    val orders = if (trimmedOrders.isEmpty() && advance != null && advance > 0.0) 0L else trimmedOrders.toLongOrNull()
                    val salary = if (trimmedSalary.isEmpty() && advance != null && advance > 0.0) 0.0 else trimmedSalary.toDoubleOrNull()
                    when {
                        target == null -> validationError = "Please select a courier."
                        !SecurityUtils.isValidDateString(dateText.trim()) ->
                            validationError = "Date must match YYYY-MM-DD."
                        advance == null || advance !in 0.0..10_000_000.0 || advance.isNaN() || advance.isInfinite() ->
                            validationError = "Enter a valid non-negative salary advance."
                        orders == null || orders !in 0L..100_000L ->
                            validationError = "Orders must be between 0 and 100,000."
                        salary == null || salary !in 0.0..10_000_000.0 || salary.isNaN() || salary.isInfinite() ->
                            validationError = "Enter a valid non-negative salary."
                        notesText.trim().length > 200 ->
                            validationError = "Notes cannot exceed 200 characters."
                        else -> onSubmit(
                            target,
                            dateText.trim(),
                            if (trimmedOrders.isEmpty()) "0" else trimmedOrders,
                            if (trimmedSalary.isEmpty()) "0" else trimmedSalary,
                            if (trimmedAdvance.isEmpty()) "0" else trimmedAdvance,
                            notesText.trim().takeIf { it.isNotEmpty() }
                        )
                    }
                },
                enabled = !isLoading && activeCouriers.isNotEmpty(),
                modifier = Modifier.testTag("dialog_add_record_confirm")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Save Entry")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isLoading
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    isDestructive: Boolean,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isLoading,
                colors = if (isDestructive) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                }
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isLoading
            ) {
                Text("Keep")
            }
        }
    )
}

@Composable
fun EditCourierDialog(
    courier: Courier,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (name: String, newPassword: String?) -> Unit,
) {
    var name by remember(courier.idNumber) { mutableStateOf(courier.name) }
    var newPassword by remember(courier.idNumber) { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        title = { Text("Edit Courier • ${courier.idNumber}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Update display name or optionally enter a new login password.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        validationError = null
                    },
                    label = { Text("Full Name") },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_edit_courier_name_input")
                )

                OutlinedTextField(
                    value = newPassword,
                    onValueChange = {
                        newPassword = it
                        validationError = null
                    },
                    label = { Text("New Password (optional)") },
                    placeholder = { Text("Leave blank to keep current") },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_edit_courier_password_input")
                )

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    when {
                        cleanName.length !in 2..80 ->
                            validationError = "Name must be 2–80 characters."
                        newPassword.isNotEmpty() && newPassword.length !in 4..64 ->
                            validationError = "New password must be 4–64 characters."
                        else -> onSubmit(cleanName, newPassword.takeIf { it.isNotEmpty() })
                    }
                },
                enabled = !isLoading,
                modifier = Modifier.testTag("dialog_edit_courier_confirm")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Save Changes")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isLoading
            ) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditDailyRecordDialog(
    record: DailyRecord,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        date: String,
        ordersText: String,
        salaryText: String,
        salaryAdvanceText: String,
        notes: String?,
    ) -> Unit,
) {
    var dateText by remember(record.id) { mutableStateOf(record.date) }
    var showDatePicker by remember { mutableStateOf(false) }
    var ordersText by remember(record.id) { mutableStateOf(record.orders.toString()) }
    var salaryText by remember(record.id) { mutableStateOf(record.salary.toString()) }
    var salaryAdvanceText by remember(record.id) {
        mutableStateOf(if (record.salaryAdvance == 0.0) "" else record.salaryAdvance.toString())
    }
    var notesText by remember(record.id) { mutableStateOf(record.notes.orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            dateText = fmt.format(Date(millis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Select")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        title = { Text("Edit Entry • ${record.courierId}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = record.courierName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = {
                            dateText = it
                            validationError = null
                        },
                        label = { Text("Date (YYYY-MM-DD)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dialog_edit_record_date_input")
                    )
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = "Pick date"
                        )
                    }
                }

                OutlinedTextField(
                    value = ordersText,
                    onValueChange = {
                        ordersText = it
                        validationError = null
                    },
                    label = { Text("Orders") },
                    leadingIcon = { Icon(Icons.Rounded.Inventory2, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_edit_record_orders_input")
                )

                OutlinedTextField(
                    value = salaryText,
                    onValueChange = {
                        salaryText = it
                        validationError = null
                    },
                    label = { Text("Salary") },
                    leadingIcon = { Icon(Icons.Rounded.Payments, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_edit_record_salary_input")
                )

                OutlinedTextField(
                    value = salaryAdvanceText,
                    onValueChange = {
                        salaryAdvanceText = it
                        validationError = null
                    },
                    label = { Text("Salary Advance (optional)") },
                    placeholder = { Text("e.g. 10.00") },
                    leadingIcon = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_edit_record_advance_input")
                )

                val previewSalary = salaryText.trim().toDoubleOrNull() ?: 0.0
                val previewAdvance = salaryAdvanceText.trim().toDoubleOrNull() ?: 0.0
                if (previewSalary > 0.0 || previewAdvance > 0.0) {
                    NetSalaryPreviewStrip(
                        salary = previewSalary,
                        salaryAdvance = previewAdvance
                    )
                }

                OutlinedTextField(
                    value = notesText,
                    onValueChange = {
                        notesText = it
                        validationError = null
                    },
                    label = { Text("Notes (optional)") },
                    leadingIcon = { Icon(Icons.Rounded.Notes, contentDescription = null) },
                    maxLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_edit_record_notes_input")
                )

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedOrders = ordersText.trim()
                    val trimmedSalary = salaryText.trim()
                    val trimmedAdvance = salaryAdvanceText.trim()
                    val orders = if (trimmedOrders.isEmpty()) 0L else trimmedOrders.toLongOrNull()
                    val salary = if (trimmedSalary.isEmpty()) 0.0 else trimmedSalary.toDoubleOrNull()
                    val advance = if (trimmedAdvance.isEmpty()) 0.0 else trimmedAdvance.toDoubleOrNull()
                    when {
                        !SecurityUtils.isValidDateString(dateText.trim()) ->
                            validationError = "Date must match YYYY-MM-DD."
                        orders == null || orders !in 0L..100_000L ->
                            validationError = "Orders must be between 0 and 100,000."
                        salary == null || salary !in 0.0..10_000_000.0 || salary.isNaN() || salary.isInfinite() ->
                            validationError = "Enter a valid non-negative salary."
                        advance == null || advance !in 0.0..10_000_000.0 || advance.isNaN() || advance.isInfinite() ->
                            validationError = "Enter a valid non-negative salary advance."
                        notesText.trim().length > 200 ->
                            validationError = "Notes cannot exceed 200 characters."
                        else -> onSubmit(
                            dateText.trim(),
                            if (trimmedOrders.isEmpty()) "0" else trimmedOrders,
                            if (trimmedSalary.isEmpty()) "0" else trimmedSalary,
                            if (trimmedAdvance.isEmpty()) "0" else trimmedAdvance,
                            notesText.trim().takeIf { it.isNotEmpty() }
                        )
                    }
                },
                enabled = !isLoading,
                modifier = Modifier.testTag("dialog_edit_record_confirm")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Save Entry")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isLoading
            ) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSalaryAdvanceDialog(
    activeCouriers: List<Courier>,
    preselectedCourier: Courier?,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (courier: Courier, date: String, advanceText: String, notes: String?) -> Unit,
) {
    var selectedCourier by remember(preselectedCourier, activeCouriers) {
        mutableStateOf(preselectedCourier ?: activeCouriers.firstOrNull())
    }
    var courierDropdownExpanded by remember { mutableStateOf(false) }

    var dateText by remember { mutableStateOf(todayIsoDate()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var advanceText by remember { mutableStateOf("") }
    var notesText by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            dateText = fmt.format(Date(millis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Select")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        title = { Text("Add Salary Advance") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (activeCouriers.isEmpty()) {
                    Text(
                        text = "No active couriers available. Register a courier first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Text(
                        text = "Record an advance payment deducted from the courier's net salary.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    ExposedDropdownMenuBox(
                        expanded = courierDropdownExpanded,
                        onExpandedChange = { courierDropdownExpanded = !courierDropdownExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedCourier?.let { "${it.name} (${it.idNumber})" } ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Courier") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(
                                    expanded = courierDropdownExpanded
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("dialog_advance_courier_picker")
                        )
                        ExposedDropdownMenu(
                            expanded = courierDropdownExpanded,
                            onDismissRequest = { courierDropdownExpanded = false }
                        ) {
                            activeCouriers.forEach { courier ->
                                DropdownMenuItem(
                                    text = { Text("${courier.name} (${courier.idNumber})") },
                                    onClick = {
                                        selectedCourier = courier
                                        courierDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = dateText,
                            onValueChange = {
                                dateText = it
                                validationError = null
                            },
                            label = { Text("Date (YYYY-MM-DD)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dialog_advance_date_input")
                        )
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "Pick date"
                            )
                        }
                    }

                    OutlinedTextField(
                        value = advanceText,
                        onValueChange = {
                            advanceText = it
                            validationError = null
                        },
                        label = { Text("Salary Advance Amount") },
                        placeholder = { Text("e.g. 50.00") },
                        leadingIcon = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_advance_amount_input")
                    )

                    OutlinedTextField(
                        value = notesText,
                        onValueChange = {
                            notesText = it
                            validationError = null
                        },
                        label = { Text("Reason / Notes (optional)") },
                        placeholder = { Text("e.g. Mid-month advance") },
                        leadingIcon = { Icon(Icons.Rounded.Notes, contentDescription = null) },
                        maxLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_advance_notes_input")
                    )
                }

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = selectedCourier
                    val amount = advanceText.trim().toDoubleOrNull()
                    when {
                        target == null -> validationError = "Please select a courier."
                        !SecurityUtils.isValidDateString(dateText.trim()) ->
                            validationError = "Date must match YYYY-MM-DD."
                        amount == null || amount <= 0.0 || amount > 10_000_000.0 || amount.isNaN() || amount.isInfinite() ->
                            validationError = "Enter an advance amount greater than 0."
                        notesText.trim().length > 200 ->
                            validationError = "Notes cannot exceed 200 characters."
                        else -> onSubmit(
                            target,
                            dateText.trim(),
                            advanceText.trim(),
                            notesText.trim().takeIf { it.isNotEmpty() }
                        )
                    }
                },
                enabled = !isLoading && activeCouriers.isNotEmpty(),
                modifier = Modifier.testTag("dialog_add_advance_confirm")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Save Advance")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isLoading
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun NetSalaryPreviewStrip(
    salary: Double,
    salaryAdvance: Double,
) {
    val net = salary - salaryAdvance
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Net Payable",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = formatSalary(net),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (net < 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        }
    }
}
