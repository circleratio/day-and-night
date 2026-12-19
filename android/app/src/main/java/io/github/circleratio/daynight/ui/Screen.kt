// Layout of the screen (web/public/index.html and style.css).
package io.github.circleratio.daynight.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.circleratio.daynight.chart.AnnualChart
import io.github.circleratio.daynight.chart.COMPARE_STYLES
import io.github.circleratio.daynight.chart.COMPARE_TILTS
import io.github.circleratio.daynight.chart.LineStyle
import io.github.circleratio.daynight.chart.REAL_COLOR
import io.github.circleratio.daynight.chart.REAL_STYLE
import io.github.circleratio.daynight.chart.SELECTED_COLOR
import io.github.circleratio.daynight.chart.SELECTED_STYLE
import io.github.circleratio.daynight.chart.TiltChart
import io.github.circleratio.daynight.chart.dashEffect
import io.github.circleratio.daynight.chart.longitudeOf
import io.github.circleratio.daynight.model.CITIES
import io.github.circleratio.daynight.model.DAYS_IN_MONTH
import io.github.circleratio.daynight.model.REAL_TILT_DEG
import io.github.circleratio.daynight.model.SEASON_DATES
import io.github.circleratio.daynight.model.Vec3
import io.github.circleratio.daynight.model.dayLength
import io.github.circleratio.daynight.model.formatDate
import io.github.circleratio.daynight.model.formatDay
import io.github.circleratio.daynight.model.formatDifference
import io.github.circleratio.daynight.model.formatDuration
import io.github.circleratio.daynight.model.formatPlace
import io.github.circleratio.daynight.model.formatTilt
import io.github.circleratio.daynight.model.kindLabel
import io.github.circleratio.daynight.model.toDayIndex
import io.github.circleratio.daynight.view3d.View3d
import io.github.circleratio.daynight.view3d.ViewColors
import io.github.circleratio.daynight.view3d.ViewMode
import kotlin.math.roundToInt

private val GAP = 8.dp
private const val WIDE_DP = 640

/** Shows the whole app; coastline is empty until it is loaded. */
@Composable
fun Screen(state: AppState, coastline: List<List<Vec3>>) {
    AnimationDriver(state)
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val wide = maxWidth >= WIDE_DP.dp
        // First screen: results, view and inputs together; the view takes the rest
        val firstHeight = (maxHeight - 24.dp).coerceAtLeast(if (wide) 320.dp else 560.dp)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("page")) {
            Text(
                "昼夜の長さシミュレータ",
                style = Type.title.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(start = 14.dp, top = 4.dp).height(20.dp),
            )
            val mainModifier = Modifier
                .fillMaxWidth()
                .height(firstHeight)
                .padding(start = GAP, end = GAP, top = 4.dp, bottom = GAP)
            if (wide) {
                Row(mainModifier, horizontalArrangement = Arrangement.spacedBy(GAP)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(GAP)) {
                        ResultCard(state)
                        ControlsCard(state)
                    }
                    ViewCard(state, coastline, Modifier.weight(1f).fillMaxSize())
                }
            } else {
                Column(mainModifier, verticalArrangement = Arrangement.spacedBy(GAP)) {
                    ResultCard(state)
                    ViewCard(state, coastline, Modifier.weight(1f).fillMaxWidth())
                    ControlsCard(state)
                }
            }
            More(state, wide)
        }
    }
}

// ---- Parts ----

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Palette.card)
            .border(1.dp, Palette.line, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        content = content,
    )
}

@Composable
private fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    description: String? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier
            .height(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (pressed && enabled) Palette.pressed else Palette.card)
            .border(1.dp, if (enabled) Palette.border else Palette.line, RoundedCornerShape(8.dp))
            .clickable(interaction, null, enabled = enabled, role = Role.Button, onClick = onClick)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, style = Type.button.copy(color = if (enabled) Palette.text else Palette.disabled),
            maxLines = 1, softWrap = false,
        )
    }
}

/** Row of buttons sharing the width equally. */
@Composable
private fun ButtonRow(content: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), content = content)

