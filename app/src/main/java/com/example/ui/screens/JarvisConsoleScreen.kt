package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.PendingPlanApproval
import com.example.R
import com.example.ai.JarvisCoreState
import com.example.ai.PlannedStep
import com.example.ai.StepExecutionStatus
import com.example.data.local.ConversationEntity
import com.example.data.local.JarvisSettings
import com.example.ui.components.ConfirmationApprovalCard
import com.example.ui.components.JarvisCoreOrb
import com.example.ui.theme.JarvisAzure
import com.example.ui.theme.JarvisCarbon
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisError
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisOutline
import com.example.ui.theme.JarvisSuccess
import com.example.ui.theme.JarvisSurface
import com.example.ui.theme.JarvisSurfaceElevated
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.JarvisTurquoise
import com.example.ui.theme.JarvisWarning

@Composable
fun JarvisConsoleScreen(
    coreState: JarvisCoreState,
    isOnline: Boolean,
    isListening: Boolean,
    isSpeaking: Boolean,
    audioLevel: Float,
    partialTranscript: String,
    settings: JarvisSettings,
    conversations: List<ConversationEntity>,
    activeSteps: List<PlannedStep>,
    pendingApproval: PendingPlanApproval?,
    attachedImageUri: Uri?,
    statusBanner: String?,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onStopSpeaking: () -> Unit,
    onStopAll: () -> Unit,
    onSubmitCommand: (String) -> Unit,
    onAttachImage: (Uri?) -> Unit,
    onApprovePlan: () -> Unit,
    onCancelPlan: () -> Unit,
    onToggleVoiceReply: (Boolean) -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var commandText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onStartListening()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAttachImage(uri)
        }
    }

    LaunchedEffect(conversations.size) {
        if (conversations.isNotEmpty()) {
            listState.animateScrollToItem(conversations.lastIndex)
        }
    }

    val handleMicTap = {
        when {
            isSpeaking -> onStopSpeaking()
            isListening -> onStopListening()
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED -> onStartListening()
            else -> audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val isBusy = coreState == JarvisCoreState.LISTENING ||
        coreState == JarvisCoreState.THINKING ||
        coreState == JarvisCoreState.EXECUTING ||
        coreState == JarvisCoreState.SPEAKING ||
        coreState == JarvisCoreState.AWAITING_CONFIRMATION

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(JarvisObsidian, JarvisCarbon, JarvisObsidian)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.Center)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Telemetry HUD
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = JarvisSurface,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(
                        1.dp,
                        if (isOnline) JarvisCyan.copy(alpha = 0.45f) else JarvisWarning.copy(alpha = 0.45f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isOnline) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = if (isOnline) JarvisCyan else JarvisWarning,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isOnline) "BULUT GEMİNİ" else "YEREL ÇEVRİMDIŞI",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOnline) JarvisCyan else JarvisWarning
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isBusy) {
                        Surface(
                            onClick = onStopAll,
                            color = JarvisError.copy(alpha = 0.16f),
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, JarvisError.copy(alpha = 0.6f)),
                            modifier = Modifier.testTag("stop_automation_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = null,
                                    tint = JarvisError,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.action_stop_all),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = JarvisError
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { onToggleVoiceReply(!settings.voiceResponseEnabled) },
                        modifier = Modifier.testTag("toggle_tts_button")
                    ) {
                        Icon(
                            imageVector = if (settings.voiceResponseEnabled) {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            },
                            contentDescription = "Sesli yanıt aç/kapat",
                            tint = if (settings.voiceResponseEnabled) JarvisCyan else JarvisTextMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Centerpiece Animated JARVIS Core
            JarvisCoreOrb(
                state = coreState,
                audioLevel = audioLevel,
                onOrbClick = handleMicTap,
                orbSize = 164.dp
            )

            AnimatedVisibility(visible = partialTranscript.isNotBlank()) {
                Surface(
                    color = JarvisSurfaceElevated,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, JarvisTurquoise.copy(alpha = 0.5f)),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = JarvisTurquoise,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = partialTranscript,
                            style = MaterialTheme.typography.bodyMedium,
                            color = JarvisTextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Status / Error Banner
            AnimatedVisibility(visible = !statusBanner.isNullOrBlank()) {
                Surface(
                    color = JarvisSurfaceElevated,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, JarvisWarning.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = JarvisWarning,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = statusBanner.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = JarvisTextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissBanner) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Bildirimi kapat",
                                tint = JarvisTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Pending Confirmation Gate
            AnimatedVisibility(visible = pendingApproval != null) {
                pendingApproval?.let { approval ->
                    ConfirmationApprovalCard(
                        pending = approval,
                        onApprove = onApprovePlan,
                        onCancel = onCancelPlan,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }

            // Active Step Execution Strip
            AnimatedVisibility(visible = activeSteps.isNotEmpty() && pendingApproval == null) {
                ActiveStepsCard(
                    steps = activeSteps,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Conversation Feed / Quick Prompts
            if (conversations.isEmpty()) {
                EmptyConsoleSuggestions(
                    onPromptClick = { prompt -> onSubmitCommand(prompt) },
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(conversations, key = { it.id }) { msg ->
                        ConversationBubble(message = msg)
                    }
                }
            }

            // Attached Image Thumbnail Chip
            AnimatedVisibility(visible = attachedImageUri != null) {
                attachedImageUri?.let { uri ->
                    Surface(
                        color = JarvisSurfaceElevated,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, JarvisCyan.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = uri,
                                contentDescription = "Seçilen görsel önizlemesi",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(MaterialTheme.shapes.small)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Görsel analiz için eklendi",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = JarvisCyan
                                )
                                Text(
                                    text = "Soru yazın veya doğrudan gönderin",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = JarvisTextSecondary
                                )
                            }
                            IconButton(
                                onClick = { onAttachImage(null) },
                                modifier = Modifier.testTag("remove_image_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Görseli kaldır",
                                    tint = JarvisTextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Command Dock
            Surface(
                color = JarvisSurface,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, JarvisOutline),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("attach_image_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = stringResource(R.string.vision_content_desc),
                            tint = if (attachedImageUri != null) JarvisCyan else JarvisTextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    OutlinedTextField(
                        value = commandText,
                        onValueChange = { commandText = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.input_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = JarvisTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (commandText.isNotBlank() || attachedImageUri != null) {
                                    onSubmitCommand(commandText)
                                    commandText = ""
                                }
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                            unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                            focusedTextColor = JarvisTextPrimary,
                            unfocusedTextColor = JarvisTextPrimary,
                            cursorColor = JarvisCyan
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("command_input")
                    )

                    if (commandText.isNotBlank() || attachedImageUri != null) {
                        IconButton(
                            onClick = {
                                onSubmitCommand(commandText)
                                commandText = ""
                            },
                            modifier = Modifier.testTag("send_command_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = stringResource(R.string.send_content_desc),
                                tint = JarvisCyan,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = handleMicTap,
                        shape = CircleShape,
                        color = if (isListening) JarvisTurquoise else JarvisCyan.copy(alpha = 0.16f),
                        border = BorderStroke(
                            1.dp,
                            if (isListening) JarvisTurquoise else JarvisCyan.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("mic_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = stringResource(R.string.mic_content_desc),
                                tint = if (isListening) JarvisObsidian else JarvisCyan,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveStepsCard(
    steps: List<PlannedStep>,
    modifier: Modifier = Modifier
) {
    Surface(
        color = JarvisSurface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, JarvisOutline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "GÖREV PLANI",
                style = MaterialTheme.typography.labelSmall,
                color = JarvisCyan
            )
            Spacer(modifier = Modifier.height(6.dp))
            steps.forEach { step ->
                Row(
                    modifier = Modifier.padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when (step.status) {
                        StepExecutionStatus.RUNNING -> CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = JarvisCyan
                        )
                        StepExecutionStatus.COMPLETED -> Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = JarvisSuccess,
                            modifier = Modifier.size(16.dp)
                        )
                        StepExecutionStatus.FAILED,
                        StepExecutionStatus.CANCELLED -> Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = JarvisError,
                            modifier = Modifier.size(16.dp)
                        )
                        else -> Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = JarvisTextMuted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${step.stepIndex}. ${step.title}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = JarvisTextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun ConversationBubble(message: ConversationEntity) {
    val isUser = message.role == "user"
    val isSystem = message.role == "system"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = when {
                isUser -> JarvisAzure.copy(alpha = 0.18f)
                isSystem -> JarvisError.copy(alpha = 0.14f)
                else -> JarvisSurface
            },
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(
                1.dp,
                when {
                    isUser -> JarvisAzure.copy(alpha = 0.45f)
                    isSystem -> JarvisError.copy(alpha = 0.45f)
                    else -> JarvisOutline
                }
            ),
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = when {
                            isUser -> "SİZ"
                            isSystem -> "SİSTEM"
                            else -> "JARVIS"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            isUser -> JarvisAzure
                            isSystem -> JarvisError
                            else -> JarvisCyan
                        }
                    )
                    Text(
                        text = "• ${message.mode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = JarvisTextMuted
                    )
                }

                if (!message.imageUri.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    AsyncImage(
                        model = Uri.parse(message.imageUri),
                        contentDescription = "Gönderilen ekran görüntüsü veya fotoğraf",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(MaterialTheme.shapes.small)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = JarvisTextPrimary
                )

                if (!message.actionSummary.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Adımlar: ${message.actionSummary}",
                        style = MaterialTheme.typography.labelSmall,
                        color = JarvisTurquoise
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyConsoleSuggestions(
    onPromptClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val quickPrompts = listOf(
        "WhatsApp'ı aç ve Ahmet'e yarın saat 10'da görüşelim mesajı hazırla",
        "Sabah 07:30 için alarm kur",
        "Wi-Fi ayarlarını aç",
        "Tercihimi kaydet: Kahvemi şekersiz içerim"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Merhaba, ben JARVIS.",
            style = MaterialTheme.typography.titleLarge,
            color = JarvisTextPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Konuşmak için çekirdeğe veya mikrofona dokunun, ya da bir komut seçin.",
            style = MaterialTheme.typography.bodyMedium,
            color = JarvisTextSecondary
        )
        Spacer(modifier = Modifier.height(14.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 4.dp)
        ) {
            items(quickPrompts) { prompt ->
                AssistChip(
                    onClick = { onPromptClick(prompt) },
                    label = {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 220.dp)
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = JarvisSurface,
                        labelColor = JarvisIceBlueCompat
                    ),
                    border = BorderStroke(1.dp, JarvisOutline),
                    modifier = Modifier.clickable { onPromptClick(prompt) }
                )
            }
        }
    }
}

private val JarvisIceBlueCompat = com.example.ui.theme.JarvisIceBlue
