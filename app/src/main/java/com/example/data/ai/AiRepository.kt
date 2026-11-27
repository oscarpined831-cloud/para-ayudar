package com.example.data.ai

import kotlinx.coroutines.delay

enum class GeminiModelMode(
    val modelId: String,
    val displayName: String,
    val subtitle: String
) {
    GENERAL(
        modelId = "gemini-4-hydrogen",
        displayName = "Gemini 4.0",
        subtitle = "Uso general y búsqueda"
    ),
    INTERACTIVE(
        modelId = "gemini-4-neon",
        displayName = "Gemini 4.0 Neon",
        subtitle = "Interactivo y estructurado"
    ),
    DEEP_REASONING(
        modelId = "gemini-4-carbon",
        displayName = "Gemini 4.0 Carbon",
        subtitle = "Razonamiento profundo"
    ),
    FAST(
        modelId = "gemini-3.1-flash-lite",
        displayName = "Flash Lite",
        subtitle = "Respuesta rápida"
    )
}

data class ChatTurn(
    val isFromUser: Boolean,
    val text: String
)

data class AiChatResponse(
    val text: String,
    val modelLabel: String,
    val searchGrounded: Boolean,
    val groundingSources: List<String>,
    val isPlaceholder: Boolean
)

data class MedicationPhotoAnalysis(
    val detectedName: String,
    val briefPurpose: String,
    val keyPoints: List<String>,
    val suggestedDose: String,
    val suggestedIntervalHours: Int,
    val modelLabel: String,
    val isPlaceholder: Boolean
)

data class LiveVoiceResponse(
    val replyText: String,
    val voiceName: String,
    val modelLabel: String,
    val isPlaceholder: Boolean
)

data class SpeechSynthesisPlan(
    val spokenText: String,
    val targetTtsModel: String,
    val voiceName: String,
    val isPlaceholder: Boolean
)

/**
 * Single repository interface for all Gemini AI features (chat, Google Search grounding,
 * multimodal medication photo analysis, Live API voice turns, and TTS).
 * Can be backed by Firebase AI Logic once Firebase is enabled.
 */
interface AiRepository {
    val requiresFirebaseSetup: Boolean
    val systemInstruction: String

    suspend fun sendChatMessage(
        history: List<ChatTurn>,
        userMessage: String,
        mode: GeminiModelMode,
        useSearchGrounding: Boolean,
        activeMedicationsSummary: String
    ): AiChatResponse

    suspend fun analyzeMedicationPhoto(
        photoSelected: Boolean,
        optionalHint: String
    ): MedicationPhotoAnalysis

    suspend fun processLiveVoiceTurn(
        spokenText: String,
        activeMedicationsSummary: String,
        voiceName: String = "Aoede"
    ): LiveVoiceResponse

    suspend fun prepareSpeechAudio(
        text: String,
        voiceName: String = "Aoede"
    ): SpeechSynthesisPlan
}

/**
 * Placeholder implementation used when Firebase setup was declined.
 * Returns clearly labeled sample responses without invoking any external API or API key.
 */
class PlaceholderAiRepository : AiRepository {

    override val requiresFirebaseSetup: Boolean = true

    override val systemInstruction: String =
        "Eres MediGuía, un asistente cercano, claro y paciente para organizar horarios de " +
            "medicamentos, alarmas, calendario y explicar de forma muy breve y concreta " +
            "qué hace cada medicamento. Responde siempre en español claro y conciso."