@Composable
private fun <T> Segments(
    items: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    hasError: (T) -> Boolean = { false },
) {
    Row(
        modifier.clip(RoundedCornerShape(9.dp)).background(Palette.segments).padding(2.dp),
    ) {
        for (item in items) {
            val isSelected = item == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(36.dp)
                    .then(if (isSelected) Modifier.shadow(1.dp, RoundedCornerShape(8.dp)) else Modifier)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) Palette.card else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(item) }
                    .semantics {
                        this.selected = isSelected
                        if (hasError(item)) error("入力に誤りがあります")
                    },
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        label(item),
                        style = Type.button.copy(fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal),
                    )
                    if (hasError(item)) {
                        Spacer(Modifier.width(4.dp))
                        Box(Modifier.size(8.dp).clip(CircleShape).background(Palette.error))
                    }
                }
            }
        }
    }
}

@Composable
private fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    hasError: Boolean,
    description: String,
    modifier: Modifier = Modifier,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = Type.field,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
            .height(40.dp)
            .semantics {
                contentDescription = description
                if (hasError) error("入力に誤りがあります")
            },
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxSize()
                    .border(1.dp, if (hasError) Palette.error else Palette.border, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) { inner() }
        },
    )
}

@Composable
private fun <T> Select(
    selected: String,
    items: List<T>,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, Palette.border, RoundedCornerShape(8.dp))
                .clickable(role = Role.DropdownList) { open = true }
                .semantics { contentDescription = description }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(selected, style = Type.field, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f))
            Text("▾", style = Type.field.copy(color = Palette.subText))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (item in items) {
                DropdownMenuItem(
                    text = { Text(label(item), style = Type.field) },
                    onClick = {
                        open = false
                        onSelect(item)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccentSlider(value: Float, onValueChange: (Float) -> Unit, range: ClosedFloatingPointRange<Float>,
                         description: String) {
    // A thin track and a round thumb, like the range input of the web version
    val colors = SliderDefaults.colors(
        thumbColor = Palette.accent, activeTrackColor = Palette.accent, inactiveTrackColor = Palette.line,
    )
    val state = remember(range) { SliderState(value, 0, range) }
    // The value comes from the app state, which may round what the finger gave
    SideEffect { if (state.value != value) state.value = value }
    Slider(
        state = state,
        onValueChange = onValueChange,
        colors = colors,
        thumb = { _: SliderState -> Box(Modifier.size(22.dp).shadow(1.dp, CircleShape).background(Palette.accent, CircleShape)) },
        track = { state: SliderState ->
            SliderDefaults.Track(
                sliderState = state, colors = colors, modifier = Modifier.height(6.dp),
                thumbTrackGapSize = 0.dp, drawStopIndicator = null,
            )
        },
        modifier = Modifier.fillMaxWidth().height(36.dp).semantics { contentDescription = description },
    )
}

@Composable
private fun ErrorText(text: String?) {
    Text(text ?: "", style = Type.small.copy(color = Palette.error), modifier = Modifier.heightIn(min = 18.dp))
}

/** Panels share one place, so switching them does not move the rest of the screen. */
@Composable
private fun Panels(active: Int, content: @Composable () -> Unit) {
    Layout(content = content, modifier = Modifier.padding(top = 6.dp)) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minHeight = 0)) }
        val height = placeables.maxOf { it.height }
        layout(constraints.maxWidth, height) { placeables[active].place(0, 0) }
    }
}

// ---- Cards ----

