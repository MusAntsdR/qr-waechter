package de.mustafa.qrwaechter

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            QrWaechterTheme {
                QrWaechterApp()
            }
        }
    }
}

@Composable
private fun QrWaechterTheme(content: @Composable () -> Unit) {
    val colors = darkColorScheme(
        primary = Color(0xFF10B981),
        onPrimary = Color(0xFF022C22),
        background = Color(0xFF0B1120),
        surface = Color(0xFF111827),
        onBackground = Color(0xFFF8FAFC),
        onSurface = Color(0xFFF8FAFC),
        error = Color(0xFFEF4444)
    )
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
private fun QrWaechterApp() {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var currentReport by remember { mutableStateOf<SecurityReport?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var showDangerConfirmDialog by remember { mutableStateOf(false) }
    var showManualInputDialog by remember { mutableStateOf(false) }
    var manualInputText by remember { mutableStateOf("") }

    val analyzer = remember {
        QrFrameAnalyzer { scannedText ->
            vibrateShort(context)
            val report = LinkSecurityAnalyzer.analyze(scannedText)
            currentReport = report
        }
    }

    // Pausiere Scanner solange ein Bericht oder Dialog offen ist
    LaunchedEffect(currentReport, showManualInputDialog) {
        analyzer.isPaused = (currentReport != null || showManualInputDialog)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Kopfzeile
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F172A))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "QR-Wächter",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "100 % Offline · 0 Werbung · 0 Tracker",
                        fontSize = 11.sp,
                        color = Color(0xFF34D399)
                    )
                }
                OutlinedButton(
                    onClick = {
                        val clip = readClipboardText(context)
                        manualInputText = clip
                        showManualInputDialog = true
                    },
                    border = BorderStroke(1.dp, Color(0xFF334155)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("Link prüfen", fontSize = 12.sp, color = Color(0xFFE2E8F0))
                }
            }

            if (!hasCameraPermission) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Kamera-Berechtigung erforderlich",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Die App besitzt bewusst KEINE Internet-Berechtigung. Alle QR-Codes werden ausschließlich lokal auf deinem Gerät geprüft.",
                            fontSize = 14.sp,
                            color = Color(0xFF94A3B8)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                            Text("Kamera erlauben")
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    CameraPreviewWithAnalyzer(
                        analyzer = analyzer,
                        torchEnabled = torchEnabled
                    )

                    // Scan-Rahmen Overlay
                    Box(
                        modifier = Modifier
                            .size(250.dp)
                            .align(Alignment.Center)
                            .border(
                                width = 2.dp,
                                color = if (currentReport == null) Color(0xFF10B981) else Color(0xFF64748B),
                                shape = RoundedCornerShape(18.dp)
                            )
                    )

                    // Hinweis + Taschenlampe unten im Kamerabild
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color(0xCC0F172A),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "QR-Code anvisieren – öffnet niemals automatisch",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                fontSize = 12.sp,
                                color = Color(0xFFE2E8F0)
                            )
                        }

                        FilledTonalButton(
                            onClick = { torchEnabled = !torchEnabled },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (torchEnabled) Color(0xFFF59E0B) else Color(0xCC1E293B),
                                contentColor = if (torchEnabled) Color.Black else Color.White
                            )
                        ) {
                            Text(if (torchEnabled) "Licht AN" else "Licht")
                        }
                    }
                }
            }
        }

        // Sicherheitsbericht anzeigen, sobald ein Code gescannt oder eingefügt wurde
        currentReport?.let { report ->
            SecurityReportSheet(
                report = report,
                onDismissAndRescan = { currentReport = null },
                onCopy = { textToCopy, label ->
                    copyToClipboard(context, textToCopy)
                    Toast.makeText(context, "$label kopiert", Toast.LENGTH_SHORT).show()
                },
                onOpenRequest = {
                    if (report.requireExtraConfirm) {
                        showDangerConfirmDialog = true
                    } else {
                        openInExternalBrowser(context, report.cleanedUrl ?: report.rawContent)
                    }
                }
            )
        }

        // Extra-Warnung bei gefährlichen Links
        if (showDangerConfirmDialog && currentReport != null) {
            val report = currentReport!!
            AlertDialog(
                onDismissRequest = { showDangerConfirmDialog = false },
                containerColor = Color(0xFF1E1B1B),
                title = {
                    Text("Achtung: Risiko erkannt!", color = Color(0xFFF87171), fontWeight = FontWeight.Bold)
                },
                text = {
                    Text(
                        "Dieser Inhalt wurde als kritisch oder potenziell schädlich eingestuft:\n\n${report.primaryTarget}\n\nMöchtest du ihn wirklich extern öffnen?",
                        color = Color(0xFFE2E8F0),
                        fontSize = 14.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showDangerConfirmDialog = false
                            openInExternalBrowser(context, report.cleanedUrl ?: report.rawContent)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                    ) {
                        Text("Trotzdem öffnen", color = Color.White)
                    }
                },
                dismissButton = {
                    OutlinedButton(onClick = { showDangerConfirmDialog = false }) {
                        Text("Abbrechen (Sicher)", color = Color.White)
                    }
                }
            )
        }

        // Dialog zum manuellen Prüfen eines Links aus Zwischenablage/Text
        if (showManualInputDialog) {
            AlertDialog(
                onDismissRequest = { showManualInputDialog = false },
                containerColor = Color(0xFF111827),
                title = { Text("Link offline prüfen", color = Color.White) },
                text = {
                    Column {
                        Text(
                            "Füge einen verdächtigen Link (z. B. aus SMS oder WhatsApp) ein:",
                            fontSize = 13.sp,
                            color = Color(0xFF94A3B8)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = manualInputText,
                            onValueChange = { manualInputText = it },
                            singleLine = false,
                            maxLines = 4,
                            placeholder = { Text("https://...") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showManualInputDialog = false
                            if (manualInputText.isNotBlank()) {
                                currentReport = LinkSecurityAnalyzer.analyze(manualInputText)
                            }
                        }
                    ) {
                        Text("Analysieren")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showManualInputDialog = false }) {
                        Text("Abbrechen")
                    }
                }
            )
        }
    }
}

