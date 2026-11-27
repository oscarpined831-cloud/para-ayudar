package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.MedicationEntity
import com.example.data.local.MedicationScheduler
import com.example.system.DeviceIntegrationHelper
import com.example.ui.MediGuiaViewModel
import com.example.ui.MedicationDraft
import com.example.ui.components.AlarmSchedulePickerDialog
import com.example.ui.components.MedicationEditorSheet
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.MedicationsScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.screens.VoiceLiveScreen
import com.example.ui.theme.MediGuiaTheme
import kotlinx.coroutines.launch

const val ROUTE_MEDICATIONS = "medications"
const val ROUTE_SCANNER = "scanner"
const val ROUTE_CHAT = "chat"
const val ROUTE_VOICE = "voice"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopDestinations = listOf(
    NavDestination(
        route = ROUTE_MEDICATIONS,
        labelRes = R.string.nav_medications,
        selectedIcon = Icons.Filled.Medication,
        unselectedIcon = Icons.Outlined.Medication,
        testTag = "nav_medications"
    ),
    NavDestination(
        route = ROUTE_SCANNER,
        labelRes = R.string.nav_scanner,
        selectedIcon = Icons.Filled.DocumentScanner,
        unselectedIcon = Icons.Outlined.DocumentScanner,
        testTag = "nav_scanner"
    ),
    NavDestination(
        route = ROUTE_CHAT,
        labelRes = R.string.nav_chat,
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_chat"
    ),
    NavDestination(
        route = ROUTE_VOICE,
        labelRes = R.string.nav_voice,
        selectedIcon = Icons.Filled.GraphicEq,
        unselectedIcon = Icons.Outlined.GraphicEq,
        testTag = "nav_voice"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MediGuiaTheme {
                MediGuiaApp()
            }
        }
    }
}