    override suspend fun sendChatMessage(
        history: List<ChatTurn>,
        userMessage: String,
        mode: GeminiModelMode,
        useSearchGrounding: Boolean,
        activeMedicationsSummary: String
    ): AiChatResponse {
        delay(450L)
        val lower = userMessage.lowercase()
        val effectiveModel = if (useSearchGrounding) {
            "gemini-4-hydrogen + Google Search"
        } else {
            mode.modelId
        }

        val sampleBody = when {
            lower.contains("paracetamol") || lower.contains("acetaminof") ->
                "El paracetamol es un analgésico y antipirético: sirve para aliviar dolores leves a moderados y reducir la fiebre. " +
                    "Suele espaciarse cada 6 u 8 horas según la indicación de tu receta."

            lower.contains("ibuprofeno") ->
                "El ibuprofeno es un antiinflamatorio (AINE) que reduce dolor, inflamación y fiebre. " +
                    "Se recomienda anotar la toma junto con alimentos para cuidar el estómago."

            lower.contains("omeprazol") ->
                "El omeprazol disminuye la producción de ácido en el estómago para aliviar reflujo o gastritis. " +
                    "Generalmente se programa 30 minutos antes del desayuno."

            lower.contains("amoxicilina") || lower.contains("antibiótico") || lower.contains("antibiotico") ->
                "La amoxicilina es un antibiótico usado para infecciones bacterianas. " +
                    "Lo más importante en tu calendario es respetar el intervalo exacto y terminar todas las dosis."

            lower.contains("alarma") || lower.contains("calendario") || lower.contains("horario") ->
                "Puedes crear alarmas directas en tu reloj y eventos recurrentes en tu calendario desde cada tarjeta en la pestaña Botiquín. " +
                    if (activeMedicationsSummary.isNotBlank()) {
                        "Actualmente tienes registrado: $activeMedicationsSummary."
                    } else {
                        "Agrega tu primer medicamento para generar todos tus horarios automáticamente."
                    }

            else ->
                "Recibí tu consulta: \"$userMessage\". Cuando conectes Firebase AI Logic, " +
                    "${mode.displayName} responderá con contexto real de tu historial" +
                    if (activeMedicationsSummary.isNotBlank()) {
                        " (tienes en botiquín: $activeMedicationsSummary)."
                    } else {
                        " y de los medicamentos que anotes."
                    }
        }

        val sources = if (useSearchGrounding) {
            listOf(
                "Ejemplo de fuente: MedlinePlus — Información de medicamentos",
                "Ejemplo de fuente: Guía clínica de posología y horarios"
            )
        } else {
            emptyList()
        }

        return AiChatResponse(
            text = "[Respuesta de muestra — Requiere Firebase]\n$sampleBody",
            modelLabel = effectiveModel,
            searchGrounded = useSearchGrounding,
            groundingSources = sources,
            isPlaceholder = true
        )
    }

