package com.example.medora.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.medora.R
import com.example.medora.data.Card
import com.example.medora.data.NoteImages
import com.example.medora.domain.Cloze
import com.example.medora.domain.Occlusion
import com.example.medora.domain.OcclusionRect
import com.example.medora.ui.components.MedoraButton
import com.example.medora.ui.components.MedoraOutlinedButton
import com.example.medora.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val MaskColor = Color(0xFF03045E)
private val HitColor = Color(0xFF8FE3A8)

// The image of an image-occlusion card. Hidden: the mask covers the answer. Revealed: the mask turns into a green frame.
@Composable
fun OcclusionCardImage(card: Card, revealed: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, card.imagePath) {
        value = withContext(Dispatchers.IO) { NoteImages.load(context, card.imagePath, 1400)?.asImageBitmap() }
    }
    val rects = remember(card.extra) { Occlusion.decode(card.extra) }
    val target = rects.getOrNull(card.ord)
    val shown = bitmap
    if (shown == null) {
        Box(modifier.height(140.dp))
    } else {
        Box(modifier.aspectRatio(shown.width.toFloat() / shown.height.toFloat()).clip(RoundedCornerShape(16.dp))) {
            Image(
                bitmap = shown,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
            Canvas(Modifier.fillMaxSize()) {
                if (target != null) {
                    val topLeft = Offset(target.x * size.width, target.y * size.height)
                    val box = Size(target.w * size.width, target.h * size.height)
                    val radius = CornerRadius(8.dp.toPx())
                    if (revealed) {
                        drawRoundRect(HitColor, topLeft, box, radius, style = Stroke(3.dp.toPx()))
                    } else {
                        drawRoundRect(MaskColor, topLeft, box, radius)
                    }
                }
            }
        }
    }
}

// The whole sentence of a cloze card, with the hidden answer in bold green.
@Composable
fun ClozeFullText(card: Card, modifier: Modifier = Modifier) {
    val text = buildAnnotatedString {
        Cloze.pieces(card.extra, card.ord).forEach { (part, hit) ->
            if (hit) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = HitColor)) { append(part) }
            } else {
                append(part)
            }
        }
    }
    Text(text = text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, modifier = modifier)
}

@Composable
fun ClozeEditorDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var field by remember { mutableStateOf(TextFieldValue("")) }
    val raw = field.text
    val count = Cloze.ords(raw).size
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.b12_cloze_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                Text(stringResource(R.string.b12_cloze_hint), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = field,
                    onValueChange = { field = it },
                    label = { Text(stringResource(R.string.b12_cloze_text)) },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
                MedoraOutlinedButton(
                    text = stringResource(R.string.b12_cloze_hide),
                    onClick = {
                        val sel = field.selection
                        if (!sel.collapsed) {
                            val wrapped = Cloze.wrap(raw, sel.min, sel.max, Cloze.nextOrd(raw))
                            field = TextFieldValue(wrapped, TextRange(wrapped.length))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (count > 0) {
                    Text(stringResource(R.string.b12_cloze_count, count), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(raw.trim()) }, enabled = count > 0) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

// Pick an image, drag with a finger to draw masks, save: one card for each mask.
@Composable
fun OcclusionEditorDialog(onDismiss: () -> Unit, onSave: (String, List<OcclusionRect>) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var path by remember { mutableStateOf<String?>(null) }
    var bitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    var rects by remember { mutableStateOf(listOf<OcclusionRect>()) }
    var drag by remember { mutableStateOf<Pair<Offset, Offset>?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val line = withContext(Dispatchers.IO) { NoteImages.save(context, uri) }
                val saved = line?.let { NoteImages.pathOf(it) }
                val bmp = if (saved == null) null else withContext(Dispatchers.IO) {
                    NoteImages.load(context, saved, 1400)?.asImageBitmap()
                }
                if (saved == null || bmp == null) {
                    failed = true
                } else {
                    failed = false
                    path = saved
                    bitmap = bmp
                    rects = emptyList()
                }
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.fillMaxSize().padding(Spacing.l),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                Text(stringResource(R.string.b12_occ_title), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.b12_occ_hint), style = MaterialTheme.typography.bodySmall)
                val shown = bitmap
                if (shown == null) {
                    MedoraButton(
                        text = stringResource(R.string.b12_occ_pick),
                        onClick = { picker.launch("image/*") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (failed) Text(stringResource(R.string.b12_occ_failed), style = MaterialTheme.typography.bodyMedium)
                    Box(Modifier.weight(1f))
                } else {
                    val ratio = shown.width.toFloat() / shown.height.toFloat()
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier
                                .aspectRatio(ratio)
                                .clip(RoundedCornerShape(16.dp))
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { drag = it to it },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            drag = drag?.copy(second = change.position)
                                        },
                                        onDragEnd = {
                                            val d = drag
                                            drag = null
                                            if (d != null && size.width > 0 && size.height > 0) {
                                                val w = size.width.toFloat()
                                                val h = size.height.toFloat()
                                                val x1 = (minOf(d.first.x, d.second.x) / w).coerceIn(0f, 1f)
                                                val y1 = (minOf(d.first.y, d.second.y) / h).coerceIn(0f, 1f)
                                                val x2 = (maxOf(d.first.x, d.second.x) / w).coerceIn(0f, 1f)
                                                val y2 = (maxOf(d.first.y, d.second.y) / h).coerceIn(0f, 1f)
                                                if (x2 - x1 > 0.03f && y2 - y1 > 0.03f) {
                                                    rects = rects + OcclusionRect(x1, y1, x2 - x1, y2 - y1)
                                                }
                                            }
                                        },
                                        onDragCancel = { drag = null },
                                    )
                                },
                        ) {
                            Image(
                                bitmap = shown,
                                contentDescription = null,
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Canvas(Modifier.fillMaxSize()) {
                                val radius = CornerRadius(8.dp.toPx())
                                rects.forEach {
                                    val topLeft = Offset(it.x * size.width, it.y * size.height)
                                    val box = Size(it.w * size.width, it.h * size.height)
                                    drawRoundRect(MaskColor.copy(alpha = 0.8f), topLeft, box, radius)
                                    drawRoundRect(HitColor, topLeft, box, radius, style = Stroke(2.dp.toPx()))
                                }
                                drag?.let { d ->
                                    val topLeft = Offset(minOf(d.first.x, d.second.x), minOf(d.first.y, d.second.y))
                                    val box = Size(kotlin.math.abs(d.first.x - d.second.x), kotlin.math.abs(d.first.y - d.second.y))
                                    drawRoundRect(HitColor, topLeft, box, radius, style = Stroke(2.dp.toPx()))
                                }
                            }
                        }
                    }
                    Text(stringResource(R.string.b12_occ_count, rects.size), style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                        MedoraOutlinedButton(
                            text = stringResource(R.string.b12_occ_undo),
                            onClick = { rects = rects.dropLast(1) },
                            modifier = Modifier.weight(1f),
                        )
                        MedoraOutlinedButton(
                            text = stringResource(R.string.b12_occ_other),
                            onClick = { picker.launch("image/*") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                    val p = path
                    if (p != null && rects.isNotEmpty()) {
                        MedoraButton(
                            text = stringResource(R.string.save),
                            onClick = { onSave(p, rects) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}