@Composable
fun MediGuiaApp(
    viewModel: MediGuiaViewModel = viewModel()
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_MEDICATIONS

    val medications by viewModel.medications.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val scannerState by viewModel.scannerState.collectAsStateWithLifecycle()
    val chatState by viewModel.chatState.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val editorDraft by viewModel.editorDraft.collectAsStateWithLifecycle()

    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceError.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var alarmDialogMedication by remember { mutableStateOf<MedicationEntity?>(null) }
    var pendingNotificationAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun showToast(message: String) {
        coroutineScope.launch {
            snackbarHostState.showSnackbar(message)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        pendingNotificationAction?.invoke()
        pendingNotificationAction = null
        if (!granted) {
            showToast(context.getString(R.string.toast_notification_denied))
        }
    }

    fun ensureNotificationsThen(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                action()
            } else {
                pendingNotificationAction = action
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            action()
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight(),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    TopDestinations.forEach { dest ->
                        val selected = currentRoute == dest.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTab(dest.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = stringResource(dest.labelRes)
                                )
                            },
                            label = { Text(stringResource(dest.labelRes)) },
                            modifier = Modifier.testTag(dest.testTag)
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                floatingActionButton = {
                    if (currentRoute == ROUTE_MEDICATIONS) {
                        ExtendedFloatingActionButton(
                            onClick = { viewModel.openNewMedicationEditor() },
                            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                            text = { Text(stringResource(R.string.action_add_medication)) },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_add_medication")
                        )
                    }
                },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            TopDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = ROUTE_MEDICATIONS,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable(ROUTE_MEDICATIONS) {
                        MedicationsScreen(
                            medications = medications,
                            onAddClick = { viewModel.openNewMedicationEditor() },
                            onOpenScannerClick = { navigateToTab(ROUTE_SCANNER) },
                            onTakeDose = { med ->
                                viewModel.takeDose(med) { remainingAfter ->
                                    val msg = if (remainingAfter == 0) {
                                        context.getString(R.string.toast_treatment_complete)
                                    } else {
                                        context.getString(R.string.toast_dose_logged)
                                    }
                                    showToast(msg)
                                }
                            },
                            onRefill = { med ->
                                viewModel.refillMedication(med)
                                showToast("Dosis recargadas para ${med.name}")
                            },
                            onToggleReminder = { med, enable ->
                                if (enable) {
                                    ensureNotificationsThen {
                                        viewModel.toggleMedicationReminder(med, true)
                                        showToast(context.getString(R.string.toast_reminder_enabled))
                                    }
                                } else {
                                    viewModel.toggleMedicationReminder(med, false)
                                    showToast(context.getString(R.string.toast_reminder_disabled))
                                }
                            },
                            onConfigureAlarm = { med ->
                                val times = MedicationScheduler.calculateDailyTimes(
                                    med.firstDoseHour,
                                    med.firstDoseMinute,
                                    med.intervalHours
                                )
                                if (times.size <= 1) {
                                    val launched = DeviceIntegrationHelper.openSystemAlarm(
                                        context = context,
                                        medicationName = med.name,
                                        doseAmount = med.doseAmount,
                                        time = times.first()
                                    )
                                    if (launched) {
                                        viewModel.markAlarmConfigured(med)
                                        showToast(context.getString(R.string.toast_alarm_opened))
                                    } else {
                                        showToast(context.getString(R.string.toast_alarm_unavailable))
                                    }
                                } else {
                                    alarmDialogMedication = med
                                }
                            },
                            onAddToCalendar = { med ->
                                val launched = DeviceIntegrationHelper.openSystemCalendarEvent(context, med)
                                if (launched) {
                                    viewModel.markCalendarSynced(med)
                                    showToast(context.getString(R.string.toast_calendar_opened))
                                } else {
                                    showToast(context.getString(R.string.toast_calendar_unavailable))
                                }
                            },
                            onReadAloud = { med ->
                                val times = MedicationScheduler.calculateDailyTimes(
                                    med.firstDoseHour,
                                    med.firstDoseMinute,
                                    med.intervalHours
                                ).joinToString(", ") { it.format24h() }
                                val endMillis = MedicationScheduler.calculateEndEpochMillis(
                                    med.startEpochMillis,
                                    med.remainingDoses,
                                    med.intervalHours,
                                    med.lastTakenEpochMillis
                                )
                                val balance = MedicationScheduler.formatStockBalance(
                                    med.totalDoses,
                                    med.packageDoses
                                )
                                val spoken = "${med.name}. Tomar ${med.doseAmount}, " +
                                    "${MedicationScheduler.formatFrequency(med.intervalHours)}, " +
                                    "en los horarios $times. Te faltan ${med.remainingDoses} dosis, " +
                                    "$balance, y terminas aproximadamente el ${MedicationScheduler.formatEndDate(endMillis)}."
                                viewModel.speakText(spoken)
                            },
                            onEdit = { med -> viewModel.openEditMedicationEditor(med) },
                            onDelete = { med ->
                                viewModel.deleteMedication(med.id)
                                showToast("${med.name} eliminado del botiquín")
                            }
                        )
                    }

                    composable(ROUTE_SCANNER) {
                        ScannerScreen(
                            state = scannerState,
                            isSpeaking = isSpeaking,
                            onModeChanged = viewModel::setScannerMode,
                            onPhotoSelected = viewModel::onPhotoSelected,
                            onHintChanged = viewModel::onScannerHintChanged,
                            onAnalyzeClick = viewModel::analyzeCurrentScan,
                            onTogglePrescriptionItem = viewModel::togglePrescriptionItem,
                            onUpdatePrescriptionStartTime = viewModel::updatePrescriptionStartTime,
                            onUpdatePrescriptionPackageDoses = viewModel::updatePrescriptionPackageDoses,
                            onAcceptPrescription = {
                                ensureNotificationsThen {
                                    viewModel.acceptPrescriptionPlan { saved ->
                                        showToast(
                                            context.getString(
                                                R.string.scanner_prescription_accepted_toast,
                                                saved.size
                                            )
                                        )
                                        navigateToTab(ROUTE_MEDICATIONS)
                                    }
                                }
                            },
                            onSpeakSummary = viewModel::speakText,
                            onStopSpeaking = viewModel::stopSpeaking,
                            onAddToKit = { analysis ->
                                viewModel.openNewMedicationEditor(
                                    MedicationDraft(
                                        name = analysis.detectedName.replace(" (Muestra)", ""),
                                        doseAmount = analysis.suggestedDose,
                                        intervalHours = analysis.suggestedIntervalHours,
                                        notes = analysis.briefPurpose
                                            .replace("[Ejemplo sin Firebase] ", "")
                                            .replace("[Respuesta de muestra — Requiere Firebase] ", "")
                                            .take(120)
                                    )
                                )
                                navigateToTab(ROUTE_MEDICATIONS)
                            },
                            onShowMessage = ::showToast
                        )
                    }

                    composable(ROUTE_CHAT) {
                        ChatScreen(
                            messages = chatMessages,
                            chatState = chatState,
                            isSpeaking = isSpeaking,
                            onSelectModel = viewModel::selectModelMode,
                            onToggleSearchGrounding = viewModel::toggleSearchGrounding,
                            onSendMessage = viewModel::sendChatMessage,
                            onClearChat = viewModel::clearChatHistory,
                            onSpeakMessage = viewModel::speakText,
                            onStopSpeaking = viewModel::stopSpeaking
                        )
                    }

                    composable(ROUTE_VOICE) {
                        VoiceLiveScreen(
                            voiceState = voiceState,
                            isListening = isListening,
                            isSpeaking = isSpeaking,
                            partialTranscript = partialTranscript,
                            voiceError = voiceError,
                            onSelectVoice = viewModel::selectVoiceName,
                            onStartListening = viewModel::startVoiceListening,
                            onStopListening = viewModel::stopVoiceListening,
                            onStopSpeaking = viewModel::stopSpeaking,
                            onSubmitTypedVoiceTurn = viewModel::submitVoiceTurn,
                            onShowMessage = ::showToast
                        )
                    }
                }
            }
        }
    }

    editorDraft?.let { draft ->
        MedicationEditorSheet(
            initialDraft = draft,
            onDismiss = viewModel::dismissMedicationEditor,
            onSave = { updated ->
                ensureNotificationsThen {
                    viewModel.saveMedication(updated)
                    showToast("Medicamento guardado con horario y recordatorio activo")
                }
            }
        )
    }

    alarmDialogMedication?.let { med ->
        AlarmSchedulePickerDialog(
            medication = med,
            onDismiss = { alarmDialogMedication = null },
            onSelectTimeForAlarm = { doseTime ->
                val launched = DeviceIntegrationHelper.openSystemAlarm(
                    context = context,
                    medicationName = med.name,
                    doseAmount = med.doseAmount,
                    time = doseTime
                )
                if (launched) {
                    viewModel.markAlarmConfigured(med)
                    showToast(context.getString(R.string.toast_alarm_opened))
                } else {
                    showToast(context.getString(R.string.toast_alarm_unavailable))
                }
            }
        )
    }
}
