package com.example.medora.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.medora.ui.glass.LiquidButton
import com.kyant.backdrop.Backdrop

// Glass button on top of Kyant's LiquidButton. Android 13+: liquid glass that stretches under
// the finger. Older phones: a plain solid capsule.
// round = true gives an icon button (no side padding): size it from outside, e.g. Modifier.size(44.dp).
// The backdrop must be a layer that does NOT contain this button.
@Composable
fun MedoraGlassButton(
    onClick: () -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = Color.Unspecified,
    fallback: Color = MaterialTheme.colorScheme.surface,
    round: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val minHeight = if (round) 0.dp else 48.dp
    val sidePadding = if (round) 0.dp else 16.dp
    val dim = Modifier.alpha(if (enabled) 1f else 0.4f)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        LiquidButton(
            onClick = onClick,
            backdrop = backdrop,
            modifier = modifier.then(dim),
            surfaceColor = tint,
            enabled = enabled,
            minHeight = minHeight,
            horizontalPadding = sidePadding,
            content = content,
        )
    } else {
        Row(
            modifier = modifier
                .then(dim)
                .clip(CircleShape)
                .background(fallback)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .heightIn(min = minHeight)
                .padding(horizontal = sidePadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}
