package cz.linka.lightdeck.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.linka.lightdeck.dmx.Controller
import cz.linka.lightdeck.dmx.Rgbw

/**
 * Momentary button like the myDMX GO flash buttons:
 * hold = active while pressed, double tap = latch on / off.
 */
@Composable
fun FlashButton(
    text: String,
    held: Boolean,
    latched: Boolean,
    onHold: (Boolean) -> Unit,
    onToggleLatch: () -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = Amber,
    height: Dp = 56.dp,
) {
    val hold by rememberUpdatedState(onHold)
    val latch by rememberUpdatedState(onToggleLatch)
    val active = held || latched
    Box(
        modifier
            .height(height)
            .background(if (active) activeColor else ButtonOff, RoundedCornerShape(12.dp))
            .border(if (latched) 3.dp else 0.dp, if (latched) Color.White else Color.Transparent, RoundedCornerShape(12.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        hold(true)
                        try {
                            tryAwaitRelease()
                        } finally {
                            hold(false)
                        }
                    },
                    onDoubleTap = { latch() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (latched) "$text 📌" else text,
            color = if (active) Color.Black else Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
    }
}

/** Palette swatch with an optional order badge; tap toggles, long press edits. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PaletteSwatch(color: Rgbw, order: Int?, onClick: () -> Unit, onLongClick: () -> Unit, size: Dp = 46.dp) {
    Box(
        Modifier
            .size(size)
            .border(if (order != null) 3.dp else 1.dp, if (order != null) Amber else Color(0xFF555555), RoundedCornerShape(10.dp))
            .padding(4.dp)
            .background(Color(color.display()), RoundedCornerShape(7.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center,
    ) {
        if (order != null) {
            Box(
                Modifier.size(20.dp).background(Color.Black, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text("$order", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Row of parameter tabs with one shared slider, like the four buttons in myDMX GO. */
@Composable
fun ParamSlider(
    params: List<String>,
    values: List<Float>,
    onChange: (Int, Float) -> Unit,
    valueText: (Int, Float) -> String = { _, v -> "${(v * 100).toInt()} %" },
    ranges: List<ClosedFloatingPointRange<Float>> = params.map { 0f..1f },
) {
    var sel by remember { mutableStateOf(params.size - 1) }
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            params.forEachIndexed { i, p ->
                ToggleButton(p, sel == i, { sel = i }, Modifier.weight(1f), height = 40.dp)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Slider(
                value = values[sel],
                onValueChange = { onChange(sel, it) },
                valueRange = ranges[sel],
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(thumbColor = Amber, activeTrackColor = Amber),
            )
            Text(
                valueText(sel, values[sel]),
                color = TextDim,
                fontSize = 12.sp,
                modifier = Modifier.width(52.dp),
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
fun ColorPickerDialog(initial: Rgbw, onDismiss: () -> Unit, onConfirm: (Rgbw) -> Unit) {
    val hsv = remember { FloatArray(3).also { android.graphics.Color.RGBToHSV(initial.r, initial.g, initial.b, it) } }
    var h by remember { mutableFloatStateOf(hsv[0]) }
    var s by remember { mutableFloatStateOf(hsv[1]) }
    var v by remember { mutableFloatStateOf(hsv[2]) }
    var w by remember { mutableFloatStateOf(initial.w / 255f) }
    val rgb = android.graphics.Color.HSVToColor(floatArrayOf(h, s, v))
    val result = Rgbw(
        android.graphics.Color.red(rgb),
        android.graphics.Color.green(rgb),
        android.graphics.Color.blue(rgb),
        (w * 255).toInt(),
    )
    val hues = listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Upravit barvu") },
        text = {
            Column {
                Box(
                    Modifier.fillMaxWidth().height(48.dp).background(Color(result.display()), RoundedCornerShape(10.dp)),
                )
                Spacer(Modifier.height(10.dp))
                Text("Odstín", fontSize = 13.sp)
                Box(Modifier.fillMaxWidth().height(10.dp).background(Brush.horizontalGradient(hues), RoundedCornerShape(5.dp)))
                Slider(value = h, onValueChange = { h = it }, valueRange = 0f..360f)
                Text("Sytost", fontSize = 13.sp)
                Slider(value = s, onValueChange = { s = it })
                Text("Jas barvy", fontSize = 13.sp)
                Slider(value = v, onValueChange = { v = it })
                Text("Bílá (LED Beamy)", fontSize = 13.sp)
                Slider(value = w, onValueChange = { w = it })
                Text(
                    "R ${result.r}  G ${result.g}  B ${result.b}  W ${result.w}",
                    color = TextDim,
                    fontSize = 12.sp,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(result) }) { Text("Uložit") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Zrušit") } },
    )
}

/** Picks one colour from the palette. */
@Composable
fun PalettePickDialog(title: String, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Controller.palette.indices.chunked(5).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { i ->
                            PaletteSwatch(Controller.palette[i], null, { onPick(i) }, { onPick(i) })
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Zavřít") } },
    )
}

@Composable
fun TextInputDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(value = text, onValueChange = { text = it.take(24) }, singleLine = true)
        },
        confirmButton = { TextButton(onClick = { onConfirm(text.trim()) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Zrušit") } },
    )
}

@Composable
fun LabeledCheckbox(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange, colors = CheckboxDefaults.colors(checkedColor = Amber))
        Text(text, fontSize = 14.sp)
    }
}
