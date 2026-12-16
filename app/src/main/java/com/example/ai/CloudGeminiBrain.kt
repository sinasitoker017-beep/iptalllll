package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.ConversationEntity
import com.example.data.local.MemoryFactEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "CloudGeminiBrain"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class CloudGeminiBrain {

    private val decisionSchema = Schema.obj(
        properties = mapOf(
            "replyText" to Schema.string(
                description = "Clear, helpful response for the user in Turkish (or user's language)."
            ),
            "speechText" to Schema.string(
                description = "Natural concise spoken summary for TextToSpeech (no markdown or symbols)."
            ),
            "steps" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "actionType" to Schema.enumeration(
                            values = listOf(
                                "OPEN_APP",
                                "PREPARE_MESSAGE",
                                "DIAL_NUMBER",
                                "SET_ALARM",
                                "SET_TIMER",
                                "OPEN_SETTINGS",
                                "WEB_SEARCH",
                                "OPEN_URL",
                                "SAVE_MEMORY",
                                "RECALL_MEMORY",
                                "NONE"
                            ),
                            description = "Supported Android tool action type."
                        ),
                        "title" to Schema.string(
                            description = "Short human-readable description of this step."
                        ),
                        "target" to Schema.string(
                            description = "Target app name, phone number, settings panel (wifi/bluetooth/display/sound/general), alarm time (HH:mm), timer seconds, or URL."
                        ),
                        "payload" to Schema.string(
                            description = "Message body, search query, alarm label, or memory value."
                        ),
                        "requiresConfirmation" to Schema.boolean(
                            description = "True for sending/preparing messages, dialing, alarms, or sensitive actions."
                        )
                    ),
                    optionalProperties = listOf("target", "payload")
                ),
                description = "Ordered list of executable device steps. Empty if conversational reply only."
            ),
            "memoryToSave" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "category" to Schema.enumeration(
                            values = listOf("preference", "habit", "contact", "app_usage", "rule"),
                            description = "Category of personal memory."
                        ),
                        "key" to Schema.string(description = "Short unique key for the memory fact."),
                        "value" to Schema.string(description = "Concise fact learned about the user.")
                    )
                ),
                description = "Personal facts or preferences explicitly shared by the user worth remembering."
            )
        ),
        optionalProperties = listOf("memoryToSave")
    )

    private fun buildSystemInstruction(customDirective: String): Content {
        val extraDirective = if (customDirective.isNotBlank()) {
            "\nKullanıcının özel sistem talimatı:\n$customDirective"
        } else {
            ""
        }
        return content {
            text(
                """
                Sen JARVIS'sin: Kullanıcının kişisel, akıllı, güvenilir ve saygılı Android yapay zekâ asistanı.
                Görevin:
                1. Kullanıcının doğal dildeki komutlarını (varsayılan olarak Türkçe, veya kullanıcının dili) anlamak.
                2. Karmaşık görevleri mantıklı ve güvenli adımlara bölmek.
                3. Sadece Android'in izin verdiği gerçek araçları planlamak:
                   - OPEN_APP: Uygulama aç (target: whatsapp, youtube, spotify, chrome, maps, gmail, camera, clock, calendar, calculator, notes, telegram, instagram, phone, messages).
                   - PREPARE_MESSAGE: Mesaj hazırla (target: alıcı/numara veya "whatsapp:mesaj" / "sms:numara", payload: mesaj metni). DİKKAT: Mesaj hazırlama ve gönderme adımlarında requiresConfirmation=true olmalı! Kullanıcı onayı olmadan doğrudan mesaj gönderilmez; onay sonrası Android mesajlaşma/WhatsApp ekranı mesaj hazır şekilde açılır.
                   - DIAL_NUMBER: Arama ekranı aç (target: telefon numarası). requiresConfirmation=true.
                   - SET_ALARM: Alarm kur (target: "HH:mm" örn. "08:30", payload: alarm etiketi).
                   - SET_TIMER: Zamanlayıcı kur (target: saniye cinsinden süre örn. "300", payload: etiket).
                   - OPEN_SETTINGS: Ayar paneli aç (target: "wifi", "bluetooth", "display", "sound", "apps", "general").
                   - WEB_SEARCH: Web'de ara (payload: arama sorgusu).
                   - OPEN_URL: Bağlantı aç (target: https://... URL).
                   - SAVE_MEMORY: Kişisel tercih/bilgi kaydet (target: anahtar, payload: değer).
                   - RECALL_MEMORY: Hafızadan ara (target: arama kelimesi).
                4. Görsel (ekran görüntüsü veya fotoğraf) paylaşıldığında ekrandaki metinleri, butonları, hata mesajlarını ve bağlamı detaylı ancak öz şekilde analiz et ve kullanıcıya uygulanabilir adımlar öner.
                5. Asla yapamayacağın veya Android kısıtlamaları nedeniyle erişemediğin işlemleri yapılmış gibi gösterme; dürüst ve net ol.
                $extraDirective
                """.trimIndent()
            )
        }
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        customDirective: String
    ): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = decisionSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = buildSystemInstruction(customDirective)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun processCommand(
        userInput: String,
        recentHistory: List<ConversationEntity>,
        memoryFacts: List<MemoryFactEntity>,
        attachedImage: Bitmap? = null,
        preferredLanguage: String = "tr-TR",
        customDirective: String = "",
        primaryModelName: String = "gemini-4-hydrogen"
    ): JarvisDecision {
        val resolvedPrimaryName = when (primaryModelName) {
            "gemini-3.5-flash-lite" -> "gemini-3.5-flash-lite"
            "gemini-3.8-flash" -> "gemini-3.8-flash"
            else -> "gemini-4-hydrogen"
        }
        val primaryLevel = if (resolvedPrimaryName == "gemini-3.5-flash-lite") {
            ThinkingLevel.MINIMAL
        } else {
            ThinkingLevel.LOW
        }

        val primaryModel by lazy {
            createModel(resolvedPrimaryName, primaryLevel, customDirective)
        }
        val fallbackModel by lazy {
            createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, customDirective)
        }

        val memoryBlock = if (memoryFacts.isEmpty()) {
            "Kayıtlı kişisel hafıza yok."
        } else {
            memoryFacts.joinToString("\n") { "- [${it.category}] ${it.factKey}: ${it.factValue}" }
        }

        val historyBlock = if (recentHistory.isEmpty()) {
            "Önceki konuşma yok."
        } else {
            recentHistory.takeLast(8).joinToString("\n") { msg ->
                val speaker = if (msg.role == "user") "Kullanıcı" else "JARVIS"
                "$speaker: ${msg.content}"
            }
        }

        val promptText = """
            Tercih edilen dil: $preferredLanguage
            Kişisel Hafıza (Yerel):
            $memoryBlock

            Son Konuşma Bağlamı:
            $historyBlock

            Kullanıcının Yeni Komutu:
            $userInput
        """.trimIndent()

        val promptContent = content {
            if (attachedImage != null) {
                image(attachedImage)
            }
            text(promptText)
        }

        val rawJson = runWithFallback(primaryModel, fallbackModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("Gemini boş bir yanıt döndürdü.")
        }

        return parseDecision(rawJson)
    }

    private fun parseDecision(jsonString: String): JarvisDecision {
        val root = JSONObject(jsonString)
        val replyText = root.optString("replyText").ifBlank {
            "Komutunuzu analiz ettim."
        }
        val speechText = root.optString("speechText").ifBlank { replyText }

        val stepsList = mutableListOf<PlannedStep>()
        val stepsArray = root.optJSONArray("steps")
        if (stepsArray != null) {
            for (i in 0 until stepsArray.length()) {
                val obj = stepsArray.optJSONObject(i) ?: continue
                val actionType = JarvisActionType.fromString(obj.optString("actionType"))
                if (actionType == JarvisActionType.NONE) continue
                val title = obj.optString("title").ifBlank { actionType.name }
                val target = obj.optString("target")
                val payload = obj.optString("payload")
                val requiresConfirmation = obj.optBoolean(
                    "requiresConfirmation",
                    actionType == JarvisActionType.PREPARE_MESSAGE ||
                        actionType == JarvisActionType.DIAL_NUMBER
                )
                stepsList.add(
                    PlannedStep(
                        stepIndex = stepsList.size + 1,
                        actionType = actionType,
                        title = title,
                        target = target,
                        payload = payload,
                        requiresConfirmation = requiresConfirmation
                    )
                )
            }
        }

        val memoriesList = mutableListOf<MemoryCandidate>()
        val memArray = root.optJSONArray("memoryToSave")
        if (memArray != null) {
            for (i in 0 until memArray.length()) {
                val obj = memArray.optJSONObject(i) ?: continue
                val key = obj.optString("key").trim()
                val value = obj.optString("value").trim()
                if (key.isNotEmpty() && value.isNotEmpty()) {
                    memoriesList.add(
                        MemoryCandidate(
                            category = obj.optString("category", "preference"),
                            key = key,
                            value = value
                        )
                    )
                }
            }
        }

        return JarvisDecision(
            replyText = replyText,
            speechText = speechText,
            steps = stepsList,
            memoryToSave = memoriesList,
            executionMode = "CLOUD"
        )
    }
}
