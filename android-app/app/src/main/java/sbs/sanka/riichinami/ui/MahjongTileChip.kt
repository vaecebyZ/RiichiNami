package sbs.sanka.riichinami.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import sbs.sanka.riichinami.R

enum class TileSize(val width: Dp, val height: Dp) {
    MINI(26.dp, 36.dp),
    SMALL(34.dp, 47.dp),
    REGULAR(44.dp, 61.dp),
}

@DrawableRes
fun tileDrawableRes(tileId: Int, isRedFive: Boolean = false): Int {
    if (isRedFive) {
        when (tileId) {
            4 -> return R.drawable.tile_0m
            13 -> return R.drawable.tile_0p
            22 -> return R.drawable.tile_0s
        }
    }
    return when (tileId) {
        0 -> R.drawable.tile_1m
        1 -> R.drawable.tile_2m
        2 -> R.drawable.tile_3m
        3 -> R.drawable.tile_4m
        4 -> R.drawable.tile_5m
        5 -> R.drawable.tile_6m
        6 -> R.drawable.tile_7m
        7 -> R.drawable.tile_8m
        8 -> R.drawable.tile_9m
        9 -> R.drawable.tile_1p
        10 -> R.drawable.tile_2p
        11 -> R.drawable.tile_3p
        12 -> R.drawable.tile_4p
        13 -> R.drawable.tile_5p
        14 -> R.drawable.tile_6p
        15 -> R.drawable.tile_7p
        16 -> R.drawable.tile_8p
        17 -> R.drawable.tile_9p
        18 -> R.drawable.tile_1s
        19 -> R.drawable.tile_2s
        20 -> R.drawable.tile_3s
        21 -> R.drawable.tile_4s
        22 -> R.drawable.tile_5s
        23 -> R.drawable.tile_6s
        24 -> R.drawable.tile_7s
        25 -> R.drawable.tile_8s
        26 -> R.drawable.tile_9s
        27 -> R.drawable.tile_1z
        28 -> R.drawable.tile_2z
        29 -> R.drawable.tile_3z
        30 -> R.drawable.tile_4z
        31 -> R.drawable.tile_5z
        32 -> R.drawable.tile_6z
        33 -> R.drawable.tile_7z
        else -> R.drawable.tile_5z
    }
}

@Composable
fun MahjongTileChip(
    tileId: Int,
    isRedFive: Boolean = false,
    isSelected: Boolean = false,
    isWinTile: Boolean = false,
    isHorizontal: Boolean = isWinTile,
    isFaceDown: Boolean = false,
    small: Boolean = false,
    tileSize: TileSize = if (small) TileSize.SMALL else TileSize.REGULAR,
    onClick: (() -> Unit)? = null,
) {
    val liftY by animateDpAsState(
        targetValue = if (isSelected) (-7).dp else 0.dp,
        label = "tileLift",
    )

    val shape = RoundedCornerShape(if (tileSize == TileSize.MINI) 4.dp else 6.dp)
    val bevelDp = if (tileSize == TileSize.MINI) 2.5.dp else 4.dp
    val boxWidth = if (isHorizontal) tileSize.height else tileSize.width
    val boxHeight = (if (isHorizontal) tileSize.width else tileSize.height) + bevelDp
    val bevelColor = when {
        isFaceDown -> Color(0xFFF5F6F7)
        isSelected -> ParlorColors.AmosCyan
        isWinTile -> ParlorColors.AccentGold
        else -> Color(0xFFC88A3B) // 日麻黄竹背厚度感
    }

    Box(
        modifier = Modifier
            .offset(y = liftY)
            .width(boxWidth)
            .height(boxHeight)
            .shadow(if (isSelected) 8.dp else 3.dp, shape)
            .clip(shape)
            .background(bevelColor)
            .padding(bottom = bevelDp)
            .clip(shape)
            .background(if (isFaceDown) Color(0xFF0E6B4E) else Color(0xFFF5F6F7))
            .then(
                when {
                    isFaceDown -> Modifier.border(1.dp, Color(0xFF34D399), shape)
                    isSelected -> Modifier.border(2.dp, ParlorColors.AmosCyan, shape)
                    isWinTile -> Modifier.border(2.dp, ParlorColors.AccentGold, shape)
                    else -> Modifier
                }
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onClick() }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (!isFaceDown) {
            Image(
                painter = painterResource(id = tileDrawableRes(tileId, isRedFive)),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = if (isHorizontal) {
                    Modifier
                        .requiredSize(width = tileSize.width, height = tileSize.height)
                        .rotate(-90f)
                } else {
                    Modifier
                        .width(tileSize.width)
                        .height(tileSize.height)
                },
            )
        }

        if (isWinTile) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .background(ParlorColors.AccentGold, RoundedCornerShape(bottomStart = 5.dp))
                    .padding(horizontal = 3.dp, vertical = 0.5.dp),
            ) {
                Text(
                    text = "和",
                    color = Color(0xFF1F1300),
                    fontSize = 8.sp,
                    lineHeight = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}
