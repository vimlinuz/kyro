package io.github.vimlinuz.kyro

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role

@Composable
internal fun Modifier.fadeAction(
    onClickLabel: String? = null,
    role: Role? = null,
    enabled: Boolean = true,
    scaleOnPress: Boolean = false,
    onLongClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val focused by interactions.collectIsFocusedAsState()
    val opacity =
        animateFloatAsState(
            when {
                pressed -> 0.74f
                focused -> 0.85f
                else -> 1f
            },
            kyroSpring(1800f),
            label = "Press feedback",
        )
    val scale = if (scaleOnPress) animateFloatAsState(if (pressed) 0.88f else 1f, kyroSpring(1800f), label = "Button scale") else null
    return combinedClickable(
        role = role,
        enabled = enabled,
        interactionSource = interactions,
        indication = null,
        onClickLabel = onClickLabel,
        onLongClickLabel = onLongClickLabel,
        onLongClick = onLongClick,
        onClick = onClick,
    ).graphicsLayer {
        alpha = opacity.value
        scaleX = scale?.value ?: 1f
        scaleY = scaleX
    }
}