@Composable
private fun ResultCard(state: AppState) {
    val scene = state.scene
    val longitude = longitudeOf(scene.day)
    val chosen = dayLength(scene.lat, scene.tilt, longitude)
    val real = dayLength(scene.lat, REAL_TILT_DEG, longitude)
    val difference = chosen.dayMinutes - real.dayMinutes
    Card(Modifier.testTag("result")) {
        Text(
            "${formatDate(scene.day)}　${formatPlace(scene.lat, scene.lon)}",
            style = Type.small.copy(color = Palette.subText),
        )
        val header = Type.small.copy(color = Palette.subText)
        val kind = Type.small.copy(color = Palette.error, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(20.dp))
            Row(Modifier.weight(1.2f)) {
                Text("指定 ${formatTilt(scene.tilt)} ", style = header, maxLines = 1)
                Text(kindLabel(chosen), style = kind)
            }
            Row(Modifier.weight(1.2f)) {
                Text("現実 23.44度 ", style = header, maxLines = 1)
                Text(kindLabel(real), style = kind)
            }
            Text("差", style = header, modifier = Modifier.weight(1f))
        }
        val value = Type.body.copy(fontSize = 17.sp, lineHeight = 25.sp)
        for ((name, values) in listOf(
            "昼" to listOf(formatDuration(chosen.dayMinutes), formatDuration(real.dayMinutes), formatDifference(difference)),
            "夜" to listOf(formatDuration(chosen.nightMinutes), formatDuration(real.nightMinutes), formatDifference(-difference)),
        )) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = header, modifier = Modifier.width(20.dp))
                values.forEachIndexed { i, text ->
                    Text(
                        text,
                        style = if (i == 0) value.copy(fontWeight = FontWeight.SemiBold) else value,
                        maxLines = 1, softWrap = false,
                        modifier = Modifier.weight(if (i < 2) 1.2f else 1f).testTag("result-$name-$i"),
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewCard(state: AppState, coastline: List<List<Vec3>>, modifier: Modifier) {
    val (scene3d, label) = viewFrame(state.scene, state.animation)
    Card(modifier) {
        Segments(
            ViewMode.entries, state.mode,
            label = { if (it == ViewMode.GLOBE) "地球の昼夜" else "公転軌道" },
            onSelect = state::showView,
            modifier = Modifier.width(220.dp).align(Alignment.CenterHorizontally),
        )
        View3d(
            scene3d, state.mode, state.camera, coastline,
            onCameraChange = state::moveCamera,
            onReset = state::resetCamera,
            modifier = Modifier.fillMaxWidth().weight(1f).heightIn(min = 160.dp).testTag("view3d"),
        )
        Text(
            label, style = Type.small, textAlign = TextAlign.Center, maxLines = 1,
            modifier = Modifier.fillMaxWidth().height(20.dp).padding(bottom = 0.dp).testTag("view-label"),
        )
        Spacer(Modifier.height(4.dp))
        val animation = state.animation
        ButtonRow {
            AppButton("自転を再生", { state.play(AnimationKind.ROTATION) }, Modifier.weight(1f))
            AppButton("公転を再生", { state.play(AnimationKind.ORBIT) }, Modifier.weight(1f))
            AppButton(
                if (animation != null && !animation.playing) "再開" else "一時停止",
                state::togglePause, Modifier.weight(1f), enabled = animation != null,
            )
            AppButton("日付に戻す", state::stopAnimation, Modifier.weight(1f), enabled = animation != null,
                description = "選択した日付に戻す")
        }
    }
}

@Composable
private fun ControlsCard(state: AppState) {
    Card {
        Segments(
            Panel.entries, state.panel, label = { it.label }, onSelect = state::showPanel,
            modifier = Modifier.fillMaxWidth(),
            hasError = {
                when (it) {
                    Panel.TILT -> state.tiltError
                    Panel.PLACE -> state.latError || state.lonError
                    Panel.DATE -> false
                }
            },
        )
        Panels(state.panel.ordinal) {
            TiltPanel(state)
            PlacePanel(state)
            DatePanel(state)
        }
    }
}

@Composable
private fun TiltPanel(state: AppState) {
    Column {
        Text("公転面に垂直な方向からの角度（0～90度）", style = Type.small)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField(state.tiltText, state::typeTilt, state.tiltError, "地軸の傾き",
                Modifier.weight(1f).testTag("tilt"))
            AppButton("現実の値に戻す", { state.setTilt(REAL_TILT_DEG) }, Modifier.weight(1f))
        }
        ErrorText(if (state.tiltError) "0～90の数値を入力" else null)
        AccentSlider(state.tiltSlider, state::slideTilt, 0f..90f, "地軸の傾き")
    }
}

@Composable
private fun PlacePanel(state: AppState) {
    Column {
        Text("都市", style = Type.small)
        Select(
            state.city ?: "緯度・経度で指定中", CITIES.keys.toList(), { it },
            { state.setPlace(CITIES.getValue(it)) }, "都市", Modifier.fillMaxWidth().testTag("city"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PositionField(
                "緯度（0～90度）", listOf("北緯", "南緯"), state.latSouth, state::setLatSouth,
                state.latText, state::typeLat, state.latError, 90, "lat", Modifier.weight(1f),
            )
            PositionField(
                "経度（0～180度）", listOf("東経", "西経"), state.lonWest, state::setLonWest,
                state.lonText, state::typeLon, state.lonError, 180, "lon", Modifier.weight(1f),
            )
        }
    }
}

/** Hemisphere and a number of 0 or more, since some keyboards make a minus sign hard to type. */
@Composable
private fun PositionField(
    label: String, hemispheres: List<String>, negative: Boolean, onHemisphere: (Boolean) -> Unit,
    text: String, onText: (String) -> Unit, hasError: Boolean, limit: Int, tag: String, modifier: Modifier,
) {
    Column(modifier) {
        Text(label, style = Type.small)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Select(
                hemispheres[if (negative) 1 else 0], listOf(false, true), { hemispheres[if (it) 1 else 0] },
                onHemisphere, hemispheres.joinToString("・"), Modifier.width(76.dp).testTag("$tag-sign"),
            )
            NumberField(text, onText, hasError, label, Modifier.weight(1f).testTag(tag))
        }
        ErrorText(if (hasError) "0～${limit}の数値を入力" else null)
    }
}

@Composable
private fun DatePanel(state: AppState) {
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Select("${state.month}月", (1..12).toList(), { "${it}月" }, { state.setDate(it, state.date) },
                "月", Modifier.weight(1f).testTag("month"))
            Select("${state.date}日", (1..DAYS_IN_MONTH[state.month - 1]).toList(), { "${it}日" },
                { state.setDate(state.month, it) }, "日", Modifier.weight(1f).testTag("date"))
        }
        AccentSlider(state.day.toFloat(), { state.setDay(it.roundToInt()) }, 0f..364f, "日付")
        ButtonRow {
            for ((name, date) in SEASON_DATES) {
                AppButton(name, { state.setDay(toDayIndex(date.first, date.second)) }, Modifier.weight(1f))
            }
        }
    }
}

