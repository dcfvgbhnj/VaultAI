package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class PaperStyle {
    BLANK, GRID, RULED
}

data class DrawPath(
    val points: List<Offset>,
    val color: Color,
    val strokeWidth: Float,
    val isEraser: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StylusCanvasScreen(
    viewModel: TakeANoteViewModel,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val themeColor by viewModel.themeColor.collectAsState()

    val paths = remember { mutableStateListOf<DrawPath>() }
    val currentPoints = remember { mutableStateListOf<Offset>() }
    val undoStack = remember { mutableStateListOf<DrawPath>() }

    var selectedColor by remember { mutableStateOf(Color.White) }
    var strokeWidth by remember { mutableStateOf(8f) }
    var isEraserMode by remember { mutableStateOf(false) }
    var paperStyle by remember { mutableStateOf(PaperStyle.GRID) }
    var noteTitle by remember { mutableStateOf("Stylus Note ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())}") }

    // Resolve active accent color for theme
    val activeAccentColor = when (themeColor) {
        "red" -> Color(0xFFFF3B30)
        "blue" -> Color(0xFF007AFF)
        "green" -> Color(0xFF34C759)
        "purple" -> Color(0xFFAF52DE)
        "slate" -> Color(0xFF71717A)
        else -> Color.White
    }

    // Default palette color lists
    val colorPalette = listOf(
        Color.White,
        Color.Black,
        activeAccentColor,
        Color(0xFF34C759), // Green
        Color(0xFFFFD60A), // Yellow
        Color(0xFF007AFF), // Blue
        Color(0xFFFF3B30), // Red
        Color(0xFFFF9500)  // Orange
    )

    // Export launcher to save files externally anywhere user wants
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val success = saveDrawingToUri(context, paths, noteTitle, uri, paperStyle)
                if (success) {
                    Toast.makeText(context, "Note exported successfully to external storage!", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, "Export failed.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Black
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            // Header: Close, Title, and Undo Button
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close Canvas", tint = TextWhite)
                }

                OutlinedTextField(
                    value = noteTitle,
                    onValueChange = { noteTitle = it },
                    placeholder = { Text("Untitled Sketch", color = TextGrey, fontSize = 14.sp) },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextWhite, fontWeight = FontWeight.Bold),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BorderGrey,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = DarkGrey,
                        unfocusedContainerColor = DarkGrey
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )

                IconButton(
                    onClick = {
                        if (paths.isNotEmpty()) {
                            val removed = paths.removeAt(paths.lastIndex)
                            undoStack.add(removed)
                        }
                    },
                    enabled = paths.isNotEmpty()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Undo,
                        contentDescription = "Undo",
                        tint = if (paths.isNotEmpty()) TextWhite else TextGrey
                    )
                }
            }

            // Action row below title: Save to Vault & Export
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        coroutineScope.launch {
                            val success = saveDrawingToVault(context, viewModel, paths, noteTitle, paperStyle)
                            if (success) {
                                Toast.makeText(context, "Sketch note secured inside Vault folder!", Toast.LENGTH_LONG).show()
                                onClose()
                            } else {
                                Toast.makeText(context, "Save failed. Check storage overview.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = activeAccentColor, contentColor = Black),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(38.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = "Save to Vault", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save to Vault", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }

                Button(
                    onClick = {
                        exportLauncher.launch("$noteTitle.png")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TextWhite, contentColor = Black),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(38.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(Icons.Default.IosShare, contentDescription = "Export External", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export To...", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }

            // Canvas drawing sheet area with Custom Grids!
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(DarkGrey)
                    .border(1.dp, BorderGrey, RoundedCornerShape(24.dp))
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    undoStack.clear()
                                    currentPoints.clear()
                                    currentPoints.add(offset)
                                },
                                onDragEnd = {
                                    if (currentPoints.isNotEmpty()) {
                                        paths.add(
                                            DrawPath(
                                                points = currentPoints.toList(),
                                                color = selectedColor,
                                                strokeWidth = strokeWidth,
                                                isEraser = isEraserMode
                                            )
                                        )
                                        currentPoints.clear()
                                    }
                                },
                                onDragCancel = {
                                    currentPoints.clear()
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    currentPoints.add(change.position)
                                }
                            )
                        }
                ) {
                    // Draw Professional Paper Grid Styles behind strokes
                    when (paperStyle) {
                        PaperStyle.GRID -> {
                            val dotSpacing = 28.dp.toPx()
                            val dotRadius = 1.5f
                            val dotColor = Color.White.copy(alpha = 0.12f)
                            for (x in 0..size.width.toInt() step dotSpacing.toInt()) {
                                for (y in 0..size.height.toInt() step dotSpacing.toInt()) {
                                    drawCircle(
                                        color = dotColor,
                                        radius = dotRadius,
                                        center = Offset(x.toFloat(), y.toFloat())
                                    )
                                }
                            }
                        }
                        PaperStyle.RULED -> {
                            val lineSpacing = 32.dp.toPx()
                            val lineColor = Color.White.copy(alpha = 0.08f)
                            for (y in 40..size.height.toInt() step lineSpacing.toInt()) {
                                drawLine(
                                    color = lineColor,
                                    start = Offset(0f, y.toFloat()),
                                    end = Offset(size.width, y.toFloat()),
                                    strokeWidth = 1f
                                )
                            }
                            // Vertical margin line for ruled paper
                            drawLine(
                                color = Color.Red.copy(alpha = 0.15f),
                                start = Offset(80.dp.toPx(), 0f),
                                end = Offset(80.dp.toPx(), size.height),
                                strokeWidth = 1.5f
                            )
                        }
                        PaperStyle.BLANK -> { /* Clean slate */ }
                    }

                    // Draw established strokes
                    paths.forEach { drawPath ->
                        if (drawPath.points.size > 1) {
                            for (i in 0 until drawPath.points.size - 1) {
                                drawLine(
                                    color = if (drawPath.isEraser) DarkGrey else drawPath.color,
                                    start = drawPath.points[i],
                                    end = drawPath.points[i + 1],
                                    strokeWidth = drawPath.strokeWidth,
                                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                                )
                            }
                        }
                    }

                    // Draw active drag stroke
                    if (currentPoints.size > 1) {
                        for (i in 0 until currentPoints.size - 1) {
                            drawLine(
                                color = if (isEraserMode) DarkGrey else selectedColor,
                                start = currentPoints[i],
                                end = currentPoints[i + 1],
                                strokeWidth = strokeWidth,
                                cap = androidx.compose.ui.graphics.StrokeCap.Round
                            )
                        }
                    }
                }

                // Device / Stylus tip context label (Top right corner)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .background(Black.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Gesture, contentDescription = "Stylus", tint = activeAccentColor, modifier = Modifier.size(12.dp))
                    Text(
                        text = "Stylus Sandbox Active",
                        color = TextWhite,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace)
                    )
                }
            }

            // Brush tools panel (Re-engineered artist dashboard)
            Card(
                colors = CardDefaults.cardColors(containerColor = CardGrey),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderGrey),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Row 1: Scrollable/Responsive Color Selection Palette and Brush vs Eraser Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Horizontal scrollable swatches so they never squish on any device
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState())
                                .padding(end = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            colorPalette.forEach { color ->
                                val isColorSelected = selectedColor == color && !isEraserMode
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (isColorSelected) 2.5.dp else 1.dp,
                                            color = if (isColorSelected) activeAccentColor else BorderGrey,
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            selectedColor = color
                                            isEraserMode = false
                                        }
                                )
                            }
                        }

                        // Brush vs Eraser Mode Selection Switch
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(DarkGrey)
                                .border(1.dp, BorderGrey, RoundedCornerShape(8.dp))
                                .padding(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { isEraserMode = false },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (!isEraserMode) activeAccentColor else Color.Transparent)
                                    .size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Brush,
                                    contentDescription = "Pen Mode",
                                    tint = if (!isEraserMode) Black else TextWhite,
                                    modifier = Modifier.size(15.dp)
                                )
                            }

                            IconButton(
                                onClick = { isEraserMode = true },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isEraserMode) activeAccentColor else Color.Transparent)
                                    .size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CleaningServices,
                                    contentDescription = "Eraser Mode",
                                    tint = if (isEraserMode) Black else TextWhite,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    Divider(color = BorderGrey.copy(alpha = 0.4f), thickness = 1.dp)

                    // Row 2: Paper grid styles, Brush size slider, and Delete/Clear Canvas
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Paper background Grid styles
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(DarkGrey)
                                .border(1.dp, BorderGrey, RoundedCornerShape(8.dp))
                                .padding(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { paperStyle = PaperStyle.GRID },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (paperStyle == PaperStyle.GRID) activeAccentColor.copy(alpha = 0.25f) else Color.Transparent)
                                    .size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.GridOn,
                                    contentDescription = "Grid Background",
                                    tint = if (paperStyle == PaperStyle.GRID) activeAccentColor else TextWhite,
                                    modifier = Modifier.size(15.dp)
                                )
                            }

                            IconButton(
                                onClick = { paperStyle = PaperStyle.RULED },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (paperStyle == PaperStyle.RULED) activeAccentColor.copy(alpha = 0.25f) else Color.Transparent)
                                    .size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Notes,
                                    contentDescription = "Ruled Lines Background",
                                    tint = if (paperStyle == PaperStyle.RULED) activeAccentColor else TextWhite,
                                    modifier = Modifier.size(15.dp)
                                )
                            }

                            IconButton(
                                onClick = { paperStyle = PaperStyle.BLANK },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (paperStyle == PaperStyle.BLANK) activeAccentColor.copy(alpha = 0.25f) else Color.Transparent)
                                    .size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CropSquare,
                                    contentDescription = "Blank Background",
                                    tint = if (paperStyle == PaperStyle.BLANK) activeAccentColor else TextWhite,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        // Adaptive Stroke width slider controller
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FormatLineSpacing,
                                contentDescription = "Brush Size",
                                tint = TextGrey,
                                modifier = Modifier.size(14.dp)
                            )
                            Slider(
                                value = strokeWidth,
                                onValueChange = { strokeWidth = it },
                                valueRange = 2f..48f,
                                colors = SliderDefaults.colors(
                                    thumbColor = TextWhite,
                                    activeTrackColor = activeAccentColor,
                                    inactiveTrackColor = BorderGrey
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(18.dp)
                            )
                            Text(
                                text = "${strokeWidth.toInt()}px",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextWhite,
                                fontSize = 10.sp
                            )
                        }

                        // Clear Canvas Action
                        IconButton(
                            onClick = {
                                paths.clear()
                                currentPoints.clear()
                                undoStack.clear()
                            },
                            modifier = Modifier
                                .size(30.dp)
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "Clear Canvas",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// Render strokes to a high-quality offscreen bitmap and save inside the Secure Vault local database
private suspend fun saveDrawingToVault(
    context: Context,
    viewModel: TakeANoteViewModel,
    paths: List<DrawPath>,
    title: String,
    paperStyle: PaperStyle
): Boolean = withContext(Dispatchers.IO) {
    try {
        // Build the drawing bitmap image
        val width = 1600
        val height = 1100
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)

        // Draw solid background slate canvas
        canvas.drawColor(android.graphics.Color.parseColor("#09090B"))

        val paintGrid = Paint().apply {
            color = android.graphics.Color.parseColor("#1F1F23")
            strokeWidth = 2f
        }

        // Render background paper pattern on the exported image
        when (paperStyle) {
            PaperStyle.GRID -> {
                val step = 40
                for (x in 0..width step step) {
                    for (y in 0..height step step) {
                        canvas.drawCircle(x.toFloat(), y.toFloat(), 2f, paintGrid)
                    }
                }
            }
            PaperStyle.RULED -> {
                val step = 45
                for (y in 60..height step step) {
                    canvas.drawLine(0f, y.toFloat(), width.toFloat(), y.toFloat(), paintGrid)
                }
                // Red margin lines
                val paintMargin = Paint().apply {
                    color = android.graphics.Color.parseColor("#44FF3B30")
                    strokeWidth = 2f
                }
                canvas.drawLine(120f, 0f, 120f, height.toFloat(), paintMargin)
            }
            PaperStyle.BLANK -> {}
        }

        // Render each brush stroke
        paths.forEach { drawPath ->
            if (drawPath.points.size > 1) {
                val paint = Paint().apply {
                    color = if (drawPath.isEraser) android.graphics.Color.parseColor("#09090B") else drawPath.color.toArgb()
                    strokeWidth = drawPath.strokeWidth * (1600f / 1200f) // Scale stroke width proportionally
                    isAntiAlias = true
                    style = Paint.Style.STROKE
                    strokeJoin = Paint.Join.ROUND
                    strokeCap = Paint.Cap.ROUND
                }
                val path = android.graphics.Path()

                path.moveTo(drawPath.points[0].x * (1600f / 1200f), drawPath.points[0].y * (1100f / 800f))
                for (i in 1 until drawPath.points.size) {
                    path.moveTo(drawPath.points[i - 1].x * (1600f / 1200f), drawPath.points[i - 1].y * (1100f / 800f))
                    path.lineTo(drawPath.points[i].x * (1600f / 1200f), drawPath.points[i].y * (1100f / 800f))
                }
                canvas.drawPath(path, paint)
            }
        }

        // Write offscreen bitmap as PNG to app private files storage
        val vaultDir = File(context.filesDir, "vault")
        if (!vaultDir.exists()) vaultDir.mkdirs()

        val fileName = "sketch_${System.currentTimeMillis()}_${title.replace(" ", "_")}.png"
        val destFile = File(vaultDir, fileName)

        FileOutputStream(destFile).use { output ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        }

        // Insert document reference to local secure room DB
        val relativePath = "vault/$fileName"
        val size = destFile.length()

        viewModel.importDirectFileRef(
            name = "$title.png",
            mimeType = "image/png",
            size = size,
            localPath = relativePath
        )
        true
    } catch (e: Exception) {
        e.printStackTrace()
        false
    }
}

