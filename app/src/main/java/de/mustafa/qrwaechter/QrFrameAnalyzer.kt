package de.mustafa.qrwaechter

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer

class QrFrameAnalyzer(
    private val onQrDetected: (String) -> Unit
) : ImageAnalysis.Analyzer {

    private val reader = MultiFormatReader().apply {
        val hints = mapOf(
            DecodeHintType.POSSIBLE_FORMATS to listOf(
                BarcodeFormat.QR_CODE,
                BarcodeFormat.DATA_MATRIX,
                BarcodeFormat.AZTEC
            ),
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.ALSO_INVERTED to true
        )
        setHints(hints)
    }

    @Volatile
    var isPaused: Boolean = false

    private var lastScanTimeMs = 0L

    override fun analyze(image: ImageProxy) {
        try {
            if (isPaused) return
            val now = System.currentTimeMillis()
            if (now - lastScanTimeMs < 250L) return

            val plane = image.planes.firstOrNull() ?: return
            val buffer = plane.buffer
            val data = ByteArray(buffer.remaining())
            buffer.get(data)

            val width = image.width
            val height = image.height
            val rowStride = plane.rowStride

            // ZXing erwartet kompaktes Y-Plane oder korrekte rowStride
            val source = PlanarYUVLuminanceSource(
                data,
                rowStride,
                height,
                0,
                0,
                width,
                height,
                false
            )
            val bitmap = BinaryBitmap(HybridBinarizer(source))
            val result = reader.decodeWithState(bitmap)
            if (result != null && result.text.isNotBlank()) {
                lastScanTimeMs = now
                isPaused = true
                onQrDetected(result.text)
            }
        } catch (_: Exception) {
            // Kein QR-Code im aktuellen Frame – normaler Zustand
        } finally {
            reader.reset()
            image.close()
        }
    }
}
