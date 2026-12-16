package com.example.automation

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import com.example.ai.JarvisActionType
import com.example.ai.PlannedStep
import com.example.data.repository.JarvisMemoryRepository
import java.net.URLEncoder
import java.util.Locale

data class ActionExecutionResult(
    val success: Boolean,
    val message: String
)

class AndroidActionExecutor(
    private val context: Context,
    private val memoryRepository: JarvisMemoryRepository
) {

    suspend fun executeStep(step: PlannedStep): ActionExecutionResult {
        return when (step.actionType) {
            JarvisActionType.OPEN_APP -> openApp(step.target)
            JarvisActionType.PREPARE_MESSAGE -> prepareMessage(step.target, step.payload)
            JarvisActionType.DIAL_NUMBER -> dialNumber(step.target)
            JarvisActionType.SET_ALARM -> setAlarm(step.target, step.payload)
            JarvisActionType.SET_TIMER -> setTimer(step.target, step.payload)
            JarvisActionType.OPEN_SETTINGS -> openSettings(step.target)
            JarvisActionType.WEB_SEARCH -> webSearch(step.payload.ifBlank { step.target })
            JarvisActionType.OPEN_URL -> openUrl(step.target)
            JarvisActionType.SAVE_MEMORY -> {
                val key = step.target.ifBlank { "Kullanıcı Notu" }
                val value = step.payload
                if (value.isBlank()) {
                    ActionExecutionResult(false, "Kaydedilecek hafıza değeri boş.")
                } else {
                    memoryRepository.upsertMemoryFact("preference", key, value, source = "AI")
                    ActionExecutionResult(true, "Yerel hafızaya kaydedildi: $key")
                }
            }
            JarvisActionType.RECALL_MEMORY -> {
                val results = memoryRepository.searchMemories(step.target)
                if (results.isEmpty()) {
                    ActionExecutionResult(true, "\"${step.target}\" ile ilgili kayıtlı bilgi bulunamadı.")
                } else {
                    val summary = results.take(3).joinToString("; ") { "${it.factKey}: ${it.factValue}" }
                    ActionExecutionResult(true, "Bulunan hafıza: $summary")
                }
            }
            JarvisActionType.NONE -> ActionExecutionResult(true, "İşlem gerekmiyor.")
        }
    }

    private fun openApp(rawTarget: String): ActionExecutionResult {
        val key = rawTarget.trim().lowercase(Locale.forLanguageTag("tr-TR"))
        val packageMap = mapOf(
            "whatsapp" to "com.whatsapp",
            "youtube" to "com.google.android.youtube",
            "spotify" to "com.spotify.music",
            "chrome" to "com.android.chrome",
            "maps" to "com.google.android.apps.maps",
            "harita" to "com.google.android.apps.maps",
            "haritalar" to "com.google.android.apps.maps",
            "gmail" to "com.google.android.gm",
            "clock" to "com.google.android.deskclock",
            "saat" to "com.google.android.deskclock",
            "calendar" to "com.google.android.calendar",
            "takvim" to "com.google.android.calendar",
            "calculator" to "com.google.android.calculator",
            "hesap makinesi" to "com.google.android.calculator",
            "notes" to "com.google.android.keep",
            "notlar" to "com.google.android.keep",
            "telegram" to "org.telegram.messenger",
            "instagram" to "com.instagram.android"
        )

        val matchedPackage = packageMap.entries.firstOrNull { (k, _) ->
            key.contains(k)
        }?.value

        if (matchedPackage != null) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(matchedPackage)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return ActionExecutionResult(true, "$rawTarget açıldı.")
            }
        }

        val fallbackIntent: Intent? = when {
            key.contains("kamera") || key.contains("camera") ->
                Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            key.contains("telefon") || key.contains("phone") || key.contains("arama") ->
                Intent(Intent.ACTION_DIAL)
            key.contains("mesaj") || key.contains("sms") || key.contains("message") ->
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING)
            key.contains("tarayıcı") || key.contains("browser") || key.contains("chrome") ->
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER)
            key.contains("müzik") || key.contains("music") || key.contains("spotify") ->
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)
            key.contains("harita") || key.contains("maps") ->
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MAPS)
            key.contains("ayar") || key.contains("settings") ->
                Intent(Settings.ACTION_SETTINGS)
            else -> null
        }

        return if (fallbackIntent != null && fallbackIntent.resolveActivity(context.packageManager) != null) {
            fallbackIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(fallbackIntent)
            ActionExecutionResult(true, "$rawTarget sistem aracı üzerinden açıldı.")
        } else {
            ActionExecutionResult(
                false,
                "\"$rawTarget\" uygulaması cihazda yüklü değil veya doğrudan başlatılamadı."
            )
        }
    }

    private fun prepareMessage(target: String, messageBody: String): ActionExecutionResult {
        val lowerTarget = target.lowercase(Locale.forLanguageTag("tr-TR"))
        val isWhatsApp = lowerTarget.contains("whatsapp")
        val phoneDigits = target.replace(Regex("[^+0-9]"), "")

        if (isWhatsApp) {
            val waIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                setPackage("com.whatsapp")
                putExtra(Intent.EXTRA_TEXT, messageBody)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (waIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(waIntent)
                return ActionExecutionResult(
                    true,
                    "WhatsApp mesaj taslağı açıldı. Kişiyi seçip gönderimi onaylayabilirsiniz."
                )
            }
            return ActionExecutionResult(
                false,
                "WhatsApp cihazda yüklü değil; SMS taslağı açmayı deneyebilirsiniz."
            )
        }

        val smsUri = if (phoneDigits.length >= 3) Uri.parse("smsto:$phoneDigits") else Uri.parse("smsto:")
        val smsIntent = Intent(Intent.ACTION_SENDTO, smsUri).apply {
            putExtra("sms_body", messageBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (smsIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(smsIntent)
            ActionExecutionResult(true, "Mesajlaşma ekranı taslak metinle açıldı.")
        } else {
            ActionExecutionResult(false, "Cihazda uygun bir mesajlaşma uygulaması bulunamadı.")
        }
    }

    private fun dialNumber(target: String): ActionExecutionResult {
        val clean = target.replace(Regex("[^+0-9*#]"), "")
        val uri = if (clean.isNotBlank()) Uri.parse("tel:$clean") else Uri.parse("tel:")
        val intent = Intent(Intent.ACTION_DIAL, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
            ActionExecutionResult(true, "Arama ekranı hazırlandı: ${clean.ifBlank { "Telefon" }}")
        } else {
            ActionExecutionResult(false, "Telefon arama uygulaması bulunamadı.")
        }
    }

    private fun setAlarm(timeTarget: String, label: String): ActionExecutionResult {
        val parts = timeTarget.trim().split(":", ".")
        val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 8
        val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "JARVIS Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
            ActionExecutionResult(
                true,
                String.format(Locale.US, "%02d:%02d alarmı saat uygulamasında hazırlandı.", hour, minute)
            )
        } else {
            ActionExecutionResult(false, "Cihazda alarm kurabilen bir saat uygulaması bulunamadı.")
        }
    }

    private fun setTimer(secondsTarget: String, label: String): ActionExecutionResult {
        val seconds = secondsTarget.filter { it.isDigit() }.toIntOrNull()?.coerceAtLeast(1) ?: 60
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "JARVIS Zamanlayıcı" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
            ActionExecutionResult(true, "$seconds saniyelik zamanlayıcı hazırlandı.")
        } else {
            ActionExecutionResult(false, "Zamanlayıcı uygulaması bulunamadı.")
        }
    }

    private fun openSettings(target: String): ActionExecutionResult {
        val key = target.trim().lowercase(Locale.forLanguageTag("tr-TR"))
        val action = when {
            key.contains("wifi") || key.contains("wi-fi") -> Settings.ACTION_WIFI_SETTINGS
            key.contains("bluetooth") -> Settings.ACTION_BLUETOOTH_SETTINGS
            key.contains("ekran") || key.contains("display") -> Settings.ACTION_DISPLAY_SETTINGS
            key.contains("ses") || key.contains("sound") -> Settings.ACTION_SOUND_SETTINGS
            key.contains("uygulama") || key.contains("app") -> Settings.ACTION_APPLICATION_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        return if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
            ActionExecutionResult(true, "Ayarlar paneli açıldı ($target).")
        } else {
            ActionExecutionResult(false, "İlgili ayarlar ekranı açılamadı.")
        }
    }

    private fun webSearch(query: String): ActionExecutionResult {
        if (query.isBlank()) {
            return ActionExecutionResult(false, "Arama sorgusu boş.")
        }
        val encoded = URLEncoder.encode(query, "UTF-8")
        val urlIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.google.com/search?q=$encoded")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (urlIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(urlIntent)
            ActionExecutionResult(true, "\"$query\" tarayıcıda arandı.")
        } else {
            ActionExecutionResult(false, "Web araması için tarayıcı bulunamadı.")
        }
    }

    private fun openUrl(rawUrl: String): ActionExecutionResult {
        val trimmed = rawUrl.trim()
        val safeUrl = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
            ActionExecutionResult(true, "Bağlantı açıldı: $safeUrl")
        } else {
            ActionExecutionResult(false, "Bağlantıyı açacak tarayıcı bulunamadı.")
        }
    }
}
