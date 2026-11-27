package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiRepository
import com.example.data.ai.ChatTurn
import com.example.data.ai.GeminiModelMode
import com.example.data.ai.MedicationPhotoAnalysis
import com.example.data.ai.PlaceholderAiRepository
import com.example.data.ai.PrescriptionAnalysis
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MediGuiaDatabase
import com.example.data.local.MedicationEntity
import com.example.data.local.MedicationRepository
import com.example.system.ReminderScheduler
import com.example.system.SpeechCoordinator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

enum class ScannerMode {
    MEDICATION_BOX,
    PRESCRIPTION
}

data class MedicationDraft(
    val id: Long = 0L,
    val name: String = "",
    val doseAmount: String = "1 tableta",
    val intervalHours: Int = 8,
    val firstDoseHour: Int = 8,
    val firstDoseMinute: Int = 0,
    val totalDoses: Int = 21,
    val remainingDoses: Int = 21,
    val packageDoses: Int = 21,
    val remindersEnabled: Boolean = true,
    val notes: String = ""
)

data class ScannerUiState(
    val mode: ScannerMode = ScannerMode.PRESCRIPTION,
    val selectedPhotoUri: Uri? = null,
    val hintText: String = "",
    val isAnalyzing: Boolean = false,
    val analysis: MedicationPhotoAnalysis? = null,
    val prescriptionAnalysis: PrescriptionAnalysis? = null,
    val selectedPrescriptionItemIds: Set<String> = emptySet(),
    val prescriptionStartHour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
    val prescriptionStartMinute: Int = 0,
    val customPackageDosesById: Map<String, Int> = emptyMap(),
    val errorMessage: String? = null
)

data class ChatUiState(
    val selectedMode: GeminiModelMode = GeminiModelMode.GENERAL,
    val useSearchGrounding: Boolean = true,
    val isSending: Boolean = false,
    val lastTtsStatus: String? = null
)

data class VoiceLogItem(
    val id: Long = System.currentTimeMillis(),
    val isFromUser: Boolean,
    val text: String,
    val voiceLabel: String = ""
)

data class VoiceLiveUiState(
    val selectedVoice: String = "Aoede",
    val isProcessing: Boolean = false,
    val transcript: List<VoiceLogItem> = emptyList()
)

class MediGuiaViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository: MedicationRepository = MedicationRepository(
        MediGuiaDatabase.getInstance(application).mediGuiaDao()
    )

    val aiRepository: AiRepository = PlaceholderAiRepository()
    private val speechCoordinator = SpeechCoordinator(application)

    val medications: StateFlow<List<MedicationEntity>> = repository.medications.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    val chatMessages: StateFlow<List<ChatMessageEntity>> = repository.chatMessages.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    val isSpeaking: StateFlow<Boolean> = speechCoordinator.isSpeaking
    val isListening: StateFlow<Boolean> = speechCoordinator.isListening
    val partialTranscript: StateFlow<String> = speechCoordinator.partialTranscript
    val voiceError: StateFlow<String?> = speechCoordinator.voiceError

    private val _scannerState = MutableStateFlow(ScannerUiState())
    val scannerState: StateFlow<ScannerUiState> = _scannerState.asStateFlow()

    private val _chatState = MutableStateFlow(ChatUiState())
    val chatState: StateFlow<ChatUiState> = _chatState.asStateFlow()

    private val _voiceState = MutableStateFlow(VoiceLiveUiState())
    val voiceState: StateFlow<VoiceLiveUiState> = _voiceState.asStateFlow()

    private val _editorDraft = MutableStateFlow<MedicationDraft?>(null)
    val editorDraft: StateFlow<MedicationDraft?> = _editorDraft.asStateFlow()

    // --- Medication CRUD & Scheduling ---

    fun openNewMedicationEditor(prefill: MedicationDraft = MedicationDraft()) {
        _editorDraft.value = prefill
    }

    fun openEditMedicationEditor(medication: MedicationEntity) {
        _editorDraft.value = MedicationDraft(
            id = medication.id,
            name = medication.name,
            doseAmount = medication.doseAmount,
            intervalHours = medication.intervalHours,
            firstDoseHour = medication.firstDoseHour,
            firstDoseMinute = medication.firstDoseMinute,
            totalDoses = medication.totalDoses,
            remainingDoses = medication.remainingDoses,
            packageDoses = medication.effectivePackageDoses,
            remindersEnabled = medication.remindersEnabled,
            notes = medication.notes
        )
    }

    fun dismissMedicationEditor() {
        _editorDraft.value = null
    }

    fun saveMedication(draft: MedicationDraft) {
        if (draft.name.isBlank()) return
        val existing = medications.value.firstOrNull { it.id == draft.id }
        val safeTotal = draft.totalDoses.coerceIn(1, 500)
        val safeRemaining = if (draft.id == 0L) {
            safeTotal
        } else {
            draft.remainingDoses.coerceIn(0, safeTotal)
        }
        val safePackage = draft.packageDoses.coerceIn(0, 1000)
        val entity = MedicationEntity(
            id = draft.id,
            name = draft.name.trim(),
            doseAmount = draft.doseAmount.trim().ifBlank { "1 dosis" },
            intervalHours = draft.intervalHours.coerceIn(1, 72),
            firstDoseHour = draft.firstDoseHour.coerceIn(0, 23),
            firstDoseMinute = draft.firstDoseMinute.coerceIn(0, 59),
            totalDoses = safeTotal,
            remainingDoses = safeRemaining,
            packageDoses = safePackage,
            remindersEnabled = draft.remindersEnabled,
            startEpochMillis = existing?.startEpochMillis ?: System.currentTimeMillis(),
            notes = draft.notes.trim(),
            lastTakenEpochMillis = existing?.lastTakenEpochMillis,
            alarmConfigured = existing?.alarmConfigured ?: false,
            calendarSynced = existing?.calendarSynced ?: false,
            createdAt = existing?.createdAt ?: System.currentTimeMillis()
        )
        viewModelScope.launch {
            val savedId = repository.saveMedication(entity)
            ReminderScheduler.scheduleNextReminder(appContext, entity.copy(id = savedId))
            _editorDraft.value = null
        }
    }

    fun takeDose(medication: MedicationEntity, onResult: (remainingAfter: Int) -> Unit = {}) {
        viewModelScope.launch {
            val updated = repository.recordDoseTaken(medication)
            ReminderScheduler.scheduleNextReminder(appContext, updated)
            onResult(updated.remainingDoses)
        }
    }

    fun refillMedication(medication: MedicationEntity, addedDoses: Int = medication.totalDoses) {
        viewModelScope.launch {
            val updated = repository.refillDoses(medication, addedDoses)
            ReminderScheduler.scheduleNextReminder(appContext, updated)
        }
    }

    fun toggleMedicationReminder(medication: MedicationEntity, enabled: Boolean) {
        viewModelScope.launch {
            val updated = repository.setRemindersEnabled(medication, enabled)
            if (enabled) {
                ReminderScheduler.scheduleNextReminder(appContext, updated)
            } else {
                ReminderScheduler.cancelReminder(appContext, updated.id)
            }
        }
    }

    fun markAlarmConfigured(medication: MedicationEntity) {
        viewModelScope.launch {
            repository.markAlarmConfigured(medication)
        }
    }

    fun markCalendarSynced(medication: MedicationEntity) {
        viewModelScope.launch {
            repository.markCalendarSynced(medication)
        }
    }

    fun deleteMedication(id: Long) {
        viewModelScope.launch {
            ReminderScheduler.cancelReminder(appContext, id)
            repository.deleteMedication(id)
        }
    }

    // --- Medication & Prescription Photo Scanner ---

    fun setScannerMode(mode: ScannerMode) {
        _scannerState.update {
            it.copy(mode = mode, errorMessage = null)
        }
    }

    fun onPhotoSelected(uri: Uri) {
        _scannerState.update {
            it.copy(
                selectedPhotoUri = uri,
                analysis = null,
                prescriptionAnalysis = null,
                selectedPrescriptionItemIds = emptySet(),
                errorMessage = null
            )
        }
    }

    fun onScannerHintChanged(hint: String) {
        _scannerState.update { it.copy(hintText = hint) }
    }

    fun updatePrescriptionStartTime(hour: Int, minute: Int) {
        _scannerState.update {
            it.copy(
                prescriptionStartHour = hour.coerceIn(0, 23),
                prescriptionStartMinute = minute.coerceIn(0, 59)
            )
        }
    }

    fun togglePrescriptionItem(itemId: String) {
        _scannerState.update { state ->
            val next = if (itemId in state.selectedPrescriptionItemIds) {
                state.selectedPrescriptionItemIds - itemId
            } else {
                state.selectedPrescriptionItemIds + itemId
            }
            state.copy(selectedPrescriptionItemIds = next)
        }
    }

    fun updatePrescriptionPackageDoses(itemId: String, doses: Int) {
        _scannerState.update { state ->
            state.copy(
                customPackageDosesById = state.customPackageDosesById + (itemId to doses.coerceIn(0, 500))
            )
        }
    }

    fun analyzeCurrentScan() {
        val current = _scannerState.value
        if (current.mode == ScannerMode.PRESCRIPTION) {
            viewModelScope.launch {
                _scannerState.update { it.copy(isAnalyzing = true, errorMessage = null) }
                val rx = aiRepository.analyzePrescriptionPhoto(
                    photoSelected = current.selectedPhotoUri != null,
                    optionalPrescriptionText = current.hintText
                )
                _scannerState.update {
                    it.copy(
                        isAnalyzing = false,
                        prescriptionAnalysis = rx,
                        selectedPrescriptionItemIds = rx.items.map { item -> item.itemId }.toSet(),
                        customPackageDosesById = rx.items.associate { item -> item.itemId to item.typicalPackageDoses }
                    )
                }
            }
        } else {
            if (current.selectedPhotoUri == null && current.hintText.isBlank()) {
                _scannerState.update {
                    it.copy(errorMessage = "Selecciona o toma una foto, o escribe el nombre del medicamento.")
                }
                return
            }
            viewModelScope.launch {
                _scannerState.update { it.copy(isAnalyzing = true, errorMessage = null) }
                val result = aiRepository.analyzeMedicationPhoto(
                    photoSelected = current.selectedPhotoUri != null,
                    optionalHint = current.hintText
                )
                _scannerState.update {
                    it.copy(isAnalyzing = false, analysis = result)
                }
            }
        }
    }

    fun acceptPrescriptionPlan(onAccepted: (List<MedicationEntity>) -> Unit) {
        val state = _scannerState.value
        val rx = state.prescriptionAnalysis ?: return
        val chosen = rx.items.filter { it.itemId in state.selectedPrescriptionItemIds }
        if (chosen.isEmpty()) return

        val nowMillis = System.currentTimeMillis()
        val entities = chosen.mapIndexed { idx, item ->
            val boxDoses = state.customPackageDosesById[item.itemId] ?: item.typicalPackageDoses
            MedicationEntity(
                name = item.name,
                doseAmount = item.doseAmount,
                intervalHours = item.intervalHours,
                firstDoseHour = state.prescriptionStartHour,
                firstDoseMinute = state.prescriptionStartMinute,
                totalDoses = item.totalPrescribedDoses,
                remainingDoses = item.totalPrescribedDoses,
                packageDoses = boxDoses,
                remindersEnabled = true,
                startEpochMillis = nowMillis,
                notes = item.notes,
                createdAt = nowMillis + idx
            )
        }

        viewModelScope.launch {
            val savedEntities = repository.saveAllMedications(entities)
            savedEntities.forEach { saved ->
                ReminderScheduler.scheduleNextReminder(appContext, saved)
            }
            _scannerState.update {
                it.copy(
                    prescriptionAnalysis = null,
                    selectedPrescriptionItemIds = emptySet(),
                    selectedPhotoUri = null,
                    hintText = ""
                )
            }
            onAccepted(savedEntities)
        }
    }

    // --- Gemini Multi-turn Chat + Google Search Grounding ---

    fun selectModelMode(mode: GeminiModelMode) {
        _chatState.update { it.copy(selectedMode = mode) }
    }

    fun toggleSearchGrounding(enabled: Boolean) {
        _chatState.update { it.copy(useSearchGrounding = enabled) }
    }

    fun sendChatMessage(rawText: String) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty() || _chatState.value.isSending) return
        val currentConfig = _chatState.value
        val historyTurns = chatMessages.value.map { ChatTurn(it.isFromUser, it.text) }
        val medSummary = buildActiveMedicationsSummary()

        viewModelScope.launch {
            _chatState.update { it.copy(isSending = true) }
            repository.addChatMessage(
                ChatMessageEntity(
                    isFromUser = true,
                    text = trimmed
                )
            )
            val response = aiRepository.sendChatMessage(
                history = historyTurns,
                userMessage = trimmed,
                mode = currentConfig.selectedMode,
                useSearchGrounding = currentConfig.useSearchGrounding,
                activeMedicationsSummary = medSummary
            )
            repository.addChatMessage(
                ChatMessageEntity(
                    isFromUser = false,
                    text = response.text,
                    modelLabel = response.modelLabel,
                    searchGrounded = response.searchGrounded,
                    sourcesEncoded = response.groundingSources.joinToString("||"),
                    isPlaceholder = response.isPlaceholder
                )
            )
            _chatState.update { it.copy(isSending = false) }
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            repository.clearChatHistory()
        }
    }

    // --- TTS Playback ---

    fun speakText(text: String) {
        viewModelScope.launch {
            val plan = aiRepository.prepareSpeechAudio(text, _voiceState.value.selectedVoice)
            _chatState.update { it.copy(lastTtsStatus = plan.targetTtsModel) }
            speechCoordinator.speak(plan.spokenText)
        }
    }

    fun stopSpeaking() {
        speechCoordinator.stopSpeaking()
    }

    // --- Live Voice Conversation ---

    fun selectVoiceName(name: String) {
        _voiceState.update { it.copy(selectedVoice = name) }
    }

    fun startVoiceListening() {
        speechCoordinator.startListening { recognizedText ->
            submitVoiceTurn(recognizedText)
        }
    }

    fun stopVoiceListening() {
        speechCoordinator.stopListening()
    }

    fun submitVoiceTurn(spokenText: String) {
        val clean = spokenText.trim()
        if (clean.isEmpty()) return
        val voiceName = _voiceState.value.selectedVoice
        val medSummary = buildActiveMedicationsSummary()

        viewModelScope.launch {
            _voiceState.update { state ->
                state.copy(
                    isProcessing = true,
                    transcript = state.transcript + VoiceLogItem(
                        id = System.nanoTime(),
                        isFromUser = true,
                        text = clean
                    )
                )
            }
            val response = aiRepository.processLiveVoiceTurn(
                spokenText = clean,
                activeMedicationsSummary = medSummary,
                voiceName = voiceName
            )
            _voiceState.update { state ->
                state.copy(
                    isProcessing = false,
                    transcript = state.transcript + VoiceLogItem(
                        id = System.nanoTime(),
                        isFromUser = false,
                        text = response.replyText,
                        voiceLabel = "${response.modelLabel} · ${response.voiceName}"
                    )
                )
            }
            val ttsPlan = aiRepository.prepareSpeechAudio(response.replyText, voiceName)
            speechCoordinator.speak(ttsPlan.spokenText)
        }
    }

    private fun buildActiveMedicationsSummary(): String {
        val active = medications.value.filter { it.remainingDoses > 0 }
        if (active.isEmpty()) return ""
        return active.joinToString("; ") { med ->
            "${med.name} (${med.doseAmount}, cada ${med.intervalHours}h, faltan ${med.remainingDoses} dosis)"
        }
    }

    override fun onCleared() {
        super.onCleared()
        speechCoordinator.release()
    }
}
