package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.IncomeGreen
import com.example.util.ParsedVoiceExpense
import com.example.util.VoiceExpenseParser

@Composable
fun VoiceInputDialog(
    onDismiss: () -> Unit,
    onResult: (ParsedVoiceExpense) -> Unit
) {
    val context = LocalContext.current
    var spokenText by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("মাইক্রোফোনে চাপ দিয়ে বাংলায় বলুন") }

    // SpeechRecognizer setup
    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(Unit) {
        onDispose {
            speechRecognizer?.destroy()
        }
    }

    fun startListening() {
        val hasPermission = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.RECORD_AUDIO
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        if (!hasPermission) {
            val activity = context as? android.app.Activity
            if (activity != null) {
                androidx.core.app.ActivityCompat.requestPermissions(
                    activity,
                    arrayOf(android.Manifest.permission.RECORD_AUDIO),
                    1002
                )
            }
            statusText = "মাইক্রোফোন পারমিশন প্রয়োজন। অনুগ্রহ করে অনুমতি দিন অথবা নিচে লিখুন।"
            return
        }

        if (speechRecognizer == null) {
            statusText = "আপনার ডিভাইসে স্পিচ রিকগনিশন সেবা সক্রিয় নেই। নিচে লিখুন বা সাজেশন বাছাই করুন।"
            return
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
            putExtra("android.speech.extra.EXTRA_ADDITIONAL_LANGUAGES", arrayOf("bn-IN", "bn", "en-US"))
            putExtra(RecognizerIntent.EXTRA_PROMPT, "বাংলায় বলুন...")
        }

        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                statusText = "শুনছি... বাংলায় বলুন..."
            }
            override fun onBeginningOfSpeech() {
                statusText = "শুনছি..."
            }
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListening = false
                statusText = "প্রসেস করা হচ্ছে..."
            }
            override fun onError(error: Int) {
                isListening = false
                statusText = "শুনতে সমস্যা হয়েছে। আবার চেষ্টা করুন বা নিচে লিখুন।"
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    val text = matches[0]
                    spokenText = text
                    statusText = "শনাক্ত হয়েছে: \"$text\""
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    spokenText = matches[0]
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        speechRecognizer.startListening(intent)
    }

    val micScale by animateFloatAsState(
        targetValue = if (isListening) 1.25f else 1.0f,
        animationSpec = if (isListening) infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ) else tween(200),
        label = "mic_scale"
    )

    AlertDialog(
        onDismissRequest = {
            speechRecognizer?.stopListening()
            onDismiss()
        },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("বাংলা ভয়েস ইনপুট", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = if (isListening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    ),
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                // Big Animated Microphone Button
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .scale(micScale)
                        .clip(CircleShape)
                        .background(
                            if (isListening) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.primaryContainer
                        )
                        .clickable {
                            if (isListening) {
                                speechRecognizer?.stopListening()
                                isListening = false
                            } else {
                                startListening()
                            }
                        }
                        .testTag("voice_mic_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Default.GraphicEq else Icons.Default.Mic,
                        contentDescription = "কথা বলুন",
                        tint = if (isListening) Color.White else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(38.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Editable Spoken Text field
                OutlinedTextField(
                    value = spokenText,
                    onValueChange = { spokenText = it },
                    label = { Text("শনাক্তকৃত কথা") },
                    placeholder = { Text("যেমন: বাজারে ৫০০ টাকা খরচ") },
                    singleLine = false,
                    maxLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "দ্রুত ডেমো সাজেশন (ক্লিক করুন):",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.sp
                    )
                )

                // Quick suggestions
                val suggestions = listOf(
                    "বাজারে ৫০০ টাকা খরচ",
                    "রিকশা ভাড়া ৬০ টাকা ক্যাশ",
                    "বেতন পেলাম ২৫০০০ টাকা বিকাশ",
                    "ডাক্তার ফি ১০০০ টাকা নগদ"
                )

                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    suggestions.forEach { sug ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    spokenText = sug
                                    statusText = "বাছাই করা হয়েছে: \"$sug\""
                                }
                        ) {
                            Text(
                                text = "💡 $sug",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (spokenText.isNotBlank()) {
                        val parsed = VoiceExpenseParser.parse(spokenText)
                        onResult(parsed)
                    }
                },
                enabled = spokenText.isNotBlank(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("লেনদেনে যোগ করুন")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    speechRecognizer?.stopListening()
                    onDismiss()
                }
            ) {
                Text("বাতিল")
            }
        }
    )
}