    override suspend fun analyzeMedicationPhoto(
        photoSelected: Boolean,
        optionalHint: String
    ): MedicationPhotoAnalysis {
        delay(600L)
        val hintLower = optionalHint.trim().lowercase()

        return when {
            hintLower.contains("paracetamol") -> MedicationPhotoAnalysis(
                detectedName = "Paracetamol 500 mg (Muestra)",
                briefPurpose = "[Ejemplo sin Firebase] Analgésico y antipirético: alivia dolor leve a moderado y baja la fiebre.",
                keyPoints = listOf(
                    "Respetar el intervalo habitual indicado en la receta.",
                    "Evitar duplicarlo con otros antigripales que ya contengan paracetamol.",
                    "Activa Firebase para analizar la etiqueta real de tu fotografía con Gemini."
                ),
                suggestedDose = "1 tableta (500 mg)",
                suggestedIntervalHours = 8,
                modelLabel = "gemini-4-hydrogen (Muestra)",
                isPlaceholder = true
            )

            hintLower.contains("ibuprofeno") -> MedicationPhotoAnalysis(
                detectedName = "Ibuprofeno 400 mg (Muestra)",
                briefPurpose = "[Ejemplo sin Firebase] Antiinflamatorio no esteroideo (AINE): reduce inflamación, dolor y fiebre.",
                keyPoints = listOf(
                    "Tomar preferiblemente después de comer con agua.",
                    "Registrar cada toma para controlar cuántas dosis quedan.",
                    "Activa Firebase para lectura visual real del empaque con Gemini."
                ),
                suggestedDose = "1 tableta (400 mg)",
                suggestedIntervalHours = 8,
                modelLabel = "gemini-4-hydrogen (Muestra)",
                isPlaceholder = true
            )

            hintLower.contains("omeprazol") -> MedicationPhotoAnalysis(
                detectedName = "Omeprazol 20 mg (Muestra)",
                briefPurpose = "[Ejemplo sin Firebase] Inhibidor de ácido gástrico: protege el estómago y alivia reflujo o acidez.",
                keyPoints = listOf(
                    "Suele programarse una vez al día antes del desayuno.",
                    "Tragar la cápsula entera con un vaso de agua.",
                    "Activa Firebase para analizar la foto real con Gemini Vision."
                ),
                suggestedDose = "1 cápsula (20 mg)",
                suggestedIntervalHours = 24,
                modelLabel = "gemini-4-hydrogen (Muestra)",
                isPlaceholder = true
            )

            hintLower.contains("amoxicilina") -> MedicationPhotoAnalysis(
                detectedName = "Amoxicilina 500 mg (Muestra)",
                briefPurpose = "[Ejemplo sin Firebase] Antibiótico de amplio espectro: combate infecciones causadas por bacterias.",
                keyPoints = listOf(
                    "Mantener horarios fijos (ej. cada 8 horas) hasta terminar la caja.",
                    "Añadir alarmas para no omitir ninguna toma.",
                    "Activa Firebase para analizar tu fotografía real con Gemini."
                ),
                suggestedDose = "1 cápsula (500 mg)",
                suggestedIntervalHours = 8,
                modelLabel = "gemini-4-hydrogen (Muestra)",
                isPlaceholder = true
            )

            else -> {
                val label = optionalHint.trim().ifBlank {
                    if (photoSelected) "Medicamento en foto (Muestra)" else "Medicamento de ejemplo"
                }
                MedicationPhotoAnalysis(
                    detectedName = label,
                    briefPurpose = "[Respuesta de muestra — Requiere Firebase] Aquí aparecerá un resumen breve y concreto de qué hace exactamente el medicamento fotografiado.",
                    keyPoints = listOf(
                        "Identifica el principio activo y su función principal en 1-2 frases.",
                        "Te permite pasarlo directo a tu Botiquín con alarmas y calendario.",
                        "Habilita Firebase AI Logic para activar el reconocimiento real de imágenes."
                    ),
                    suggestedDose = "1 tableta",
                    suggestedIntervalHours = 8,
                    modelLabel = "gemini-4-hydrogen (Muestra)",
                    isPlaceholder = true
                )
            }
        }
    }

    override suspend fun processLiveVoiceTurn(
        spokenText: String,
        activeMedicationsSummary: String,
        voiceName: String
    ): LiveVoiceResponse {
        delay(350L)
        val cleanInput = spokenText.trim()
        val reply = when {
            cleanInput.lowercase().contains("dosis") || cleanInput.lowercase().contains("toca") ->
                if (activeMedicationsSummary.isNotBlank()) {
                    "Ejemplo en modo muestra: en tu botiquín tienes $activeMedicationsSummary. " +
                        "Puedes confirmar tu próxima alarma en la pantalla principal."
                } else {
                    "Ejemplo en modo muestra: todavía no tienes medicamentos guardados. " +
                        "Agrega el primero en Botiquín para que te recuerde tus horarios."
                }

            else ->
                "Ejemplo de conversación en vivo (voz $voiceName): escuché \"$cleanInput\". " +
                    "Para respuestas en tiempo real con Gemini Live (gemini-3.8-live), activa Firebase AI Logic."
        }

        return LiveVoiceResponse(
            replyText = "[Muestra — Requiere Firebase] $reply",
            voiceName = voiceName,
            modelLabel = "gemini-3.8-live (Muestra)",
            isPlaceholder = true
        )
    }

    override suspend fun prepareSpeechAudio(
        text: String,
        voiceName: String
    ): SpeechSynthesisPlan {
        val cleanForSpeech = text
            .replace("[Respuesta de muestra — Requiere Firebase]", "")
            .replace("[Ejemplo sin Firebase]", "")
            .replace("[Muestra — Requiere Firebase]", "")
            .trim()
        return SpeechSynthesisPlan(
            spokenText = cleanForSpeech.ifBlank { text },
            targetTtsModel = "gemini-3.8-flash-tts (Requiere Firebase — usando voz local)",
            voiceName = voiceName,
            isPlaceholder = true
        )
    }
}
