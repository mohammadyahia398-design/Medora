package com.example.medora.ui.screens

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.medora.R
import com.example.medora.data.AppNotification
import com.example.medora.data.MedoraDatabase
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import com.example.medora.ui.components.GlassBox
import com.example.medora.ui.components.ImmersiveGlass
import com.example.medora.ui.components.MedoraGlassButton
import com.example.medora.ui.components.MedoraImmersive
import com.example.medora.ui.theme.MedoraColors
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.example.medora.ui.icons.MedoraIcons
import com.example.medora.ui.icons.themed
import com.example.medora.ui.theme.Dimens
import com.example.medora.ui.theme.Spacing
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

class NotificationsViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = MedoraDatabase.get(app).notificationDao()

    val items: StateFlow<List<AppNotification>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unread: StateFlow<Int> = dao.observeUnread()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun markRead(id: Long) { viewModelScope.launch { dao.markRead(id) } }
    fun markAllRead() { viewModelScope.launch { dao.markAllRead() } }
    fun clear() { viewModelScope.launch { dao.clear() } }
    fun remove(id: Long) { viewModelScope.launch { dao.delete(id) } }
}

private const val DAY_MS = 86_400_000L

private fun notifDayStart(t: Long): Long = Calendar.getInstance().apply {
    timeInMillis = t
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

// Time only for today; date and time for older lines.
private fun notifTimeLabel(at: Long, todayStart: Long): String {
    val format = if (at >= todayStart) {
        DateFormat.getTimeInstance(DateFormat.SHORT)
    } else {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
    }
    return format.format(Date(at))
}

// Notifications center on the dark glass scene: big title with a count, groups by time,
// an icon badge and a dot for unread. Unread rows are tinted blue glass.
@Composable
fun NotificationsScreen(onBack: () -> Unit = {}, vm: NotificationsViewModel = viewModel()) {
    val items by vm.items.collectAsState()
    val unread by vm.unread.collectAsState()
    val todayStart = remember { notifDayStart(System.currentTimeMillis()) }
    val weekStart = todayStart - 6 * DAY_MS

    MedoraImmersive { glass ->
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassBackButton(glass, onBack)
                Spacer(Modifier.width(Spacing.m))
                Text(
                    text = stringResource(R.string.b10_notif_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                if (unread > 0) {
                    Spacer(Modifier.width(Spacing.m))
                    CountBadge(unread)
                }
            }
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(Spacing.l),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                if (items.isEmpty()) {
                    Text(
                        text = stringResource(R.string.b10_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xxl),
                    )
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        if (unread > 0) {
                            NotifAction(glass, stringResource(R.string.b10_mark_read), Modifier.weight(1f)) { vm.markAllRead() }
                        }
                        NotifAction(glass, stringResource(R.string.b10_clear), Modifier.weight(1f)) { vm.clear() }
                    }
                    val onTap: (Long) -> Unit = { vm.markRead(it) }
                    val onDelete: (Long) -> Unit = { vm.remove(it) }
                    NotifGroup(glass, stringResource(R.string.b9_today), items.filter { it.at >= todayStart }, todayStart, onTap, onDelete)
                    NotifGroup(
                        glass,
                        stringResource(R.string.b10_week),
                        items.filter { it.at >= weekStart && it.at < todayStart },
                        todayStart,
                        onTap,
                        onDelete,
                    )
                    NotifGroup(glass, stringResource(R.string.b10_earlier), items.filter { it.at < weekStart }, todayStart, onTap, onDelete)
                }
            }
        }
    }
}

@Composable
private fun NotifAction(glass: LayerBackdrop, text: String, modifier: Modifier, onClick: () -> Unit) {
    MedoraGlassButton(
        onClick = onClick,
        backdrop = glass,
        modifier = modifier,
        tint = Color.White.copy(alpha = 0.10f),
        fallback = ImmersiveGlass.frostSolid,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

@Composable
private fun NotifGroup(
    glass: LayerBackdrop,
    title: String,
    list: List<AppNotification>,
    todayStart: Long,
    onTap: (Long) -> Unit,
    onDelete: (Long) -> Unit,
) {
    if (list.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = Spacing.xs),
        )
        list.forEach { NotifRow(glass, it, todayStart, onTap, onDelete) }
    }
}

@Composable
private fun NotifRow(
    glass: LayerBackdrop,
    n: AppNotification,
    todayStart: Long,
    onTap: (Long) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val isReview = n.kind == AppNotification.KIND_REVIEW
    val isStreak = n.kind == AppNotification.KIND_STREAK
    val text = when {
        isReview -> stringResource(R.string.b10_notif_review, n.value)
        isStreak -> stringResource(R.string.b11_notif_streak, n.value)
        else -> stringResource(R.string.b10_notif_task, n.value)
    }
    val deleteLabel = stringResource(R.string.b11_delete)
    GlassBox(
        backdrop = glass,
        shape = RoundedCornerShape(28.dp),
        tint = if (n.read) ImmersiveGlass.frost else MedoraColors.Sky.copy(alpha = 0.26f),
        fallback = ImmersiveGlass.frostSolid,
        onClick = if (n.read) null else ({ onTap(n.id) }),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(Dimens.touch).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.foundation.Image(
                    imageVector = (if (isReview) MedoraIcons.Study else if (isStreak) MedoraIcons.Progress else MedoraIcons.Planner).themed(),
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.iconM),
                )
            }
            Spacer(Modifier.width(Spacing.m))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (n.read) FontWeight.Normal else FontWeight.SemiBold,
                    color = Color.White.copy(alpha = if (n.read) 0.75f else 1f),
                )
                Text(
                    text = notifTimeLabel(n.at, todayStart),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.6f),
                )
            }
            if (!n.read) {
                Spacer(Modifier.width(Spacing.m))
                Box(Modifier.size(10.dp).clip(CircleShape).background(MedoraColors.Sky))
            }
            Spacer(Modifier.width(Spacing.s))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable { onDelete(n.id) }
                    .semantics { contentDescription = deleteLabel },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "✕",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.7f),
                )
            }
        }
    }
}

// Small round number (unread count).
@Composable
internal fun CountBadge(count: Int) {
    Box(
        modifier = Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (count > 99) "99" else count.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

// Entry row inside Settings: opens the center and shows the unread count.
@Composable
internal fun SettingsNotificationsGroup(onOpen: () -> Unit, vm: NotificationsViewModel = viewModel()) {
    val unread by vm.unread.collectAsState()
    SettingsGroup(title = stringResource(R.string.b10_notif_title)) {
        SettingsRow(
            icon = MedoraIcons.Bell,
            title = stringResource(R.string.b10_notif_open),
            toneIndex = 3,
            modifier = Modifier.clip(CircleShape).clickable(onClick = onOpen),
            trailing = { if (unread > 0) CountBadge(unread) },
        )
    }
}