// Export drawing PNG directly to custom URI from SAF CreateDocument contract
private suspend fun saveDrawingToUri(
    context: Context,
    paths: List<DrawPath>,
    title: String,
    uri: Uri,
    paperStyle: PaperStyle
): Boolean = withContext(Dispatchers.IO) {
    try {
        val width = 1600
        val height = 1100
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)

        canvas.drawColor(android.graphics.Color.WHITE) // Export on premium clean white paper

        val paintGrid = Paint().apply {
            color = android.graphics.Color.parseColor("#E4E4E7")
            strokeWidth = 2f
        }

        // Paper styles background rendering for exported sheet
        when (paperStyle) {
            PaperStyle.GRID -> {
                val step = 40
                for (x in 0..width step step) {
                    for (y in 0..height step step) {
                        canvas.drawCircle(x.toFloat(), y.toFloat(), 2f, paintGrid)
                    }
                }
            }
            PaperStyle.RULED -> {
                val step = 45
                for (y in 60..height step step) {
                    canvas.drawLine(0f, y.toFloat(), width.toFloat(), y.toFloat(), paintGrid)
                }
                val paintMargin = Paint().apply {
                    color = android.graphics.Color.parseColor("#44FF3B30")
                    strokeWidth = 2f
                }
                canvas.drawLine(120f, 0f, 120f, height.toFloat(), paintMargin)
            }
            PaperStyle.BLANK -> {}
        }

        paths.forEach { drawPath ->
            if (drawPath.points.size > 1) {
                val paint = Paint().apply {
                    color = if (drawPath.isEraser) android.graphics.Color.WHITE else drawPath.color.toArgb()
                    // If black theme color is white, let's export as dark lines on white paper
                    if (color == android.graphics.Color.WHITE && !drawPath.isEraser) {
                        color = android.graphics.Color.BLACK
                    }
                    strokeWidth = drawPath.strokeWidth * (1600f / 1200f)
                    isAntiAlias = true
                    style = Paint.Style.STROKE
                    strokeJoin = Paint.Join.ROUND
                    strokeCap = Paint.Cap.ROUND
                }
                val path = android.graphics.Path()
                path.moveTo(drawPath.points[0].x * (1600f / 1200f), drawPath.points[0].y * (1100f / 800f))
                for (i in 1 until drawPath.points.size) {
                    path.moveTo(drawPath.points[i - 1].x * (1600f / 1200f), drawPath.points[i - 1].y * (1100f / 800f))
                    path.lineTo(drawPath.points[i].x * (1600f / 1200f), drawPath.points[i].y * (1100f / 800f))
                }
                canvas.drawPath(path, paint)
            }
        }

        context.contentResolver.openOutputStream(uri)?.use { output ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        }
        true
    } catch (e: Exception) {
        e.printStackTrace()
        false
    }
}
