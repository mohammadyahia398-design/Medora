package com.example.medora.ui.components

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.medora.ui.glass.LiquidBottomTab
import com.example.medora.ui.glass.LiquidBottomTabs
import com.example.medora.ui.icons.themed
import com.example.medora.ui.theme.Dimens
import com.kyant.backdrop.Backdrop

// The bottom bar as Kyant liquid glass: icons only, and the glass capsule can be dragged
// between tabs. Android 13+. Older phones keep the flat MedoraBottomBar.
// The backdrop must be the layer that holds the screens behind the bar.
@Composable
fun MedoraLiquidBottomBar(
    backdrop: Backdrop,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    icons: List<ImageVector>,
    labels: List<String>,
    modifier: Modifier = Modifier,
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        LiquidBottomTabs(
            selectedTabIndex = { selectedIndex },
            onTabSelected = onSelect,
            backdrop = backdrop,
            tabsCount = icons.size,
            modifier = modifier,
        ) {
            icons.forEachIndexed { i, icon ->
                LiquidBottomTab(onClick = { onSelect(i) }) {
                    Image(
                        imageVector = icon.themed(),
                        contentDescription = labels[i],
                        modifier = Modifier.size(Dimens.iconL),
                        alpha = if (i == selectedIndex) 1f else 0.7f,
                    )
                }
            }
        }
    } else {
        MedoraBottomBar(modifier = modifier) {
            icons.forEachIndexed { i, icon ->
                MedoraBottomItem(
                    icon = icon,
                    label = labels[i],
                    selected = i == selectedIndex,
                    onClick = { onSelect(i) },
                )
            }
        }
    }
}
