package com.kmoji.keyboard.ui.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.kmoji.keyboard.R
import com.kmoji.keyboard.ui.components.StickerAsyncImage
import com.kmoji.keyboard.ui.theme.KmojiTheme

@Composable
internal fun ImeBottomPackBar(
    selectedPackId: String,
    onSelectPack: (String) -> Unit,
    onOpenStudio: () -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(KmojiTheme.colors.imeToolbarSurface)
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .testTag("ime_bottom_pack_bar"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item {
            ImePackIconButton(
                iconRes = R.drawable.ic_kmoji_recent,
                label = "Gần đây",
                selected = selectedPackId == IME_PACK_RECENT,
                tag = "ime_pack_recent",
                onClick = { onSelectPack(IME_PACK_RECENT) }
            )
        }
        item {
            ImePackIconButton(
                iconRes = R.drawable.ic_kmoji_favorite_filled,
                label = "Yêu thích",
                selected = selectedPackId == IME_PACK_FAVORITES,
                tag = "ime_pack_favorites",
                onClick = { onSelectPack(IME_PACK_FAVORITES) }
            )
        }
        items(DemoFixtures.myPacks, key = { it.pack.packId }) { packDetail ->
            ImePackDetailChip(
                packDetail = packDetail,
                selected = selectedPackId == packDetail.pack.packId,
                onClick = { onSelectPack(packDetail.pack.packId) }
            )
        }
        item {
            ImePackIconButton(
                iconRes = R.drawable.ic_kmoji_add,
                label = "Tạo mới",
                selected = false,
                tag = "ime_pack_add_studio",
                onClick = onOpenStudio
            )
        }
    }
}

@Composable
private fun ImePackDetailChip(
    packDetail: DemoPackDetail,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("ime_pack_${packDetail.pack.packId}"),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) colors.imeAccentContainer else colors.imeToolbarSurface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (packDetail.isCustom) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_kmoji_my_pack),
                    contentDescription = packDetail.pack.title,
                    tint = if (selected) colors.imeAccent else colors.imeTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                StickerAsyncImage(
                    model = packDetail.pack.previewModels.firstOrNull(),
                    contentDescription = packDetail.pack.title,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = packDetail.pack.title,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) colors.imeAccent else colors.imeTextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ImePackIconButton(
    iconRes: Int,
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    val colors = KmojiTheme.colors
    Surface(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) colors.imeAccentContainer else colors.imeToolbarSurface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = label,
                tint = if (selected) colors.imeAccent else colors.imeTextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) colors.imeAccent else colors.imeTextPrimary
            )
        }
    }
}

@Composable
internal fun ImeNavInsetPreviewBar(mode: HyperOsNavInsetMode) {
    if (mode.insetDp <= 0) return
    val colors = KmojiTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(mode.insetDp.dp)
            .background(colors.imeBackground)
            .testTag("ime_nav_inset_bar"),
        contentAlignment = Alignment.Center
    ) {
        if (mode == HyperOsNavInsetMode.GESTURE) {
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.imeTextSecondary.copy(alpha = 0.45f))
            )
        } else {
            Text(
                text = "Thanh điều hướng 3 nút (${mode.insetDp}dp)",
                style = MaterialTheme.typography.labelSmall,
                color = colors.imeTextSecondary
            )
        }
    }
}
