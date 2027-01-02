package com.rexx.agent.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rexx.agent.core.designsystem.components.RexxOrb
import com.rexx.agent.core.designsystem.theme.RexxThemeDefaults
import com.rexx.agent.core.i18n.R as I18nR
import com.rexx.agent.core.model.AssistantState
import com.rexx.agent.ui.components.RexxScreenBackground
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    isStartupReady: Boolean = true,
    onFinished: () -> Unit
) {
    var revealed by remember { mutableStateOf(false) }
    var minDelayElapsed by remember { mutableStateOf(false) }
    var timedOut by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.84f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessLow),
        label = "splashScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        label = "splashAlpha"
    )

    val currentOnFinished by androidx.compose.runtime.rememberUpdatedState(onFinished)
    val currentReady by androidx.compose.runtime.rememberUpdatedState(isStartupReady)

    LaunchedEffect(Unit) {
        revealed = true
        delay(950)
        minDelayElapsed = true
    }

    LaunchedEffect(Unit) {
        delay(2600)
        timedOut = true
    }

    LaunchedEffect(minDelayElapsed, isStartupReady, timedOut) {
        if (!finished && ((minDelayElapsed && isStartupReady) || timedOut)) {
            finished = true
            currentOnFinished()
        }
    }

    RexxScreenBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .alpha(alpha),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            RexxOrb(
                state = AssistantState.IDLE,
                onClick = {
                    if (!finished && (currentReady || timedOut)) {
                        finished = true
                        currentOnFinished()
                    }
                },
                size = 188.dp,
                modifier = Modifier.scale(scale)
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = stringResource(I18nR.string.app_name),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.ExtraBold,
                color = RexxThemeDefaults.colors.accentPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(I18nR.string.tagline),
                style = MaterialTheme.typography.bodyLarge,
                color = RexxThemeDefaults.colors.textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
