package com.example.ai

import com.example.data.local.MemoryFactEntity
import java.util.Locale

class LocalOfflineBrain {

    fun processOfflineCommand(
        rawInput: String,
        memories: List<MemoryFactEntity>
    ): JarvisDecision {
        val text = rawInput.trim()
        val lower = text.lowercase(Locale.forLanguageTag("tr-TR"))

        // 1. Open Settings shortcuts
        if (lower.contains("wifi") || lower.contains("wi-fi") || lower.contains("kablosuz")) {
            return singleStepDecision(
                reply = "Çevrimdışı yerel modda Wi-Fi ayarlarını açıyorum.",
                step = PlannedStep(
                    stepIndex = 1,
                    actionType = JarvisActionType.OPEN_SETTINGS,
                    title = "Wi-Fi ayarlarını aç",
                    target = "wifi",
                    requiresConfirmation = false
                )
            )
        }
        if (lower.contains("bluetooth")) {
            return singleStepDecision(
                reply = "Çevrimdışı yerel modda Bluetooth ayarlarını açıyorum.",
                step = PlannedStep(
                    stepIndex = 1,
                    actionType = JarvisActionType.OPEN_SETTINGS,
                    title = "Bluetooth ayarlarını aç",
                    target = "bluetooth",
                    requiresConfirmation = false
                )
            )
        }
        if (lower.contains("ayarlar") || lower.contains("settings")) {
            return singleStepDecision(
                reply = "Sistem ayarlarını açıyorum.",
                step = PlannedStep(
                    stepIndex = 1,
                    actionType = JarvisActionType.OPEN_SETTINGS,
                    title = "Sistem ayarlarını aç",
                    target = "general",
                    requiresConfirmation = false
                )
            )
        }

        // 2. Alarm parsing (e.g., "07:30 alarm kur" or "saat 8 alarm")
        if (lower.contains("alarm")) {
            val timeMatch = Regex("(\\d{1,2})[:.](\\d{2})").find(lower)
            val targetTime = if (timeMatch != null) {
                val h = timeMatch.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: 8
                val m = timeMatch.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: 0
                String.format(Locale.US, "%02d:%02d", h, m)
            } else {
                val hourOnly = Regex("\\b(\\d{1,2})\\b").find(lower)?.groupValues?.get(1)?.toIntOrNull()
                if (hourOnly != null && hourOnly in 0..23) {
                    String.format(Locale.US, "%02d:00", hourOnly)
                } else {
                    "08:00"
                }
            }
            return singleStepDecision(
                reply = "$targetTime için alarm kurma ekranını hazırlıyorum. Onaylıyor musunuz?",
                step = PlannedStep(
                    stepIndex = 1,
                    actionType = JarvisActionType.SET_ALARM,
                    title = "Saat $targetTime için alarm kur",
                    target = targetTime,
                    payload = "JARVIS Alarm",
                    requiresConfirmation = true
                )
            )
        }

        // 3. Timer parsing (e.g., "5 dakika zamanlayıcı" or "30 saniye sayaç")
        if (lower.contains("zamanlayıcı") || lower.contains("sayaç") || lower.contains("timer")) {
            val num = Regex("\\b(\\d+)\\b").find(lower)?.groupValues?.get(1)?.toIntOrNull() ?: 5
            val seconds = if (lower.contains("saniye") || lower.contains("sec")) num else num * 60
            return singleStepDecision(
                reply = "$seconds saniyelik zamanlayıcıyı başlatmamı onaylıyor musunuz?",
                step = PlannedStep(
                    stepIndex = 1,
                    actionType = JarvisActionType.SET_TIMER,
                    title = "Zamanlayıcı kur ($seconds sn)",
                    target = seconds.toString(),
                    payload = "JARVIS Zamanlayıcı",
                    requiresConfirmation = true
                )
            )
        }

        // 4. Dial number
        val phoneMatch = Regex("(\\+?\\d[\\d\\s-]{5,}\\d)").find(text)
        if ((lower.contains("ara") || lower.contains("call")) && phoneMatch != null) {
            val number = phoneMatch.value.replace("\\s+".toRegex(), "")
            return singleStepDecision(
                reply = "$number numarasını arama ekranında açmamı onaylıyor musunuz?",
                step = PlannedStep(
                    stepIndex = 1,
                    actionType = JarvisActionType.DIAL_NUMBER,
                    title = "$number numarasını ara",
                    target = number,
                    requiresConfirmation = true
                )
            )
        }

        // 5. Open known apps locally
        val appKeywords = mapOf(
            "whatsapp" to "whatsapp",
            "youtube" to "youtube",
            "spotify" to "spotify",
            "chrome" to "chrome",
            "harita" to "maps",
            "maps" to "maps",
            "kamera" to "camera",
            "camera" to "camera",
            "saat" to "clock",
            "takvim" to "calendar",
            "hesap makinesi" to "calculator",
            "telefon" to "phone",
            "mesaj" to "messages",
            "gmail" to "gmail",
            "telegram" to "telegram"
        )
        for ((keyword, targetApp) in appKeywords) {
            if (lower.contains(keyword) && (lower.contains("aç") || lower.contains("başlat") || lower.contains("open"))) {
                return singleStepDecision(
                    reply = "Yerel modda $targetApp uygulamasını açıyorum.",
                    step = PlannedStep(
                        stepIndex = 1,
                        actionType = JarvisActionType.OPEN_APP,
                        title = "${targetApp.replaceFirstChar { it.uppercase() }} uygulamasını aç",
                        target = targetApp,
                        requiresConfirmation = false
                    )
                )
            }
        }

        // 6. Local memory lookup
        if (lower.contains("hafıza") || lower.contains("hatırla") || lower.contains("memory")) {
            val summary = if (memories.isEmpty()) {
                "Yerel hafızanızda henüz kayıtlı bir bilgi bulunmuyor."
            } else {
                "Yerel hafızanızdaki son kayıtlar:\n" + memories.take(5).joinToString("\n") {
                    "• ${it.factKey}: ${it.factValue}"
                }
            }
            return JarvisDecision(
                replyText = summary,
                speechText = if (memories.isEmpty()) summary else "Yerel hafızanızda ${memories.size} kayıt bulunuyor.",
                steps = emptyList(),
                executionMode = "LOCAL"
            )
        }

        // 7. Honest offline boundary
        val fallbackMsg = "Şu anda internet bağlantısı yok (Yerel Mod). Çevrimdışı durumda uygulama açma (örn. \"WhatsApp'ı aç\"), alarm/zamanlayıcı kurma, Wi-Fi/Bluetooth ayarlarını açma, numara arama ve yerel hafızayı okuma işlemlerini yapabilirim. Karmaşık sohbet ve görsel analiz için internet bağlantısı gereklidir."
        return JarvisDecision(
            replyText = fallbackMsg,
            speechText = "İnternet bağlantısı yok. Yerel modda uygulama açabilir, alarm kurabilir veya hafızanızı kontrol edebilirim.",
            steps = emptyList(),
            executionMode = "LOCAL"
        )
    }

    private fun singleStepDecision(reply: String, step: PlannedStep): JarvisDecision {
        return JarvisDecision(
            replyText = reply,
            speechText = reply,
            steps = listOf(step),
            executionMode = "LOCAL"
        )
    }
}
