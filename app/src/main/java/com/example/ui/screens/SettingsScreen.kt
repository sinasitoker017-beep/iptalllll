package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.JarvisSettings
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisOutline
import com.example.ui.theme.JarvisSuccess
import com.example.ui.theme.JarvisSurface
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.JarvisTurquoise
import com.example.ui.theme.JarvisWarning
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: JarvisSettings,
    isOnline: Boolean,
    speechRecognitionAvailable: Boolean,
    ttsAvailable: Boolean,
    ttsLanguageSupported: Boolean,
    ttsLanguageStatusText: String,
    onSetVoiceResponse: (Boolean) -> Unit,
    onSetContinuousListening: (Boolean) -> Unit,
    onSetSpeechRate: (Float) -> Unit,
    onSetPreferredLanguage: (String) -> Unit,
    onSetOfflineFallback: (Boolean) -> Unit,
    onSetConfirmSensitive: (Boolean) -> Unit,
    onSetPrimaryModel: (String) -> Unit,
    onSetCustomDirective: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var directiveDraft by remember(settings.customSystemDirective) {
        mutableStateOf(settings.customSystemDirective)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(JarvisObsidian)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.Center)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Sistem ve AI Ayarları",
                    style = MaterialTheme.typography.headlineMedium,
                    color = JarvisTextPrimary
                )
            }

            // Live Diagnostics Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                    border = BorderStroke(1.dp, JarvisOutline),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "SİSTEM DURUMU",
                            style = MaterialTheme.typography.labelSmall,
                            color = JarvisCyan
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        DiagnosticRow(
                            icon = if (isOnline) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                            label = "Bağlantı & Gemini AI Logic",
                            value = if (isOnline) "Aktif (Bulut)" else "Çevrimdışı (Yerel)",
                            isHealthy = isOnline
                        )
                        DiagnosticRow(
                            icon = Icons.Rounded.Mic,
                            label = "Android SpeechRecognizer",
                            value = if (speechRecognitionAvailable) "Kullanılabilir" else "Cihazda yok",
                            isHealthy = speechRecognitionAvailable
                        )
                        DiagnosticRow(
                            icon = Icons.Rounded.GraphicEq,
                            label = "Android TextToSpeech",
                            value = if (ttsAvailable) ttsLanguageStatusText else "Başlatılıyor / Yok",
                            isHealthy = ttsAvailable && ttsLanguageSupported
                        )
                    }
                }
            }

            // Voice & Language
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                    border = BorderStroke(1.dp, JarvisOutline),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "SESLİ İLETİŞİM",
                            style = MaterialTheme.typography.labelSmall,
                            color = JarvisCyan
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Konuşma Dili",
                            style = MaterialTheme.typography.titleMedium,
                            color = JarvisTextPrimary
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 6.dp)
                        ) {
                            listOf("tr-TR" to "Türkçe", "en-US" to "English").forEach { (tag, label) ->
                                FilterChip(
                                    selected = settings.preferredLanguage == tag,
                                    onClick = { onSetPreferredLanguage(tag) },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = JarvisCyan.copy(alpha = 0.2f),
                                        selectedLabelColor = JarvisCyan
                                    )
                                )
                            }
                        }

                        SettingSwitchRow(
                            title = "Sesli Yanıt (TTS)",
                            subtitle = "JARVIS cevaplarını sesli olarak okur. Dokunduğunuzda sözü keser.",
                            checked = settings.voiceResponseEnabled,
                            onCheckedChange = onSetVoiceResponse,
                            testTag = "switch_voice_response"
                        )

                        SettingSwitchRow(
                            title = "Eller Serbest Sürekli Dinleme",
                            subtitle = "Yanıt bitince otomatik tekrar dinler (pil tüketimini artırabilir).",
                            icon = Icons.Rounded.BatterySaver,
                            checked = settings.continuousListeningEnabled,
                            onCheckedChange = onSetContinuousListening,
                            testTag = "switch_continuous_listening"
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Konuşma Hızı: ${String.format(Locale.US, "%.2fx", settings.speechRate)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = JarvisTextSecondary
                        )
                        Slider(
                            value = settings.speechRate,
                            onValueChange = onSetSpeechRate,
                            valueRange = 0.7f..1.6f,
                            colors = SliderDefaults.colors(
                                thumbColor = JarvisCyan,
                                activeTrackColor = JarvisCyan
                            )
                        )
                    }
                }
            }

            // AI Brain & Safety
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                    border = BorderStroke(1.dp, JarvisOutline),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = JarvisTurquoise,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "YAPAY ZEKÂ VE GÜVENLİK",
                                style = MaterialTheme.typography.labelSmall,
                                color = JarvisTurquoise
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Birincil Gemini Modeli",
                            style = MaterialTheme.typography.titleMedium,
                            color = JarvisTextPrimary
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(vertical = 6.dp)
                        ) {
                            listOf(
                                "gemini-4-hydrogen" to "Gemini 4 Hydrogen (Önerilen)",
                                "gemini-3.8-flash" to "Gemini 3.8 Flash",
                                "gemini-3.5-flash-lite" to "Gemini 3.5 Flash-Lite (Ultra Hızlı)"
                            ).forEach { (modelId, label) ->
                                FilterChip(
                                    selected = settings.primaryModelName == modelId,
                                    onClick = { onSetPrimaryModel(modelId) },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = JarvisCyan.copy(alpha = 0.2f),
                                        selectedLabelColor = JarvisCyan
                                    )
                                )
                            }
                        }

                        SettingSwitchRow(
                            title = "Hassas İşlemlerde Onay Al",
                            subtitle = "Mesaj hazırlama, arama ve alarm öncesi kullanıcı onayı ister.",
                            icon = Icons.Rounded.Security,
                            checked = settings.confirmSensitiveActions,
                            onCheckedChange = onSetConfirmSensitive,
                            testTag = "switch_confirm_sensitive"
                        )

                        SettingSwitchRow(
                            title = "İnternetsiz Yerel Komut Modu",
                            subtitle = "Bağlantı kesildiğinde temel uygulama açma, alarm ve hafıza komutlarını çalıştırır.",
                            checked = settings.offlineFallbackEnabled,
                            onCheckedChange = onSetOfflineFallback,
                            testTag = "switch_offline_fallback"
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = directiveDraft,
                            onValueChange = {
                                directiveDraft = it
                                onSetCustomDirective(it)
                            },
                            label = { Text("Özel Sistem Talimatı (İsteğe Bağlı)") },
                            placeholder = { Text("Örn: Yanıtları her zaman çok kısa tut ve bana adımla hitap et.") },
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_directive_input")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticRow(
    icon: ImageVector,
    label: String,
    value: String,
    isHealthy: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isHealthy) JarvisSuccess else JarvisWarning,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = JarvisTextPrimary
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = if (isHealthy) JarvisSuccess else JarvisWarning
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    icon: ImageVector? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = JarvisCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = JarvisTextPrimary
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = JarvisTextSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = JarvisObsidian,
                checkedTrackColor = JarvisCyan
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
