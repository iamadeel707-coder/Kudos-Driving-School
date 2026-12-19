package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationSearching
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AllocationEngine
import com.example.data.model.AllocationHistory
import com.example.data.model.DutyStatus
import com.example.data.model.Employee
import com.example.data.model.Inquiry
import com.example.data.model.InquiryStatus
import com.example.data.model.LiveLocation
import com.example.data.model.ServiceArea
import com.example.data.model.TransmissionType
import com.example.data.model.UiState
import com.example.data.remote.DeliveryStatus
import com.example.data.remote.DispatchDeliveryReport
import com.example.data.remote.DispatchMessageFormatter
import com.example.data.remote.InstructorMessagingService
import com.example.data.remote.ValidatedPostcode
import com.example.ui.components.InquiryStatusBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimeShort
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.DispatchAmber
import com.example.ui.theme.DispatchAmberContainer
import com.example.ui.theme.KudosBlack
import com.example.ui.theme.KudosYellow
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SignalGreenContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateInquirySheet(
    postcodeState: UiState<ValidatedPostcode>?,
    isBusy: Boolean,
    onValidatePostcode: (String) -> Unit,
    onClearPostcode: () -> Unit,
    onSubmit: (
        studentName: String,
        phone: String,
        address: String,
        validated: ValidatedPostcode,
        area: ServiceArea,
        notes: String,
        urgent: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var studentName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var postcode by remember { mutableStateOf("") }
    var area by remember { mutableStateOf(ServiceArea.BIRMINGHAM) }
    var notes by remember { mutableStateOf("") }
    var urgent by remember { mutableStateOf(false) }

    val validated = (postcodeState as? UiState.Success)?.data
    LaunchedEffect(validated) {
        if (validated != null) {
            postcode = validated.formattedPostcode
            area = validated.suggestedArea
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Create New Inquiry", style = MaterialTheme.typography.headlineSmall)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close")
                }
            }
            Text(
                text = "Postcode coordinates are fetched automatically from free postcodes.io, then offered to the nearest online instructor with fresh GPS.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = studentName,
                onValueChange = { studentName = it },
                label = { Text("Student full name") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth().testTag("inquiry_student_name_input")
            )

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Phone number") },
                placeholder = { Text("e.g. 07700 900123") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth().testTag("inquiry_phone_input")
            )

            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Full address") },
                placeholder = { Text("Street name and area") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("inquiry_address_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = postcode,
                    onValueChange = {
                        postcode = it.uppercase()
                        if (postcodeState != null) onClearPostcode()
                    },
                    label = { Text("UK postcode") },
                    placeholder = { Text("B15 2TT / SW15 2PU") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.weight(1f).testTag("inquiry_postcode_input")
                )
                Button(
                    onClick = { onValidatePostcode(postcode) },
                    enabled = postcode.trim().length >= 5 && postcodeState !is UiState.Loading,
                    modifier = Modifier.height(52.dp).testTag("validate_postcode_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (postcodeState is UiState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Filled.LocationSearching, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Validate")
                    }
                }
            }

            when (postcodeState) {
                is UiState.Success -> {
                    val v = postcodeState.data
                    Surface(
                        color = SignalGreenContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = SignalGreen)
                            Column {
                                Text(
                                    text = "${v.formattedPostcode} · ${v.adminDistrict}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SignalGreen
                                )
                                Text(
                                    text = String.format(java.util.Locale.UK, "Lat %.5f, Lng %.5f", v.latitude, v.longitude),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SignalGreen
                                )
                            }
                        }
                    }
                }
                is UiState.Error -> {
                    Surface(
                        color = AlertRedContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = AlertRed)
                            Text(
                                text = postcodeState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = AlertRed
                            )
                        }
                    }
                }
                else -> {}
            }

            Text("Area", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ServiceArea.entries.forEach { option ->
                    FilterChip(
                        selected = area == option,
                        onClick = { area = option },
                        label = { Text(option.displayName) }
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Additional notes (optional)") },
                placeholder = { Text("Transmission preference, availability, test date…") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("inquiry_notes_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Mark as Urgent", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Displays a red marker on the live map dashboard",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = urgent, onCheckedChange = { urgent = it })
            }

            val canSubmit = studentName.trim().length >= 2 &&
                phone.trim().length >= 5 &&
                address.trim().length >= 3 &&
                validated != null &&
                !isBusy

            Button(
                onClick = {
                    if (validated != null) {
                        onSubmit(studentName, phone, address, validated, area, notes, urgent)
                    }
                },
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("submit_inquiry_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Create & Auto-Allocate Nearest Instructor")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditEmployeeSheet(
    existing: Employee?,
    isBusy: Boolean,
    onSave: (
        existingId: String?,
        fullName: String,
        email: String,
        phone: String,
        area: ServiceArea,
        transmission: TransmissionType,
        vehicleReg: String,
        active: Boolean,
        shiftStart: Long,
        shiftEnd: Long
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var fullName by remember { mutableStateOf(existing?.fullName.orEmpty()) }
    var email by remember { mutableStateOf(existing?.email.orEmpty()) }
    var phone by remember { mutableStateOf(existing?.phone.orEmpty()) }
    var vehicleReg by remember { mutableStateOf(existing?.vehicleReg.orEmpty()) }
    var area by remember { mutableStateOf(existing?.parsedArea ?: ServiceArea.BIRMINGHAM) }
    var transmission by remember { mutableStateOf(existing?.parsedTransmission ?: TransmissionType.BOTH) }
    var active by remember { mutableStateOf(existing?.active ?: true) }
    var shiftStart by remember { mutableStateOf((existing?.shiftStartHour ?: 8L).toString()) }
    var shiftEnd by remember { mutableStateOf((existing?.shiftEndHour ?: 20L).toString()) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (existing == null) "Add Instructor Account" else "Edit Instructor",
                    style = MaterialTheme.typography.headlineSmall
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close")
                }
            }

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text("Full name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("employee_name_input")
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Google account email") },
                placeholder = { Text("instructor@gmail.com") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth().testTag("employee_email_input")
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Phone number") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth().testTag("employee_phone_input")
            )
            OutlinedTextField(
                value = vehicleReg,
                onValueChange = { vehicleReg = it.uppercase() },
                label = { Text("Car registration (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Assigned Area", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ServiceArea.entries.forEach { option ->
                    FilterChip(
                        selected = area == option,
                        onClick = { area = option },
                        label = { Text(option.displayName, maxLines = 1, softWrap = false) }
                    )
                }
            }

            Text("Transmission", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TransmissionType.entries.forEach { option ->
                    FilterChip(
                        selected = transmission == option,
                        onClick = { transmission = option },
                        label = { Text(option.displayName, maxLines = 1, softWrap = false) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = shiftStart,
                    onValueChange = { shiftStart = it.filter(Char::isDigit).take(2) },
                    label = { Text("Shift start (0-23h)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = shiftEnd,
                    onValueChange = { shiftEnd = it.filter(Char::isDigit).take(2) },
                    label = { Text("Shift end (0-24h)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }

            if (existing != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Account active", style = MaterialTheme.typography.titleSmall)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }

            Button(
                onClick = {
                    onSave(
                        existing?.id,
                        fullName,
                        email,
                        phone,
                        area,
                        transmission,
                        vehicleReg,
                        active,
                        shiftStart.toLongOrNull() ?: 8L,
                        shiftEnd.toLongOrNull() ?: 20L
                    )
                },
                enabled = fullName.trim().length >= 2 && email.contains("@") && phone.trim().length >= 5 && !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_employee_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(if (existing == null) "Add Instructor" else "Save Changes")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InquiryDetailSheet(
    inquiry: Inquiry,
    employees: List<Employee>,
    locations: List<LiveLocation>,
    history: List<AllocationHistory>,
    timeoutMinutes: Long,
    isBusy: Boolean,
    onAutoAllocate: () -> Unit,
    onManualReassign: (Employee) -> Unit,
    onResendInstructions: (Employee) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showReassignList by remember { mutableStateOf(false) }
    val itemHistory = remember(history, inquiry.id) {
        history.filter { it.inquiryId == inquiry.id }
    }
    val locByEmp = remember(locations) { locations.associateBy { it.employeeId } }
    val targetEmployee = remember(employees, inquiry.assignedEmployeeId, inquiry.offeredEmployeeId) {
        val targetId = inquiry.assignedEmployeeId.ifBlank { inquiry.offeredEmployeeId }
        if (targetId.isNotBlank()) employees.firstOrNull { it.id == targetId } else null
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(inquiry.studentName, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${inquiry.postcode} · ${inquiry.parsedArea.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                InquiryStatusBadge(inquiry.parsedStatus, inquiry.urgent)
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Phone: ${inquiry.phone}", style = MaterialTheme.typography.bodyMedium)
                    Text("Address: ${inquiry.address}", style = MaterialTheme.typography.bodyMedium)
                    if (inquiry.notes.isNotBlank()) {
                        Text("Notes: ${inquiry.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        String.format(java.util.Locale.UK, "Coordinates: %.5f, %.5f", inquiry.latitude, inquiry.longitude),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (inquiry.assignedEmployeeName.isNotBlank()) {
                        Text(
                            "Assigned to: ${inquiry.assignedEmployeeName} (${AllocationEngine.formatDistance(inquiry.distanceKm)})",
                            style = MaterialTheme.typography.titleSmall,
                            color = SignalGreen
                        )
                    } else if (inquiry.offeredEmployeeId.isNotBlank()) {
                        val offered = employees.firstOrNull { it.id == inquiry.offeredEmployeeId }
                        Text(
                            "Currently offered to: ${offered?.fullName ?: inquiry.offeredEmployeeId} (${AllocationEngine.formatDistance(inquiry.distanceKm)})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (inquiry.parsedStatus != InquiryStatus.COMPLETED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            onAutoAllocate()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Auto Nearest")
                    }
                    OutlinedButton(
                        onClick = { showReassignList = !showReassignList },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reassign")
                    }
                }
            }

            if (showReassignList) {
                Text("Select Instructor to Reassign", style = MaterialTheme.typography.titleSmall)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    employees.filter { it.active }.sortedBy { emp ->
                        val loc = locByEmp[emp.id]
                        if (loc != null) AllocationEngine.haversineKm(inquiry.latitude, inquiry.longitude, loc.latitude, loc.longitude)
                        else 999.0
                    }.forEach { emp ->
                        val loc = locByEmp[emp.id]
                        val distLabel = if (loc != null) {
                            AllocationEngine.formatDistance(
                                AllocationEngine.haversineKm(inquiry.latitude, inquiry.longitude, loc.latitude, loc.longitude)
                            )
                        } else "No GPS"
                        Surface(
                            onClick = {
                                onManualReassign(emp)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(emp.fullName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${emp.parsedArea.displayName} · ${if (emp.parsedDutyStatus == DutyStatus.ONLINE) "Online" else "Offline"} · $distLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text("Offer", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            if (targetEmployee != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Notify ${targetEmployee.fullName}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${targetEmployee.phone} · ${targetEmployee.email}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { onResendInstructions(targetEmployee) },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KudosYellow,
                                contentColor = KudosBlack
                            ),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Resend Auto-Send", maxLines = 1, softWrap = false)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val msg = DispatchMessageFormatter.buildWhatsAppText(
                                        targetEmployee, inquiry, inquiry.distanceKm, timeoutMinutes
                                    )
                                    InstructorMessagingService.openWhatsAppChat(context, targetEmployee.phone, msg)
                                },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Filled.Forum, contentDescription = null, tint = SignalGreen, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("WhatsApp", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = {
                                    val subj = DispatchMessageFormatter.buildEmailSubject(inquiry)
                                    val body = DispatchMessageFormatter.buildEmailBody(
                                        targetEmployee, inquiry, inquiry.distanceKm, timeoutMinutes
                                    )
                                    InstructorMessagingService.openGmailCompose(context, targetEmployee.email, subj, body)
                                },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Gmail", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }

            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text("Allocation History (${itemHistory.size})", style = MaterialTheme.typography.titleSmall)
            }
            if (itemHistory.isEmpty()) {
                Text("No audit records yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                itemHistory.forEach { entry ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                entry.parsedAction.displayName + if (entry.employeeName.isNotBlank()) " · ${entry.employeeName}" else "",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(formatTimeShort(entry.createdAt), style = MaterialTheme.typography.labelSmall)
                        }
                        Text(entry.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeliveryStatusSheet(
    report: DispatchDeliveryReport,
    isBusy: Boolean = false,
    onConnectGmail: () -> Unit,
    onRetryEmail: () -> Unit = {},
    onOpenWhatsApp: () -> Unit,
    onOpenGmail: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Instructor Leads", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${report.employeeName} · ${report.inquiryPostcode}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close")
                }
            }

            // WhatsApp Card
            ChannelDeliveryCard(
                title = "WhatsApp (${report.employeePhone})",
                resultStatus = report.whatsappResult.status,
                message = report.whatsappResult.message,
                primaryLabel = if (report.whatsappResult.status == DeliveryStatus.SENT) "Open Chat" else "WhatsApp",
                onPrimaryClick = onOpenWhatsApp
            )

            // Gmail Card
            val isGmailDisabled = report.emailResult.message.contains("disabled", ignoreCase = true)
            ChannelDeliveryCard(
                title = "Gmail (${report.employeeEmail})",
                resultStatus = report.emailResult.status,
                message = report.emailResult.message,
                primaryLabel = if (report.emailResult.status == DeliveryStatus.NEEDS_AUTH) "Connect" else "Open Gmail",
                onPrimaryClick = if (report.emailResult.status == DeliveryStatus.NEEDS_AUTH) onConnectGmail else onOpenGmail,
                secondaryLabel = when {
                    isGmailDisabled -> "Enable API"
                    report.emailResult.status == DeliveryStatus.FAILED -> "Retry"
                    else -> null
                },
                onSecondaryClick = when {
                    isGmailDisabled -> { { InstructorMessagingService.openEnableGmailApiConsole(context); Unit } }
                    report.emailResult.status == DeliveryStatus.FAILED -> onRetryEmail
                    else -> null
                },
                secondaryEnabled = isGmailDisabled || !isBusy
            )

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Done", maxLines = 1)
            }
        }
    }
}

@Composable
private fun ChannelDeliveryCard(
    title: String,
    resultStatus: DeliveryStatus,
    message: String,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    secondaryLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
    secondaryEnabled: Boolean = true
) {
    val (label, bg, fg) = when (resultStatus) {
        DeliveryStatus.SENT -> Triple("Sent", SignalGreenContainer, SignalGreen)
        DeliveryStatus.NEEDS_AUTH -> Triple("Sign-in Needed", DispatchAmberContainer, DispatchAmber)
        DeliveryStatus.NOT_CONFIGURED -> Triple("Tap to Send", DispatchAmberContainer, DispatchAmber)
        DeliveryStatus.FAILED -> Triple("Failed", AlertRedContainer, AlertRed)
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                StatusPill(label = label, containerColor = bg, contentColor = fg, dotColor = fg)
            }
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onPrimaryClick,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(primaryLabel, maxLines = 1, softWrap = false)
                }
                if (secondaryLabel != null && onSecondaryClick != null) {
                    Button(
                        onClick = onSecondaryClick,
                        enabled = secondaryEnabled,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KudosYellow,
                            contentColor = KudosBlack
                        ),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(secondaryLabel, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}
