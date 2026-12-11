package com.siddu.remote.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import com.siddu.remote.ui.theme.FireOrange
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.siddu.remote.ui.theme.Hairline
import com.siddu.remote.ui.theme.Indigo
import com.siddu.remote.ui.theme.Ink
import com.siddu.remote.ui.theme.Muted

/** Which remote the main screen is showing. */
enum class RemoteMode { TV, FIRE }

/** Header of the single remote: title plus shortcuts to the Sharp TV settings and the Fire TV setup. */
@Composable
fun RemoteHeader(onOpenSharp: () -> Unit, onOpenSetup: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("SIDDU REMOTE", style = MaterialTheme.typography.titleLarge, color = Ink)
            Text("Fire TV + Sharp TV", style = MaterialTheme.typography.bodyMedium, color = Muted)
        }
        TextButton(onClick = onOpenSharp) {
            Text("Sharp TV", style = MaterialTheme.typography.labelLarge, color = FireOrange)
        }
        TextButton(onClick = onOpenSetup) {
            Text("Setup", style = MaterialTheme.typography.labelLarge, color = FireOrange)
        }
    }
}
