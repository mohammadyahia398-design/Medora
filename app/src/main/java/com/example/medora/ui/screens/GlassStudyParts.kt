package com.example.medora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.medora.ui.components.GlassBox
import com.example.medora.ui.components.ImmersiveGlass
import com.example.medora.ui.theme.MedoraColors
import com.example.medora.ui.theme.Spacing
import com.kyant.backdrop.backdrops.LayerBackdrop

// Shared pieces for the study screens on the dark glass scene (exam, practice).
// Same look as the quiz: one frosted card for the question, capsule answers.

internal enum class GlassOptionState { Idle, Selected, Right, Wrong, Dim }

// One frosted glass card with an even gap between its children.
@Composable
internal fun GlassCard(
    glass: LayerBackdrop,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassBox(
        backdrop = glass,
        shape = RoundedCornerShape(28.dp),
        tint = ImmersiveGlass.frost,
        fallback = ImmersiveGlass.frostSolid,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
            content = content,
        )
    }
}

// One answer as a capsule. A thin translucent fill, not another glass layer.
@Composable
internal fun GlassOption(
    text: String,
    state: GlassOptionState,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
) {
    val shape = RoundedCornerShape(28.dp)
    val fill = when (state) {
        GlassOptionState.Right -> MedoraColors.Green.copy(alpha = 0.30f)
        GlassOptionState.Wrong -> MedoraColors.Coral.copy(alpha = 0.30f)
        GlassOptionState.Selected -> MedoraColors.Sky.copy(alpha = 0.28f)
        GlassOptionState.Dim -> Color.White.copy(alpha = 0.05f)
        GlassOptionState.Idle -> Color.White.copy(alpha = 0.10f)
    }
    val line = when (state) {
        GlassOptionState.Right -> MedoraColors.Green
        GlassOptionState.Wrong -> MedoraColors.Coral
        GlassOptionState.Selected -> MedoraColors.Sky
        else -> ImmersiveGlass.line
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(fill)
            .border(1.dp, line, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = Spacing.l, vertical = Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = if (centered) TextAlign.Center else null,
            color = Color.White.copy(alpha = if (state == GlassOptionState.Dim) 0.6f else 1f),
            modifier = Modifier.weight(1f),
        )
        if (state == GlassOptionState.Right || state == GlassOptionState.Wrong) {
            Box(
                modifier = Modifier
                    .padding(start = Spacing.m)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (state == GlassOptionState.Right) MedoraColors.Green else MedoraColors.Coral),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (state == GlassOptionState.Right) "✓" else "✕",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MedoraColors.Ink,
                )
            }
        }
    }
}

// Small round-ended choice (for example the number of questions).
@Composable
internal fun GlassChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = CircleShape
    Box(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(if (selected) MedoraColors.Sky.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.10f))
            .border(1.dp, if (selected) MedoraColors.Sky else ImmersiveGlass.line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.xl, vertical = Spacing.s),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
        )
    }
}

// Text field for the dark scene: translucent white fill, round ends.
@Composable
internal fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val fill = Color.White.copy(alpha = 0.10f)
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        enabled = enabled,
        shape = RoundedCornerShape(28.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            disabledTextColor = Color.White.copy(alpha = 0.7f),
            focusedContainerColor = fill,
            unfocusedContainerColor = fill,
            disabledContainerColor = fill,
            cursorColor = MedoraColors.Sky,
            focusedBorderColor = MedoraColors.Sky,
            unfocusedBorderColor = ImmersiveGlass.line,
            disabledBorderColor = ImmersiveGlass.line,
            focusedLabelColor = MedoraColors.Sky,
            unfocusedLabelColor = Color.White.copy(alpha = 0.7f),
            disabledLabelColor = Color.White.copy(alpha = 0.5f),
        ),
        modifier = modifier.fillMaxWidth(),
    )
}
