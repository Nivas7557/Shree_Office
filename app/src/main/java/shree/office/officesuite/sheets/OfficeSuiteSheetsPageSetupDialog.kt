package shree.office.officesuite

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatClear
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatPaint
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Margin
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.StayCurrentLandscape
import androidx.compose.material.icons.outlined.StayCurrentPortrait
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WrapText
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.FormatColorText
import androidx.compose.material.icons.outlined.FormatShapes
import androidx.compose.material.icons.outlined.TableRows
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import shree.office.engine.FormulaCatalog
import shree.office.engine.PrintEngine
import shree.office.engine.SheetPageBreakPlan
import shree.office.model.SheetCell
import shree.office.model.Worksheet
import shree.office.ui.components.CrystalFloatingPopup
import shree.office.ui.components.LocalGlassPopupsEnabled
import shree.office.ui.components.LocalTapAgainContextEnabled
import shree.office.ui.components.renderNodeScrollLayer
import shree.office.ui.components.springPressScale
import shree.office.ui.theme.LocalCrystalTheme
import kotlin.math.abs
import kotlin.math.roundToInt


// Excel-style 4-tab Page Setup dialog: Page, Margins, Header/Footer, Sheet (with Print Titles)
@Composable
fun WsPageSetupDialog(
    initial: WsPageSetup,
    onDismiss: () -> Unit,
    onOpenPrintPreview: (() -> Unit)? = null,
    onApply: (WsPageSetup) -> Unit
) {
    val p = LocalWsPalette.current
    val tabs = listOf("Page", "Margins", "Header/Footer", "Sheet")
    var activeTab by remember { mutableStateOf(3) } // Default to Sheet when opened for Print Titles or quick tweak

    var orientation by remember { mutableStateOf(initial.orientation) }
    var paperSize by remember { mutableStateOf(initial.paperSize) }
    var showPaperMenu by remember { mutableStateOf(false) }
    var scaleModeFit by remember { mutableStateOf(initial.fitWidthPages > 0 || initial.fitHeightPages > 0 || initial.fitToOnePage) }
    var scalePctText by remember { mutableStateOf(initial.fitScalePct.toString()) }
    var fitWText by remember { mutableStateOf((if (initial.fitWidthPages > 0) initial.fitWidthPages else 1).toString()) }
    var fitHText by remember { mutableStateOf((if (initial.fitHeightPages > 0) initial.fitHeightPages else 1).toString()) }

    var marginPreset by remember { mutableStateOf(initial.marginPreset) }
    var showMarginMenu by remember { mutableStateOf(false) }
    var left by remember { mutableStateOf(initial.leftIn.toString()) }
    var right by remember { mutableStateOf(initial.rightIn.toString()) }
    var top by remember { mutableStateOf(initial.topIn.toString()) }
    var bottom by remember { mutableStateOf(initial.bottomIn.toString()) }
    var headerIn by remember { mutableStateOf(initial.headerIn.toString()) }
    var footerIn by remember { mutableStateOf(initial.footerIn.toString()) }

    var headerText by remember { mutableStateOf(initial.headerText) }
    var footerText by remember { mutableStateOf(initial.footerText) }

    var printArea by remember { mutableStateOf(initial.printArea.orEmpty()) }
    var titleRows by remember { mutableStateOf(initial.printTitleRows.ifBlank { if (initial.repeatHeaderRow) "1:1" else "" }) }
    var titleCols by remember { mutableStateOf(initial.printTitleCols.ifBlank { if (initial.repeatHeaderCol) "A:A" else "" }) }
    var printGridlines by remember { mutableStateOf(initial.printGridlines) }
    var printHeadings by remember { mutableStateOf(initial.printHeadings) }
    var order by remember { mutableStateOf(initial.pageOrder) }

    fun buildResult(): WsPageSetup {
        val cleanRows = titleRows.trim()
        val cleanCols = titleCols.trim()
        return initial.copy(
            orientation = orientation,
            paperSize = paperSize,
            fitToOnePage = scaleModeFit && fitWText.toIntOrNull() == 1 && fitHText.toIntOrNull() == 1,
            fitScalePct = (scalePctText.toIntOrNull() ?: initial.fitScalePct).coerceIn(10, 400),
            fitWidthPages = if (scaleModeFit) (fitWText.toIntOrNull() ?: 1).coerceIn(0, 10) else 0,
            fitHeightPages = if (scaleModeFit) (fitHText.toIntOrNull() ?: 1).coerceIn(0, 10) else 0,
            marginPreset = marginPreset,
            leftIn = (left.toFloatOrNull() ?: initial.leftIn).coerceIn(0.1f, 2.5f),
            rightIn = (right.toFloatOrNull() ?: initial.rightIn).coerceIn(0.1f, 2.5f),
            topIn = (top.toFloatOrNull() ?: initial.topIn).coerceIn(0.1f, 2.5f),
            bottomIn = (bottom.toFloatOrNull() ?: initial.bottomIn).coerceIn(0.1f, 2.5f),
            headerIn = (headerIn.toFloatOrNull() ?: initial.headerIn).coerceIn(0.0f, 1.5f),
            footerIn = (footerIn.toFloatOrNull() ?: initial.footerIn).coerceIn(0.0f, 1.5f),
            headerText = headerText,
            footerText = footerText,
            printArea = printArea.trim().ifBlank { null },
            printTitleRows = cleanRows,
            printTitleCols = cleanCols,
            repeatHeaderRow = cleanRows.isNotBlank(),
            repeatHeaderCol = cleanCols.isNotBlank(),
            printGridlines = printGridlines,
            printHeadings = printHeadings,
            pageOrder = order
        )
    }

    val crystal = LocalCrystalTheme.current
    val glassEnabled = LocalGlassPopupsEnabled.current
    val dialogShape = RoundedCornerShape(18.dp)
    val dialogBg = if (glassEnabled) p.glassPopoverBg else p.elevatedBg

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .widthIn(max = 360.dp)
                .shadow(14.dp, dialogShape, clip = false)
                .clip(dialogShape)
                .background(dialogBg)
                .then(
                    if (glassEnabled) {
                        Modifier
                            .background(crystal.cardGradient)
                            .border(1.dp, crystal.specularRim, dialogShape)
                    } else {
                        Modifier.border(0.8.dp, p.divider, dialogShape)
                    }
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Dialog Title
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Page Setup", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                Icon(Icons.Outlined.Close, contentDescription = "Close", tint = p.textMuted, modifier = Modifier.size(19.dp).clickable(onClick = onDismiss))
            }

            // Desktop Excel-style tab strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(p.inputBg)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                tabs.forEachIndexed { idx, label ->
                    val sel = activeTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (sel) p.elevatedBg else Color.Transparent)
                            .border(if (sel) 0.7.dp else 0.dp, if (sel) p.sheetsGreen.copy(alpha = 0.6f) else Color.Transparent, RoundedCornerShape(6.dp))
                            .clickable { activeTab = idx }
                            .padding(vertical = 7.dp)
                            .testTag("page_setup_tab_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 10.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            color = if (sel) p.sheetsGreen else p.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Tab body content
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(255.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                when (activeTab) {
                    0 -> {
                        // Page Tab: Orientation, Scaling, Paper Size
                        Text("Orientation", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf("Portrait", "Landscape").forEach { mode ->
                                val sel = orientation.equals(mode, ignoreCase = true)
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (sel) p.sheetsGreen.copy(alpha = 0.14f) else p.inputBg)
                                        .border(if (sel) 1.dp else 0.6.dp, if (sel) p.sheetsGreen else p.divider, RoundedCornerShape(7.dp))
                                        .clickable { orientation = mode }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        Modifier
                                            .size(if (mode == "Landscape") 18.dp else 12.dp, if (mode == "Landscape") 12.dp else 16.dp)
                                            .background(Color.White, RoundedCornerShape(1.5.dp))
                                            .border(1.dp, if (sel) p.sheetsGreen else p.strongDivider, RoundedCornerShape(1.5.dp))
                                    )
                                    Text(mode, fontSize = 11.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = p.textPrimary)
                                }
                            }
                        }

                        Text("Paper size", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(p.inputBg)
                                    .border(0.7.dp, p.divider, RoundedCornerShape(7.dp))
                                    .clickable { showPaperMenu = true }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(paperSize, fontSize = 12.sp, color = p.textPrimary)
                                Icon(Icons.Outlined.KeyboardArrowDown, null, tint = p.textSecondary, modifier = Modifier.size(16.dp))
                            }
                            CrystalFloatingPopup(expanded = showPaperMenu, onDismissRequest = { showPaperMenu = false }) {
                                listOf("A4", "Letter", "Legal", "A5", "A3").forEach { sz ->
                                    WsMenuItem(sz, { paperSize = sz; showPaperMenu = false }, selected = sz.equals(paperSize, true))
                                }
                            }
                        }

                        Text("Scaling", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { scaleModeFit = false }) {
                            RadioButton(selected = !scaleModeFit, onClick = { scaleModeFit = false }, colors = RadioButtonDefaults.colors(selectedColor = p.sheetsGreen))
                            Text("Adjust to", fontSize = 11.5.sp, color = p.textPrimary, modifier = Modifier.width(66.dp))
                            OutlinedTextField(
                                value = scalePctText,
                                onValueChange = { scalePctText = it.filter(Char::isDigit).take(3) },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 11.5.sp, color = p.textPrimary),
                                modifier = Modifier.width(68.dp).height(48.dp)
                            )
                            Text(" % normal", fontSize = 11.sp, color = p.textSecondary)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { scaleModeFit = true }) {
                            RadioButton(selected = scaleModeFit, onClick = { scaleModeFit = true }, colors = RadioButtonDefaults.colors(selectedColor = p.sheetsGreen))
                            Text("Fit to", fontSize = 11.5.sp, color = p.textPrimary, modifier = Modifier.width(42.dp))
                            OutlinedTextField(
                                value = fitWText,
                                onValueChange = { fitWText = it.filter(Char::isDigit).take(2) },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 11.5.sp, color = p.textPrimary),
                                modifier = Modifier.width(52.dp).height(48.dp)
                            )
                            Text(" W × ", fontSize = 11.sp, color = p.textSecondary)
                            OutlinedTextField(
                                value = fitHText,
                                onValueChange = { fitHText = it.filter(Char::isDigit).take(2) },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 11.5.sp, color = p.textPrimary),
                                modifier = Modifier.width(52.dp).height(48.dp)
                            )
                            Text(" H", fontSize = 11.sp, color = p.textSecondary)
                        }
                    }

                    1 -> {
                        // Margins Tab: Preset dropdown + 6 numeric margin fields
                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(p.inputBg)
                                    .border(0.7.dp, p.divider, RoundedCornerShape(7.dp))
                                    .clickable { showMarginMenu = true }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Preset: $marginPreset", fontSize = 11.5.sp, color = p.textPrimary)
                                Icon(Icons.Outlined.KeyboardArrowDown, null, tint = p.textSecondary, modifier = Modifier.size(16.dp))
                            }
                            CrystalFloatingPopup(expanded = showMarginMenu, onDismissRequest = { showMarginMenu = false }) {
                                listOf(
                                    "Normal" to listOf("0.7", "0.7", "0.75", "0.75"),
                                    "Narrow" to listOf("0.25", "0.25", "0.35", "0.35"),
                                    "Wide" to listOf("1.0", "1.0", "1.0", "1.0")
                                ).forEach { (preset, vals) ->
                                    WsMenuItem(preset, {
                                        marginPreset = preset
                                        left = vals[0]; right = vals[1]; top = vals[2]; bottom = vals[3]
                                        showMarginMenu = false
                                    }, selected = marginPreset == preset)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                WsMarginRow("Top (in):", top) { top = it; marginPreset = "Custom" }
                                WsMarginRow("Left (in):", left) { left = it; marginPreset = "Custom" }
                                WsMarginRow("Header:", headerIn) { headerIn = it }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                WsMarginRow("Bottom:", bottom) { bottom = it; marginPreset = "Custom" }
                                WsMarginRow("Right:", right) { right = it; marginPreset = "Custom" }
                                WsMarginRow("Footer:", footerIn) { footerIn = it }
                            }
                        }
                    }

                    2 -> {
                        // Header / Footer Tab
                        Text("Custom Header", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                        OutlinedTextField(
                            value = headerText,
                            onValueChange = { headerText = it },
                            placeholder = { Text("Sheet title, date, or company", fontSize = 11.sp) },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 12.sp, color = p.textPrimary),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("&Sheet", "&Date", "&Title").forEach { token ->
                                Text(
                                    token,
                                    fontSize = 10.sp,
                                    color = p.sheetsGreen,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(p.sheetsGreen.copy(alpha = 0.12f))
                                        .clickable { headerText = (headerText + " $token").trim() }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text("Custom Footer", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                        OutlinedTextField(
                            value = footerText,
                            onValueChange = { footerText = it },
                            placeholder = { Text("Page &P of &N  •  Shree Office", fontSize = 11.sp) },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 12.sp, color = p.textPrimary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    else -> {
                        // Sheet Tab: Print Area, Print Titles, Print Options, Page Order (matching Excel video)
                        WsMarginRow("Print area:", printArea, placeholder = "e.g. A1:F20") { printArea = it }
                        HorizontalDivider(color = p.divider, thickness = 0.6.dp)
                        Text("Print titles", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.textSecondary)
                        WsMarginRow("Rows to repeat at top:", titleRows, placeholder = "e.g. 1:1") { titleRows = it }
                        WsMarginRow("Columns to repeat at left:", titleCols, placeholder = "e.g. A:A") { titleCols = it }
                        HorizontalDivider(color = p.divider, thickness = 0.6.dp)
                        Text("Print", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.textSecondary)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { printGridlines = !printGridlines }) {
                                Checkbox(checked = printGridlines, onCheckedChange = { printGridlines = it }, colors = CheckboxDefaults.colors(checkedColor = p.sheetsGreen))
                                Text("Gridlines", fontSize = 11.5.sp, color = p.textPrimary)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { printHeadings = !printHeadings }) {
                                Checkbox(checked = printHeadings, onCheckedChange = { printHeadings = it }, colors = CheckboxDefaults.colors(checkedColor = p.sheetsGreen))
                                Text("Row & col headings", fontSize = 11.5.sp, color = p.textPrimary)
                            }
                        }
                        Text("Page order", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.textSecondary)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { order = WsPageOrder.DOWN_THEN_OVER }) {
                                    RadioButton(selected = order == WsPageOrder.DOWN_THEN_OVER, onClick = { order = WsPageOrder.DOWN_THEN_OVER }, colors = RadioButtonDefaults.colors(selectedColor = p.sheetsGreen))
                                    Text("Down, then over", fontSize = 11.5.sp, color = p.textPrimary)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { order = WsPageOrder.OVER_THEN_DOWN }) {
                                    RadioButton(selected = order == WsPageOrder.OVER_THEN_DOWN, onClick = { order = WsPageOrder.OVER_THEN_DOWN }, colors = RadioButtonDefaults.colors(selectedColor = p.sheetsGreen))
                                    Text("Over, then down", fontSize = 11.5.sp, color = p.textPrimary)
                                }
                            }
                            WsPageOrderDiagram(downThenOver = order == WsPageOrder.DOWN_THEN_OVER, size = 44.dp)
                        }
                    }
                }
            }

            HorizontalDivider(color = p.divider, thickness = 0.6.dp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                if (onOpenPrintPreview != null) {
                    OutlinedButton(
                        onClick = {
                            onApply(buildResult())
                            onOpenPrintPreview()
                        },
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier.testTag("page_setup_preview_btn")
                    ) {
                        Icon(Icons.Outlined.Print, contentDescription = null, tint = p.sheetsGreen, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Preview", fontSize = 11.5.sp, color = p.textPrimary)
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(7.dp)) {
                        Text("Cancel", fontSize = 11.5.sp, color = p.textPrimary)
                    }
                    Button(
                        onClick = { onApply(buildResult()) },
                        shape = RoundedCornerShape(7.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = p.sheetsGreen, contentColor = Color.White),
                        modifier = Modifier.testTag("page_setup_ok_btn")
                    ) {
                        Text("OK", fontSize = 11.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun WsMarginRow(
    label: String,
    value: String,
    placeholder: String = "",
    onChange: (String) -> Unit
) {
    val p = LocalWsPalette.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 11.sp, color = p.textSecondary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.width(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            placeholder = if (placeholder.isNotBlank()) ({ Text(placeholder, fontSize = 10.sp) }) else null,
            singleLine = true,
            textStyle = TextStyle(fontSize = 11.5.sp, color = p.textPrimary),
            modifier = Modifier.width(96.dp).height(48.dp)
        )
    }
}

