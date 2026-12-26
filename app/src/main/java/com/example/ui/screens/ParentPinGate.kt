package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.random.Random

@Composable
fun ParentPinGate(
    hasExistingPin: Boolean,
    pinLockoutUntilMs: Long = 0L,
    errorMessage: String?,
    onSubmitPin: (String) -> Unit,
    onSetupPin: (String) -> Unit,
    onResetForgottenPin: () -> Unit = {},
    onForgotPinFailed: () -> Unit = {},
    onClearError: () -> Unit,
    onBackToKids: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    var enteredPin by remember { mutableStateOf("") }
    var firstSetupPin by remember { mutableStateOf<String?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }
    var showForgotDialog by remember { mutableStateOf(false) }

    var remainingLockoutSeconds by remember(pinLockoutUntilMs) {
        val diff = ((pinLockoutUntilMs - System.currentTimeMillis() + 999L) / 1000L).toInt().coerceAtLeast(0)
        mutableIntStateOf(diff)
    }

    LaunchedEffect(pinLockoutUntilMs) {
        while (pinLockoutUntilMs > System.currentTimeMillis()) {
            remainingLockoutSeconds = ((pinLockoutUntilMs - System.currentTimeMillis() + 999L) / 1000L)
                .toInt().coerceAtLeast(0)
            delay(500L)
        }
        remainingLockoutSeconds = 0
    }

    val isLockedOut = remainingLockoutSeconds > 0
    val displayError = when {
        isLockedOut -> "Too many tries. Try again in ${remainingLockoutSeconds}s."
        localError != null -> localError
        else -> errorMessage
    }
    val isConfirmingSetup = !hasExistingPin && firstSetupPin != null

    val title = when {
        isLockedOut -> "Paused for Safety"
        hasExistingPin -> "Grown-Ups Only"
        isConfirmingSetup -> "Confirm Your PIN"
        else -> "Create Parent PIN"
    }
    val subtitle = when {
        isLockedOut -> "Let's wait a moment before trying the PIN again."
        hasExistingPin -> "Enter your 4-digit PIN to open parent controls."
        isConfirmingSetup -> "Enter the same 4 digits one more time."
        else -> "Choose a 4-digit PIN to keep settings safe from little fingers."
    }

    fun handleDigit(digit: String) {
        if (isLockedOut || enteredPin.length >= 4) return
        localError = null
        onClearError()
        val next = enteredPin + digit
        enteredPin = next
        if (next.length == 4) {
            if (hasExistingPin) {
                onSubmitPin(next)
                enteredPin = ""
            } else {
                val first = firstSetupPin
                if (first == null) {
                    firstSetupPin = next
                    enteredPin = ""
                } else if (first == next) {
                    onSetupPin(next)
                    enteredPin = ""
                    firstSetupPin = null
                } else {
                    localError = "PINs did not match. Please try again."
                    firstSetupPin = null
                    enteredPin = ""
                }
            }
        }
    }

    fun handleBackspace() {
        if (!isLockedOut && enteredPin.isNotEmpty()) {
            enteredPin = enteredPin.dropLast(1)
            localError = null
            onClearError()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("parent_pin_gate"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                modifier = Modifier.size(64.dp),
                shape = RoundedCornerShape(22.dp),
                color = if (isLockedOut) colors.tertiaryContainer else colors.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isLockedOut) Icons.Rounded.LockClock else Icons.Rounded.Lock,
                        contentDescription = "Parent Lock",
                        tint = if (isLockedOut) colors.onTertiaryContainer else colors.onPrimaryContainer,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(text = title, style = MaterialTheme.typography.headlineLarge, color = colors.onBackground)
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(24.dp))

            // 4 PIN Dots
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                repeat(4) { index ->
                    val filled = index < enteredPin.length
                    Surface(
                        modifier = Modifier.size(20.dp),
                        shape = CircleShape,
                        color = if (filled) colors.primary else colors.surface,
                        border = BorderStroke(
                            width = 2.dp,
                            color = if (displayError != null) colors.tertiary else if (filled) colors.primary else colors.outline
                        )
                    ) {}
                }
            }

            Spacer(Modifier.height(12.dp))
            Box(modifier = Modifier.height(24.dp), contentAlignment = Alignment.Center) {
                if (displayError != null) {
                    Text(
                        text = displayError,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.tertiary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Tactile Numeric Keypad
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("", "0", "back")
            )
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        row.forEach { key ->
                            when (key) {
                                "" -> Spacer(Modifier.size(72.dp))
                                "back" -> {
                                    Surface(
                                        onClick = { handleBackspace() },
                                        enabled = !isLockedOut,
                                        shape = CircleShape,
                                        color = colors.primaryContainer.copy(alpha = if (isLockedOut) 0.45f else 1f),
                                        modifier = Modifier
                                            .size(72.dp)
                                            .testTag("pin_key_backspace")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                                contentDescription = "Delete digit",
                                                tint = colors.onPrimaryContainer.copy(alpha = if (isLockedOut) 0.45f else 1f),
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    Surface(
                                        onClick = { handleDigit(key) },
                                        enabled = !isLockedOut,
                                        shape = CircleShape,
                                        color = colors.surface.copy(alpha = if (isLockedOut) 0.55f else 1f),
                                        border = BorderStroke(1.dp, colors.outline),
                                        modifier = Modifier
                                            .size(72.dp)
                                            .testTag("pin_key_$key")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = key,
                                                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp),
                                                color = colors.onSurface.copy(alpha = if (isLockedOut) 0.4f else 1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(
                    onClick = onBackToKids,
                    modifier = Modifier.testTag("pin_back_to_kids_button")
                ) {
                    Text("Back to Kids Home", style = MaterialTheme.typography.labelLarge, color = colors.primary)
                }
                if (hasExistingPin) {
                    TextButton(
                        onClick = { showForgotDialog = true },
                        enabled = !isLockedOut,
                        modifier = Modifier.testTag("pin_forgot_button")
                    ) {
                        Text("Forgot PIN?", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (showForgotDialog) {
        val (a, b) = remember { Random.nextInt(4, 10) to Random.nextInt(4, 10) }
        var answer by remember { mutableStateOf("") }
        var challengeError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            containerColor = colors.surface,
            title = { Text("Grown-Up Check", style = MaterialTheme.typography.headlineSmall, color = colors.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Solve this quick math problem to reset your Parent PIN:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        text = "$a × $b = ?",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.onSurface
                    )
                    OutlinedTextField(
                        value = answer,
                        onValueChange = {
                            answer = it.filter { ch -> ch.isDigit() }
                            challengeError = null
                        },
                        label = { Text("Answer") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("forgot_pin_answer_input")
                    )
                    if (challengeError != null) {
                        Text(challengeError!!, style = MaterialTheme.typography.bodySmall, color = colors.tertiary)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isLockedOut) {
                            showForgotDialog = false
                        } else if (answer.toIntOrNull() == a * b) {
                            showForgotDialog = false
                            onResetForgottenPin()
                        } else {
                            challengeError = "That's not quite right. Try again."
                            onForgotPinFailed()
                        }
                    },
                    enabled = !isLockedOut,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    ),
                    modifier = Modifier.testTag("forgot_pin_submit_button")
                ) {
                    Text("Reset PIN")
                }
            },
            dismissButton = {
                TextButton(onClick = { showForgotDialog = false }) { Text("Cancel") }
            }
        )
    }
}
