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

    suspend fun saveAllMedications(medications: List<MedicationEntity>): List<MedicationEntity> {
        return medications.map { item ->
            val newId = dao.insertMedication(item)
            item.copy(id = newId)
        }
    }

    suspend fun setRemindersEnabled(medication: MedicationEntity, enabled: Boolean): MedicationEntity {
        val updated = medication.copy(remindersEnabled = enabled)
        dao.updateMedication(updated)
        return updated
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

    suspend fun refillDoses(medication: MedicationEntity, addedDoses: Int): MedicationEntity {
        val safeAdd = addedDoses.coerceAtLeast(1)
        val newRemaining = medication.remainingDoses + safeAdd
        val newTotal = maxOf(medication.totalDoses, newRemaining)
        val newPackage = if (medication.packageDoses > 0) medication.packageDoses + safeAdd else newTotal
        val updated = medication.copy(
            remainingDoses = newRemaining,
            totalDoses = newTotal,
            packageDoses = newPackage
        )
        dao.updateMedication(updated)
        return updated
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
