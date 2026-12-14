package cz.linka.lightdeck.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Amber = Color(0xFFFFB300)
val PanelBg = Color(0xFF1E1E1E)
val ButtonOff = Color(0xFF333333)
val DangerRed = Color(0xFFD32F2F)
val TextDim = Color(0xFFAAAAAA)

@Composable
fun RowScope.Panel(title: String, weight: Float, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .weight(weight)
            .fillMaxHeight()
            .padding(4.dp)
            .background(PanelBg, RoundedCornerShape(12.dp))
            .padding(10.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Text(title, color = Amber, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(6.dp))
        content()
    }
}

@Composable
fun SectionLabel(text: String) {
    Spacer(Modifier.height(6.dp))
    Text(text, color = TextDim, fontSize = 13.sp)
    Spacer(Modifier.height(4.dp))
}

@Composable
fun ToggleButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedColor: Color = Amber,
    height: Dp = 48.dp,
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(height),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) selectedColor else ButtonOff,
            contentColor = if (selected) Color.Black else Color.White,
        ),
    ) {
        Text(text, fontSize = 13.sp, maxLines = 1, textAlign = TextAlign.Center)
    }
}

@Composable
fun <T> ChoiceGrid(
    items: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    columns: Int = 4,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { item ->
                    ToggleButton(
                        text = label(item),
                        selected = item == selected,
                        onClick = { onSelect(item) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun LabeledSlider(label: String, value: Float, onChange: (Float) -> Unit, valueText: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, fontSize = 13.sp, color = Color.White, modifier = Modifier.width(92.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = Amber, activeTrackColor = Amber),
        )
        Text(
            valueText ?: "${(value * 100).toInt()} %",
            fontSize = 12.sp,
            color = TextDim,
            modifier = Modifier.width(44.dp),
            textAlign = TextAlign.End,
        )
    }
}

@Composable
fun Swatch(color: Color, selected: Boolean, onClick: () -> Unit, size: Dp = 40.dp) {
    Box(
        Modifier
            .size(size)
            .border(if (selected) 3.dp else 1.dp, if (selected) Amber else Color(0xFF555555), CircleShape)
            .padding(4.dp)
            .background(color, CircleShape)
            .clickable(onClick = onClick),
    )
}

/** XY pad for pan (x) and tilt (y), values 0..1. */
@Composable
fun PositionPad(pan: Float, tilt: Float, onChange: (Float, Float) -> Unit) {
    val callback by rememberUpdatedState(onChange)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1.6f)
            .background(Color(0xFF262626), RoundedCornerShape(10.dp))
            .pointerInput(Unit) {
                detectTapGestures { p ->
                    callback((p.x / size.width).coerceIn(0f, 1f), (p.y / size.height).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val p = change.position
                    callback((p.x / size.width).coerceIn(0f, 1f), (p.y / size.height).coerceIn(0f, 1f))
                }
            },
    ) {
        Canvas(Modifier.fillMaxWidth().fillMaxHeight()) {
            val grid = Color(0xFF444444)
            drawLine(grid, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 2f)
            drawLine(grid, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2f)
            val c = Offset(pan * size.width, tilt * size.height)
            drawCircle(Amber, radius = 16f, center = c)
            drawCircle(Color.Black, radius = 6f, center = c)
        }
        Text("Pan ↔  /  Tilt ↕", color = TextDim, fontSize = 11.sp, modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp))
    }
}

/** Button that is active only while held down. */
@Composable
fun HoldButton(
    text: String,
    enabled: Boolean,
    activeColor: Color,
    onHold: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pressed by remember { mutableStateOf(false) }
    val callback by rememberUpdatedState(onHold)
    val isEnabled by rememberUpdatedState(enabled)
    val bg = when {
        !enabled -> ButtonOff
        pressed -> activeColor
        else -> activeColor.copy(alpha = 0.45f)
    }
    Box(
        modifier
            .background(bg, RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        if (isEnabled) {
                            pressed = true
                            callback(true)
                            try {
                                tryAwaitRelease()
                            } finally {
                                pressed = false
                                callback(false)
                            }
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (enabled) Color.White else TextDim,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            textAlign = TextAlign.Center,
        )
    }
}
