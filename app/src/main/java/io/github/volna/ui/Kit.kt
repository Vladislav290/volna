package io.github.volna.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** A tap that gives way under the finger. */
fun Modifier.press(label: String? = null, enabled: Boolean = true, sink: Float = 0.96f, role: Role = Role.Button, onClick: () -> Unit): Modifier = composed {
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    val k by animateFloatAsState(if (down && enabled) sink else 1f, spring(0.55f, 900f), label = "press")
    graphicsLayer { scaleX = k; scaleY = k }.then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
        .clickable(touch, null, enabled, role = role, onClick = onClick)
}

@Composable
fun Group(title: String? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth()) {
        if (title != null) Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 18.dp, top = 20.dp, bottom = 8.dp))
        Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large), verticalArrangement = Arrangement.spacedBy(3.dp), content = content)
    }
}

/** One line of a list: icon, two texts, and whatever stands at the end. */
@Composable
fun Item(
    icon: ImageVector?, title: String, note: String? = null, tint: Color = MaterialTheme.colorScheme.primary, onClick: (() -> Unit)? = null, end: @Composable (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(24.dp), tint); Spacer(Modifier.width(16.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (end != null) { Spacer(Modifier.width(12.dp)); end() }
    }
}

@Composable
fun Flip(icon: ImageVector?, title: String, note: String? = null, on: Boolean, change: (Boolean) -> Unit) {
    val feel = LocalFeel.current
    val set = { v: Boolean -> feel.tap(); change(v) }
    Item(icon, title, note, onClick = { set(!on) }) { Switch(on, set, Modifier.semantics { contentDescription = title }) }
}

@Composable
fun RoundButton(icon: ImageVector, label: String, modifier: Modifier = Modifier, size: Dp = 48.dp, on: Boolean = false, shape: Shape = CircleShape, onClick: () -> Unit) {
    val s = MaterialTheme.colorScheme
    Box(modifier.press(label, sink = 0.88f, onClick = onClick).size(size).clip(shape).background(if (on) s.primary else s.surfaceContainerHigh.copy(alpha = 0.96f)), Alignment.Center) {
        Icon(icon, null, Modifier.size(size * 0.48f), if (on) s.onPrimary else s.onSurface)
    }
}