@Composable
private fun CameraPreviewWithAnalyzer(
    analyzer: QrFrameAnalyzer,
    torchEnabled: Boolean
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    LaunchedEffect(torchEnabled, boundCamera) {
        boundCamera?.cameraControl?.enableTorch(torchEnabled)
    }

    DisposableEffect(Unit) {
        onDispose {
            cameraExecutor.shutdown()
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)

            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also {
                        it.setAnalyzer(cameraExecutor, analyzer)
                    }

                try {
                    cameraProvider.unbindAll()
                    boundCamera = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageAnalysis
                    )
                } catch (_: Exception) {
                    Toast.makeText(ctx, "Kamera konnte nicht gestartet werden.", Toast.LENGTH_SHORT).show()
                }
            }, ContextCompat.getMainExecutor(ctx))

            previewView
        }
    )
}

@Composable
private fun SecurityReportSheet(
    report: SecurityReport,
    onDismissAndRescan: () -> Unit,
    onCopy: (String, String) -> Unit,
    onOpenRequest: () -> Unit
) {
    val (bannerColor, badgeText) = when (report.riskLevel) {
        RiskLevel.SAFE -> Color(0xFF065F46) to "SICHER"
        RiskLevel.CAUTION -> Color(0xFF92400E) to "VORSICHT"
        RiskLevel.DANGER -> Color(0xFF991B1B) to "GEFÄHRLICH"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBB000000)),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF0F172A),
            border = BorderStroke(1.5.dp, bannerColor)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Ampel-Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(bannerColor)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = report.headline,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = Color(0x33000000),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = badgeText,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Ziel-Domain hervorgehoben
                Text(
                    text = "ERKANNTES ZIEL:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF94A3B8)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = report.primaryTarget,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Roh-Inhalt
                Surface(
                    color = Color(0xFF1E293B),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = report.rawContent,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = Color(0xFFCBD5E1),
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                // Prüfpunkte
                if (report.findings.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "SICHERHEITS-PRÜFUNG:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF94A3B8)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    report.findings.forEach { item ->
                        val dotColor = when {
                            item.isCritical -> Color(0xFFF87171)
                            item.isWarning -> Color(0xFFFBBF24)
                            else -> Color(0xFF34D399)
                        }
                        val prefix = when {
                            item.isCritical -> "✖ "
                            item.isWarning -> "⚠ "
                            else -> "✔ "
                        }
                        Text(
                            text = "$prefix${item.message}",
                            color = dotColor,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Aktions-Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismissAndRescan,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Neu scannen")
                    }

                    val hasCleaned = report.cleanedUrl != null && report.cleanedUrl != report.rawContent
                    OutlinedButton(
                        onClick = {
                            if (hasCleaned) {
                                onCopy(report.cleanedUrl!!, "Bereinigter Link")
                            } else {
                                onCopy(report.rawContent, "Inhalt")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (hasCleaned) "Sauber kopieren" else "Kopieren")
                    }
                }

                if (report.allowOpen) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onOpenRequest,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (report.riskLevel == RiskLevel.DANGER) Color(0xFFDC2626) else Color(0xFF10B981),
                            contentColor = if (report.riskLevel == RiskLevel.DANGER) Color.White else Color(0xFF022C22)
                        )
                    ) {
                        Text(
                            text = if (report.riskLevel == RiskLevel.DANGER) {
                                "Mit Risiko im Browser öffnen"
                            } else if (report.cleanedUrl != null && report.cleanedUrl != report.rawContent) {
                                "Bereinigten Link im Browser öffnen"
                            } else {
                                "Im Browser öffnen"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

private fun vibrateShort(context: Context) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator?.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            vibrator?.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    } catch (_: Exception) {
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("QR-Wächter", text))
}

private fun readClipboardText(context: Context): String {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val item = cm.primaryClip?.getItemAt(0) ?: return ""
    return item.text?.toString()?.trim().orEmpty()
}

private fun openInExternalBrowser(context: Context, url: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "Keine passende App zum Öffnen gefunden.", Toast.LENGTH_SHORT).show()
    }
}