// ---- Below the first screen ----

@Composable
private fun More(state: AppState, wide: Boolean) {
    val modifier = Modifier.padding(start = GAP, end = GAP, bottom = GAP)
    if (wide) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(GAP)) {
            Row(horizontalArrangement = Arrangement.spacedBy(GAP)) {
                Box(Modifier.weight(1f)) { AnnualCard(state) }
                Box(Modifier.weight(1f)) { TiltCard(state) }
            }
            Box(Modifier.fillMaxWidth(0.5f)) { LegendCard(state) }
        }
    } else {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(GAP)) {
            AnnualCard(state)
            TiltCard(state)
            LegendCard(state)
        }
    }
}

@Composable
private fun LegendLine(name: String, style: LineStyle) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(26.dp, 8.dp)) {
            drawLine(style.color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2),
                3 * density, pathEffect = dashEffect(style.dash))
        }
        Spacer(Modifier.width(5.dp))
        Text(name, style = Type.small.copy(color = Palette.text))
    }
}

@Composable
private fun LegendMark(name: String, color: Color, width: Dp = 11.dp, height: Dp = 11.dp, round: Boolean = true,
                       diamond: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(width, height)) {
            if (diamond) {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width / 2, 0f); lineTo(size.width, size.height / 2)
                    lineTo(size.width / 2, size.height); lineTo(0f, size.height / 2); close()
                }
                drawPath(path, color)
            } else if (round) {
                drawCircle(color)
            } else {
                drawRect(color)
            }
        }
        Spacer(Modifier.width(5.dp))
        Text(name, style = Type.small.copy(color = Palette.text))
    }
}

