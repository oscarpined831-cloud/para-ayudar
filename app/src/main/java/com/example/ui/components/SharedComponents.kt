package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessAlarm
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DoseTime
import com.example.data.local.MedicationEntity
import com.example.data.local.MedicationScheduler
import com.example.ui.MedicationDraft

@Composable
fun FirebaseRequiredNotice(
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("firebase_required_notice"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = stringResource(R.string.firebase_notice_title),
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.firebase_notice_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = stringResource(R.string.firebase_notice_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MedicationEditorSheet(
    initialDraft: MedicationDraft,
    onDismiss: () -> Unit,
    onSave: (MedicationDraft) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(initialDraft) { mutableStateOf(initialDraft.name) }
    var doseAmount by remember(initialDraft) { mutableStateOf(initialDraft.doseAmount) }
    var intervalHours by remember(initialDraft) { mutableIntStateOf(initialDraft.intervalHours) }
    var firstHour by remember(initialDraft) { mutableIntStateOf(initialDraft.firstDoseHour) }
    var firstMinute by remember(initialDraft) { mutableIntStateOf(initialDraft.firstDoseMinute) }
    var totalDosesText by remember(initialDraft) { mutableStateOf(initialDraft.totalDoses.toString()) }
    var remainingDosesText by remember(initialDraft) { mutableStateOf(initialDraft.remainingDoses.toString()) }
    var packageDosesText by remember(initialDraft) {
        mutableStateOf(
            if (initialDraft.packageDoses > 0) initialDraft.packageDoses.toString()
            else initialDraft.totalDoses.toString()
        )
    }
    var remindersEnabled by remember(initialDraft) { mutableStateOf(initialDraft.remindersEnabled) }
    var notes by remember(initialDraft) { mutableStateOf(initialDraft.notes) }
    var showTimePicker by remember { mutableStateOf(false) }

    val parsedTotal = totalDosesText.toIntOrNull()?.coerceIn(1, 500) ?: 1
    val parsedRemaining = if (initialDraft.id == 0L) {
        parsedTotal
    } else {
        remainingDosesText.toIntOrNull()?.coerceIn(0, parsedTotal) ?: parsedTotal
    }
    val parsedPackage = packageDosesText.toIntOrNull()?.coerceIn(0, 1000) ?: parsedTotal

    val previewTimes = remember(firstHour, firstMinute, intervalHours) {
        MedicationScheduler.calculateDailyTimes(firstHour, firstMinute, intervalHours)
    }
    val previewEndDate = remember(parsedRemaining, intervalHours) {
        val endMillis = MedicationScheduler.calculateEndEpochMillis(
            startEpochMillis = System.currentTimeMillis(),
            remainingDoses = parsedRemaining,
            intervalHours = intervalHours,
            lastTakenEpochMillis = null
        )
        MedicationScheduler.formatEndDate(endMillis)
    }
    val previewBalance = remember(parsedTotal, parsedPackage) {
        MedicationScheduler.formatStockBalance(parsedTotal, parsedPackage)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (initialDraft.id == 0L) {
                    stringResource(R.string.form_title_new)
                } else {
                    stringResource(R.string.form_title_edit)
                },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.field_med_name)) },
                placeholder = { Text(stringResource(R.string.field_med_name_placeholder)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_med_name"),
                shape = RoundedCornerShape(14.dp)
            )

            OutlinedTextField(
                value = doseAmount,
                onValueChange = { doseAmount = it },
                label = { Text(stringResource(R.string.field_dose_amount)) },
                placeholder = { Text(stringResource(R.string.field_dose_amount_placeholder)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_med_dose"),
                shape = RoundedCornerShape(14.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.field_interval_hours),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(4, 6, 8, 12, 24, 48).forEach { hours ->
                        FilterChip(
                            selected = intervalHours == hours,
                            onClick = { intervalHours = hours },
                            label = { Text(if (hours == 24) "24 h (1/día)" else "Cada $hours h") },
                            modifier = Modifier.testTag("chip_interval_$hours")
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = { showTimePicker = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("button_pick_first_time"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = stringResource(R.string.field_first_time),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Primera toma: ${DoseTime(firstHour, firstMinute).format24h()}",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = totalDosesText,
                    onValueChange = { value ->
                        if (value.all { it.isDigit() } && value.length <= 3) {
                            totalDosesText = value
                        }
                    },
                    label = { Text(stringResource(R.string.field_total_doses)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_total_doses"),
                    shape = RoundedCornerShape(14.dp)
                )

                OutlinedTextField(
                    value = packageDosesText,
                    onValueChange = { value ->
                        if (value.all { it.isDigit() } && value.length <= 3) {
                            packageDosesText = value
                        }
                    },
                    label = { Text(stringResource(R.string.field_package_doses)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_package_doses"),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            if (initialDraft.id != 0L) {
                OutlinedTextField(
                    value = remainingDosesText,
                    onValueChange = { value ->
                        if (value.all { it.isDigit() } && value.length <= 3) {
                            remainingDosesText = value
                        }
                    },
                    label = { Text(stringResource(R.string.field_remaining_doses)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_remaining_doses"),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.label_notes)) },
                placeholder = { Text(stringResource(R.string.field_notes_placeholder)) },
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_med_notes"),
                shape = RoundedCornerShape(14.dp)
            )

            // Live Schedule & Stock Balance Preview Box
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.form_preview_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        previewTimes.forEach { doseTime ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Text(
                                    text = doseTime.format24h(),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Termina aprox.: $previewEndDate",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Faltan $parsedRemaining dosis",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = previewBalance,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (parsedPackage < parsedTotal) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("button_cancel_med"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        onSave(
                            MedicationDraft(
                                id = initialDraft.id,
                                name = name,
                                doseAmount = doseAmount,
                                intervalHours = intervalHours,
                                firstDoseHour = firstHour,
                                firstDoseMinute = firstMinute,
                                totalDoses = parsedTotal,
                                remainingDoses = parsedRemaining,
                                packageDoses = parsedPackage,
                                remindersEnabled = remindersEnabled,
                                notes = notes
                            )
                        )
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp)
                        .testTag("button_save_med"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = firstHour,
            initialMinute = firstMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(stringResource(R.string.field_first_time)) },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        firstHour = timePickerState.hour
                        firstMinute = timePickerState.minute
                        showTimePicker = false
                    },
                    modifier = Modifier.testTag("button_confirm_time")
                ) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
fun AlarmSchedulePickerDialog(
    medication: MedicationEntity,
    onDismiss: () -> Unit,
    onSelectTimeForAlarm: (DoseTime) -> Unit
) {
    val dailyTimes = remember(medication) {
        MedicationScheduler.calculateDailyTimes(
            firstHour = medication.firstDoseHour,
            firstMinute = medication.firstDoseMinute,
            intervalHours = medication.intervalHours
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.AccessAlarm,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary
            )
        },
        title = {
            Text(
                text = "Programar alarmas para ${medication.name}",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Elige cada horario para abrir tu app de Reloj con la alarma lista:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                dailyTimes.forEach { doseTime ->
                    OutlinedButton(
                        onClick = { onSelectTimeForAlarm(doseTime) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("button_alarm_time_${doseTime.hour}_${doseTime.minute}"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccessAlarm,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${doseTime.format24h()} (${doseTime.format12h()}) — Crear alarma",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("button_close_alarm_dialog")
            ) {
                Text("Listo")
            }
        }
    )
}
