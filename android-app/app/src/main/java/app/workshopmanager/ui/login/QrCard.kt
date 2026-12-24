package app.workshopmanager.ui.login

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp

@Composable
internal fun QrCard(url: String) {
    val bitmap = remember(url) { QrBitmap.encode(url, 640).asImageBitmap() }
    Image(
        bitmap,
        "登录二维码",
        Modifier.clip(RoundedCornerShape(28.dp)).background(Color.White).padding(16.dp).size(240.dp),
    )
}
