package sbs.sanka.riichinami.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import sbs.sanka.riichinami.core.Tiles
import sbs.sanka.riichinami.data.YakuEncyclopedia

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EncyclopediaScreen(
    onBack: () -> Unit,
) {
    val categories = listOf("全部", "1番", "2番", "3~6番", "役满")
    var selectedCategory by remember { mutableStateOf("全部") }
    var query by remember { mutableStateOf("") }

    val filtered = remember(selectedCategory, query) {
        YakuEncyclopedia.entries.filter { entry ->
            val catOk = selectedCategory == "全部" || entry.category == selectedCategory
            val q = query.trim()
            val qOk = q.isEmpty() ||
                entry.name.contains(q, ignoreCase = true) ||
                entry.jpName.contains(q, ignoreCase = true) ||
                entry.description.contains(q, ignoreCase = true)
            catOk && qOk
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ParlorColors.BgAbyss),
    ) {
        // 顶部栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ParlorColors.SurfaceNavy)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = ParlorColors.TextPrimary)
            }
            Text(
                text = "日麻番种百科",
                color = ParlorColors.TextPrimary,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
            )
        }
        HorizontalDivider(color = ParlorColors.BorderSubtle)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ParlorColors.AmosCyan) },
                placeholder = { Text("搜索役种名、日文或规则说明...", color = ParlorColors.TextSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                categories.forEach { cat ->
                    val selected = cat == selectedCategory
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) ParlorColors.AmosCyan else ParlorColors.SurfaceNavy)
                            .border(
                                1.dp,
                                if (selected) ParlorColors.AmosCyan else ParlorColors.BorderSubtle,
                                RoundedCornerShape(12.dp),
                            )
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 15.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = cat,
                            color = if (selected) ParlorColors.BgAbyss else ParlorColors.TextSecondary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(filtered) { item ->
                    val parsedTiles = remember(item.example) {
                        extractExampleTiles(item.example)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(ParlorColors.SurfaceNavy)
                            .border(1.dp, ParlorColors.BorderSubtle, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = item.name,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                color = ParlorColors.TextPrimary,
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ParlorColors.AccentGold.copy(alpha = 0.16f))
                                    .border(1.dp, ParlorColors.AccentGold.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 9.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = item.hanLabel,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = ParlorColors.AccentGold,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        val ruleTag = when {
                            item.menzenOnly -> "门清限定"
                            item.kuiSagari -> "可副露（食下 -1 番）"
                            else -> "可副露"
                        }
                        Text(
                            text = "${item.jpName}  ·  $ruleTag",
                            fontSize = 12.sp,
                            color = ParlorColors.AmosCyan,
                            fontWeight = FontWeight.Medium,
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(item.description, fontSize = 13.sp, color = ParlorColors.TextSecondary)

                        Spacer(modifier = Modifier.height(8.dp))
                        if (parsedTiles.isNotEmpty()) {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ParlorColors.FeltEmeraldDark)
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                parsedTiles.forEach { t ->
                                    MahjongTileChip(tileId = t, tileSize = TileSize.MINI)
                                }
                            }
                        } else {
                            Text(
                                text = "条件：${item.example}",
                                fontSize = 12.sp,
                                color = ParlorColors.AccentGoldSoft,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun extractExampleTiles(example: String): List<Int> {
    val cleaned = example.replace("+", " ").trim()
    if (!cleaned.any { it in "mpsz" }) return emptyList()
    return try {
        Tiles.parseTilesDetailed(cleaned).tiles
    } catch (_: Exception) {
        emptyList()
    }
}
