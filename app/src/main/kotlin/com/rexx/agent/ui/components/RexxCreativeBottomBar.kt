package com.rexx.agent.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rexx.agent.core.designsystem.theme.RexxThemeDefaults

enum class RexxNavTabKind(
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME(Icons.Rounded.Home, Icons.Outlined.Home),
    COMMANDS(Icons.Rounded.GridView, Icons.Outlined.GridView),
    ROUTINES(Icons.Rounded.Bolt, Icons.Outlined.Bolt),
    HISTORY(Icons.Rounded.History, Icons.Outlined.History),
    SETTINGS(Icons.Rounded.Tune, Icons.Outlined.Tune)
}

data class CreativeTabItem(
    val id: String,
    val labelRes: Int,
    val kind: RexxNavTabKind
)

/**
 * Minimalist flagship bottom navigation bar with crisp Material vector icons,
 * smooth spring scale transitions, whisper-thin top hairline, and a sliding monochrome dot.
 */
@Composable
fun RexxCreativeBottomBar(
    items: List<CreativeTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = RexxThemeDefaults.colors
    val haptics = LocalHapticFeedback.current
    val safeIndex = selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val activeTint = if (ext.isDark) Color.White else ext.textPrimary
    val inactiveTint = ext.textSecondary.copy(alpha = if (ext.isDark) 0.72f else 0.78f)
    val dockBg = if (ext.isDark) Color(0xEB07070A) else Color(0xF5FFFFFF)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(dockBg)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(
            thickness = 0.5.dp,
            color = ext.hairline
        )
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            val tabWidth = maxWidth / items.size.coerceAtLeast(1)
            val dotOffset by animateDpAsState(
                targetValue = tabWidth * safeIndex + (tabWidth - 4.dp) / 2f,
                animationSpec = spring(dampingRatio = 0.76f, stiffness = 420f),
                label = "navDotOffset"
            )

            // Subtle sliding translucent pill behind the active tab
            Box(
                modifier = Modifier
                    .offset(x = dotOffset - (tabWidth * 0.34f - 2.dp))
                    .width(tabWidth * 0.68f)
                    .height(50.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (ext.isDark) Color(0x16FFFFFF) else Color(0x0E09090B))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                items.forEachIndexed { index, item ->
                    val isSelected = index == safeIndex
                    val labelText = stringResource(item.labelRes)
                    val tint by animateColorAsState(
                        targetValue = if (isSelected) activeTint else inactiveTint,
                        animationSpec = tween(200),
                        label = "navIconTint"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.06f else 1f,
                        animationSpec = spring(dampingRatio = 0.65f, stiffness = 450f),
                        label = "navIconScale"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .semantics {
                                selected = isSelected
                                contentDescription = labelText
                            }
                            .clickable(
                                role = Role.Tab,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(index)
                            }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isSelected) item.kind.selectedIcon else item.kind.unselectedIcon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = labelText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
