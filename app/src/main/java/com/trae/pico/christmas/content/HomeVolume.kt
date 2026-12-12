package com.trae.pico.christmas.content

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.Subwindow
import com.pico.spatial.ui.design.windows.SubwindowPlacement
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import kotlinx.coroutines.launch

private val CardBackground = Color(0xCC0A1826)
private val CardStroke = Color(0x33DCE9FF)
private val SnowWhite = Color(0xFFF4F8FF)
private val MutedText = Color(0xFFB9C9DD)
private val AccentGold = Color(0xFFFFC857)
private val AccentGreen = Color(0xFF57D09A)

@Composable
fun HomeVolume() {
    val context = LocalContext.current
    val scene = remember { ChristmasScene() }
    val scope = rememberCoroutineScope()

    var openedCount by remember { mutableIntStateOf(0) }
    var ready by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("雪屋正在搭建，请稍等几秒…") }
    var showWishList by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }
    val openedWishes = remember { mutableStateListOf<String>() }

    DisposableEffect(scene) {
        onDispose { scene.dispose() }
    }

    Box(Modifier.size(900.dp)) {
        SpatialView(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(scene) {
                    detectSpatialTapGesture(
                        context,
                        targetedToEntity = TargetEntity.any { scene.isGift(it) },
                    ) { event ->
                        val wish = scene.openGift(event.targetEntity)
                        if (wish != null) {
                            openedCount += 1
                            message = wish
                            openedWishes.add(wish)
                        } else if (scene.isGift(event.targetEntity)) {
                            message = "这个礼物已经拆过啦，换一个试试"
                        }
                    }
                },
            initial = { content, _ ->
                scope.launch {
                    scene.build(content)
                    ready = true
                    message = "点击树下的任意礼物盒，拆开你的圣诞惊喜"
                }
            },
            update = { _, _ -> scene.tick() },
        )

        // Floating HUD: title, counter, wish and controls.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 34.dp)
                .widthIn(max = 620.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(CardBackground)
                .border(1.dp, CardStroke, RoundedCornerShape(22.dp))
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "圣诞雪屋",
                    color = SnowWhite,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.widthIn(min = 12.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFF17364F))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "已拆 $openedCount / ${scene.totalGifts}",
                        color = AccentGold,
                        fontSize = 14.sp,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                color = MutedText,
                fontSize = 16.sp,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { showWishList = true }) {
                    Text("我的心愿单", color = SnowWhite, fontSize = 15.sp)
                }
                Button(onClick = { showGuide = true }) {
                    Text("玩法说明", color = SnowWhite, fontSize = 15.sp)
                }
            }
        }

        if (openedCount >= scene.totalGifts && scene.totalGifts > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 30.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xCC1C4A33))
                    .border(1.dp, Color(0x8857D09A), RoundedCornerShape(999.dp))
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "所有礼物都拆完了，圣诞快乐！",
                    color = AccentGreen,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }

    if (showWishList) {
        WishListPanel(
            wishes = openedWishes,
            openedCount = openedCount,
            totalGifts = scene.totalGifts,
            onClose = { showWishList = false },
        )
    }

    if (showGuide) {
        GuidePanel(onClose = { showGuide = false })
    }
}

@Composable
private fun WishListPanel(
    wishes: List<String>,
    openedCount: Int,
    totalGifts: Int,
    onClose: () -> Unit,
) {
    Subwindow(placement = SubwindowPlacement.Right) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0E2233))
                .verticalScroll(rememberScrollState())
                .padding(28.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "我的心愿单",
                    color = SnowWhite,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                )
                Button(onClick = onClose) {
                    Text("关闭", color = SnowWhite, fontSize = 14.sp)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "已拆 $openedCount / $totalGifts 个礼物盒",
                color = MutedText,
                fontSize = 14.sp,
            )
            Spacer(Modifier.height(20.dp))

            if (wishes.isEmpty()) {
                Text(
                    text = "还没有拆开礼物。回到雪屋，点一下树下的彩色盒子，把愿望收进来。",
                    color = MutedText,
                    fontSize = 15.sp,
                )
            } else {
                wishes.forEachIndexed { index, wish ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF16324A))
                            .padding(16.dp),
                    ) {
                        Text(
                            text = "第 ${index + 1} 份礼物",
                            color = AccentGold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(text = wish, color = SnowWhite, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun GuidePanel(onClose: () -> Unit) {
    Subwindow(placement = SubwindowPlacement.Left) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0E2233))
                .verticalScroll(rememberScrollState())
                .padding(28.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "玩法说明",
                    color = SnowWhite,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                )
                Button(onClick = onClose) {
                    Text("关闭", color = SnowWhite, fontSize = 14.sp)
                }
            }
            Spacer(Modifier.height(18.dp))

            GuideItem("1", "看雪", "雪屋里的雪花一直在飘，圣诞树上的星星会轻轻上下浮动。")
            GuideItem("2", "拆礼物", "用手柄射线或手势点中树下的彩色礼物盒，盒子会变金色并放大。")
            GuideItem("3", "收心愿", "每拆一个礼物盒，就会收到一句圣诞祝福，点「我的心愿单」查看全部。")
            GuideItem("4", "多窗口", "两个面板会以独立窗口贴在雪屋左右两侧，可以同时打开。")

            Spacer(Modifier.height(16.dp))
            Text(
                text = "作品由 TRAE + PICO XR 开发工具制作，全部 3D 内容使用 Spatial SDK 基础几何体实时生成。",
                color = MutedText,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun GuideItem(index: String, title: String, body: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp),
    ) {
        Box(
            modifier = Modifier
                .height(28.dp)
                .widthIn(min = 28.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xFF1D4A6B)),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = index, color = AccentGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.widthIn(min = 12.dp))
        Column {
            Text(text = title, color = SnowWhite, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(text = body, color = MutedText, fontSize = 14.sp)
        }
    }
}