@Composable
private fun Legend(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        content()
    }
}

@Composable
private fun AnnualCard(state: AppState) {
    val scene = state.scene
    Card {
        Text("1年間の昼の長さ（時間）", style = Type.heading.copy(fontWeight = FontWeight.Bold))
        Spacer(Modifier.height(8.dp))
        AnnualChart(scene.lat, scene.tilt, scene.day, state.compare, state.chartCursor,
            onCursor = { state.chartCursor = it }, modifier = Modifier.testTag("annual"))
        Legend {
            LegendLine("指定 ${formatTilt(scene.tilt)}", SELECTED_STYLE)
            LegendLine("現実 ${formatTilt(REAL_TILT_DEG)}", REAL_STYLE)
            for (t in state.compare) LegendLine(formatTilt(t.toDouble()), COMPARE_STYLES.getValue(t))
        }
        val day = state.chartCursor ?: scene.day
        fun at(tilt: Double) = formatDay(dayLength(scene.lat, tilt, longitudeOf(day)))
        Text(
            "${formatDate(day)}の昼: 指定 ${at(scene.tilt)}、現実 ${at(REAL_TILT_DEG)}",
            style = Type.body.copy(fontSize = 13.sp),
            modifier = Modifier.padding(vertical = 6.dp).testTag("annual-value"),
        )
        Text("比較する傾き", style = Type.small)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            for (t in COMPARE_TILTS) {
                Row(
                    Modifier.height(40.dp).clickable(role = Role.Checkbox) { state.toggleCompare(t) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = t in state.compare, onCheckedChange = null,
                        colors = CheckboxDefaults.colors(checkedColor = Palette.accent),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(formatTilt(t.toDouble()), style = Type.body)
                }
            }
        }
    }
}

@Composable
private fun TiltCard(state: AppState) {
    val scene = state.scene
    Card {
        Text("地軸の傾きと昼の長さ（${formatDate(scene.day)}）", style = Type.heading.copy(fontWeight = FontWeight.Bold))
        Spacer(Modifier.height(8.dp))
        TiltChart(scene.lat, scene.tilt, scene.day)
        Legend {
            LegendMark("指定", SELECTED_COLOR)
            LegendMark("現実（23.44度）", REAL_COLOR, diamond = true)
        }
        Note("横軸は地軸の傾き（度）、縦軸は昼の長さ（時間）です。")
    }
}

@Composable
private fun LegendCard(state: AppState) {
    Card {
        Text("3D表示の見方", style = Type.heading.copy(fontWeight = FontWeight.Bold))
        Spacer(Modifier.height(8.dp))
        Legend {
            if (state.mode == ViewMode.GLOBE) {
                LegendMark("緯線の昼の部分", ViewColors.dayArc, 22.dp, 4.dp, round = false)
                LegendMark("緯線の夜の部分", ViewColors.nightArc, 22.dp, 4.dp, round = false)
                LegendMark("地軸", ViewColors.axis, 22.dp, 4.dp, round = false)
                LegendMark("太陽の方向", ViewColors.sun, 22.dp, 4.dp, round = false)
                LegendMark("赤道", ViewColors.equator, 22.dp, 2.dp, round = false)
                LegendMark("指定地点（裏側では輪）", ViewColors.place)
            } else {
                LegendMark("現在の地軸", ViewColors.axis, 22.dp, 4.dp, round = false)
                LegendMark("春分・夏至・秋分・冬至の地軸", ViewColors.seasonAxis, 22.dp, 4.dp, round = false)
                LegendMark("公転軌道", ViewColors.equator, 22.dp, 2.dp, round = false)
            }
        }
        Note("太陽・地球の大きさと距離、軌道の形は、見やすさを優先して実際と変えています。公転の再生では自転を省略し、指定地点を常に正午の位置に置いています。")
        Note("昼の長さは、太陽の中心が地平線より上にある時間です。公表されている日の出・日の入りから求めた長さより、東京で10分前後短くなります。")
        Note("海岸線: Natural Earth")
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = Type.small.copy(color = Palette.note), modifier = Modifier.padding(top = 6.dp))
}
