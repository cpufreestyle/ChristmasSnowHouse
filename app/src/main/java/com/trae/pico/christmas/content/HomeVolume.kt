package com.trae.pico.christmas.content

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.pico.spatial.ui.foundation.content.SpatialView
import kotlinx.coroutines.launch

@Composable
fun HomeVolume() {
    val context = LocalContext.current
    val scene = remember { ChristmasScene(context) }
    val scope = rememberCoroutineScope()
    DisposableEffect(scene) { onDispose { scene.dispose() } }
    SpatialView(modifier=Modifier.fillMaxSize(), initial={ content,_ ->
        scope.launch {
            scene.build(content)
            android.util.Log.i("Northlight","Ready")
            while(true) withFrameNanos { scene.tick() }
        }
    },update={_,_->})
}
