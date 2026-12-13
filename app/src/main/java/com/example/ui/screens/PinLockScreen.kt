package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.security.LockStatus
import com.example.data.security.PinSecurityManager
import com.example.ui.utils.rememberPinHapticFeedback
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun PinLockScreen(
    userName: String,
    lockStatus: LockStatus,
    pinErrorMessage: String?,
    onSubmitPin: (String) -> Unit,
    onLockoutExpired: () -> Unit
) {
    var enteredPin by remember { mutableStateOf("") }
    var remainingMs by remember(lockStatus.lockoutEndMs) {
        mutableLongStateOf(lockStatus.remainingLockoutMillis)
    }
    val haptic = rememberPinHapticFeedback()

    val isLockedOut = remainingMs > 0L

    // Live 1-second countdown timer while locked out
    LaunchedEffect(lockStatus.lockoutEndMs) {
        if (lockStatus.lockoutEndMs > 0L) {
            while (true) {
                val left = (lockStatus.lockoutEndMs - System.currentTimeMillis()).coerceAtLeast(0L)
                remainingMs = left
                if (left <= 0L) {
                    onLockoutExpired()
                    break
                }
                delay(1000L)
            }
        } else {
            remainingMs = 0L
        }
    }

    // Clear input and trigger error haptic when an error comes back
    LaunchedEffect(pinErrorMessage, lockStatus.wrongAttempts, lockStatus.lockoutCount) {
        enteredPin = ""
        if (pinErrorMessage != null) {
            haptic.performError()
        }
    }

    fun appendDigit(digit: String) {
        if (isLockedOut || enteredPin.length >= 6) return
        haptic.performTap()
        val updated = enteredPin + digit
        enteredPin = updated
        if (updated.length == 6) {
            onSubmitPin(updated)
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Header
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 12.dp)
            ) {
                Surface(
                    color = if (isLockedOut) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    shape = CircleShape,
                    modifier = Modifier.size(68.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isLockedOut) Icons.Default.Timer else Icons.Default.Lock,
                            contentDescription = null,
                            tint = if (isLockedOut) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = if (isLockedOut) "Temporarily Locked" else "Enter 6-Digit PIN",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = userName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Center Status: Lockout Countdown OR 6-Dot PIN Indicator
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isLockedOut) {
                    val totalSeconds = (remainingMs / 1000L).toInt()
                    val minutes = totalSeconds / 60
                    val seconds = totalSeconds % 60
                    val countdownText = String.format(Locale.US, "%02d:%02d", minutes, seconds)

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lockout_countdown_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = countdownText,
                                style = MaterialTheme.typography.displaySmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Too many wrong PIN attempts. Wait 5 minutes before trying again.",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Lockout ${lockStatus.lockoutCount} of ${PinSecurityManager.MAX_LOCKOUT_CYCLES}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                } else {
                    // 6-Dot PIN indicator
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 12.dp)
                    ) {
                        for (i in 0 until 6) {
                            val filled = i < enteredPin.length
                            Surface(
                                shape = CircleShape,
                                color = if (filled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = BorderStroke(
                                    1.5.dp,
                                    if (filled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    }
                                ),
                                modifier = Modifier.size(18.dp)
                            ) {}
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (pinErrorMessage != null) {
                        Text(
                            text = pinErrorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .testTag("pin_error_message")
                        )
                    } else if (lockStatus.lockoutCount >= PinSecurityManager.MAX_LOCKOUT_CYCLES) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Final cycle: 3 wrong attempts will wipe all data and reset the app.",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        Text(
                            text = "Attempts remaining: ${PinSecurityManager.MAX_ATTEMPTS_PER_ROUND - lockStatus.wrongAttempts} of ${PinSecurityManager.MAX_ATTEMPTS_PER_ROUND}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Bottom Numeric Keypad
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9")
                )
                rows.forEach { rowDigits ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        rowDigits.forEach { digit ->
                            PinKeypadDigitButton(
                                digit = digit,
                                enabled = !isLockedOut,
                                onClick = { appendDigit(digit) }
                            )
                        }
                    }
                }

                // Bottom row: Clear, 0, Backspace
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PinKeypadActionButton(
                        icon = Icons.Default.Clear,
                        contentDescription = "Clear",
                        enabled = !isLockedOut && enteredPin.isNotEmpty(),
                        onClick = {
                            haptic.performTap()
                            enteredPin = ""
                        },
                        testTag = "pin_key_clear"
                    )

                    PinKeypadDigitButton(
                        digit = "0",
                        enabled = !isLockedOut,
                        onClick = { appendDigit("0") }
                    )

                    PinKeypadActionButton(
                        icon = Icons.AutoMirrored.Filled.Backspace,
                        contentDescription = "Backspace",
                        enabled = !isLockedOut && enteredPin.isNotEmpty(),
                        onClick = {
                            if (enteredPin.isNotEmpty()) {
                                haptic.performTap()
                                enteredPin = enteredPin.dropLast(1)
                            }
                        },
                        testTag = "pin_key_backspace"
                    )
                }
            }
        }
    }
}

@Composable
private fun PinKeypadDigitButton(
    digit: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (enabled) {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
        },
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = if (enabled) 0.35f else 0.12f)
        ),
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled) { onClick() }
            .testTag("pin_key_$digit")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = digit,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                }
            )
        }
    }
}

@Composable
private fun PinKeypadActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled) { onClick() }
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                },
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
