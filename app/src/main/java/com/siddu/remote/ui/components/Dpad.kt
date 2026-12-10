package com.siddu.remote.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.siddu.remote.R
import com.siddu.remote.ui.theme.Indigo
import com.siddu.remote.ui.theme.Ink
import com.siddu.remote.ui.theme.ShadowTint

enum class DpadKey { UP, DOWN, LEFT, RIGHT, OK }

/** Circular directional pad with a prominent central OK key, shared by the TV and Fire TV remotes. */
@Composable
fun Dpad(onKey: (DpadKey) -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(272.dp)
            .shadow(12.dp, CircleShape, ambientColor = ShadowTint, spotColor = ShadowTint)
            .background(
                Brush.radialGradient(listOf(Color.White, Color(0xFFEEF0F7))),
                CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        DpadArrow("Up", R.drawable.ic_chevron_up, { onKey(DpadKey.UP) }, Modifier.align(Alignment.TopCenter).padding(top = 12.dp))
        DpadArrow("Down", R.drawable.ic_chevron_down, { onKey(DpadKey.DOWN) }, Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
        DpadArrow("Left", R.drawable.ic_chevron_left, { onKey(DpadKey.LEFT) }, Modifier.align(Alignment.CenterStart).padding(start = 12.dp))
        DpadArrow("Right", R.drawable.ic_chevron_right, { onKey(DpadKey.RIGHT) }, Modifier.align(Alignment.CenterEnd).padding(end = 12.dp))
        KeySurface(
            label = "OK",
            repeat = false,
            onPress = { onKey(DpadKey.OK) },
            modifier = Modifier.size(96.dp),
            containerColor = com.siddu.remote.ui.theme.LocalAccent.current,
            elevation = 8.dp,
        ) {
            Text("OK", color = if (com.siddu.remote.ui.theme.LocalAccent.current == Indigo) Color.White else Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun DpadArrow(label: String, icon: Int, onPress: () -> Unit, modifier: Modifier) {
    KeySurface(
        label = label,
        repeat = true,
        onPress = onPress,
        modifier = modifier.size(72.dp),
        containerColor = Color.Transparent,
        elevation = 0.dp,
    ) { KeyIcon(icon, Ink, 34.dp) }
}
