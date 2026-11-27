package com.example.data.local

import kotlinx.coroutines.flow.Flow

class MedicationRepository(private val dao: MediGuiaDao) {
    val medications: Flow<List<MedicationEntity>> = dao.observeAllMedications()
    val chatMessages: Flow<List<ChatMessageEntity>> = dao.observeChatMessages()

    suspend fun saveMedication(medication: MedicationEntity): Long {
        return if (medication.id == 0L) {
            dao.insertMedication(medication)
        } else {
            dao.updateMedication(medication)
            medication.id
        }
    }

    suspend fun recordDoseTaken(medication: MedicationEntity): MedicationEntity {
        val nextRemaining = (medication.remainingDoses - 1).coerceAtLeast(0)
        val updated = medication.copy(
            remainingDoses = nextRemaining,
            lastTakenEpochMillis = System.currentTimeMillis()
        )
        dao.updateMedication(updated)
        return updated
    }

    suspend fun refillDoses(medication: MedicationEntity, addedDoses: Int) {
        val safeAdd = addedDoses.coerceAtLeast(1)
        val newRemaining = medication.remainingDoses + safeAdd
        val newTotal = maxOf(medication.totalDoses, newRemaining)
        dao.updateMedication(
            medication.copy(
                remainingDoses = newRemaining,
                totalDoses = newTotal
            )
        )
    }

    suspend fun markAlarmConfigured(medication: MedicationEntity) {
        dao.updateMedication(medication.copy(alarmConfigured = true))
    }

    suspend fun markCalendarSynced(medication: MedicationEntity) {
        dao.updateMedication(medication.copy(calendarSynced = true))
    }

    suspend fun deleteMedication(id: Long) {
        dao.deleteMedicationById(id)
    }

    suspend fun addChatMessage(message: ChatMessageEntity) {
        dao.insertChatMessage(message)
    }

    suspend fun clearChatHistory() {
        dao.clearChatMessages()
    }
}
