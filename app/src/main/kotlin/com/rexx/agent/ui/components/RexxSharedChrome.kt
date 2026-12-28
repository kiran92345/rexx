package com.rexx.agent.ui.components

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rexx.agent.core.designsystem.components.rememberFurTextureBitmap
import com.rexx.agent.core.designsystem.theme.RexxThemeDefaults
import com.rexx.agent.core.i18n.R as I18nR
import com.rexx.agent.core.model.PermissionKind

@Composable
fun RexxScreenBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val ext = RexxThemeDefaults.colors
    val rich = RexxThemeDefaults.motion.useRichEffects
    val furBitmap = rememberFurTextureBitmap(isDark = ext.isDark, richDetail = rich)
    val vignetteBrush = Brush.verticalGradient(
        colors = if (ext.isDark) {
            listOf(
                Color(0xD9060608),
                Color(0xCC120B08),
                Color(0xE6060608)
            )
        } else {
            listOf(
                Color(0xCCF6F4F2),
                Color(0xBFEDE6E0),
                Color(0xD9F6F4F2)
            )
        }
    )
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.background)
    ) {
        Image(
            bitmap = furBitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (rich) (if (ext.isDark) 0.42f else 0.34f) else 0.16f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(vignetteBrush)
        )
        content()
    }
}

@Composable
fun RexxTopHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = RexxThemeDefaults.colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun NoInternetBanner(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.error)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.WifiOff,
            contentDescription = "No internet",
            tint = MaterialTheme.colorScheme.onError,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = "No internet connection. Cloud voice & AI need internet.",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onError,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ProminentDisclosureDialog(
    kind: PermissionKind,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val isAccessibility = kind == PermissionKind.ACCESSIBILITY
    val bodyText = if (isAccessibility) {
        "REXX uses the Android AccessibilityService API only after your explicit consent to perform requested actions (Home, Back, Recents, Notifications, Scroll) and optional deterministic messaging scripts.\n\n" +
            "• REXX is NOT an accessibility tool (isAccessibilityTool=false).\n" +
            "• REXX never acts autonomously or plans taps on its own.\n" +
            "• Banking, UPI, payment, password manager, authenticator apps, and password/OTP fields are hard-blocked.\n" +
            "• Screen content is never uploaded or sent to AI.\n\n" +
            "If you decline, REXX continues working in limited mode using Android Intents."
    } else {
        "REXX uses Android Notification Access only when you opt in to read notifications aloud after a spoken command.\n\n" +
            "• Notifications from banking, UPI, payment, and authenticator apps are hard-blocked.\n" +
            "• OTPs, PINs, and security codes are filtered out before speech.\n" +
            "• Notification text is never stored or uploaded.\n\n" +
            "If you decline, all other REXX features continue working normally."
    }

    AlertDialog(
        onDismissRequest = onDecline,
        title = {
            Text(
                text = "Prominent disclosure: ${kind.title}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Text(
                text = bodyText,
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text("I agree & continue")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDecline) {
                Text("Not now")
            }
        }
    )
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                Text(text = message, style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Silence or dismissing means No.",
                    style = MaterialTheme.typography.labelMedium,
                    color = RexxThemeDefaults.colors.textSecondary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
