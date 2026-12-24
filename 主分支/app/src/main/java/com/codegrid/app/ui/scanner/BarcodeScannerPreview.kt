package com.codegrid.app.ui.scanner

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * CameraX 相机控制器：同一套相机管线同时支持「实时扫码」与「拍照」。
 *
 * @param scanning 是否开启扫码分析。拍照阶段可置为 false，避免持续识别。
 * @param captureRequest 非空时触发一次拍照，回调 Bitmap 后调用方应将其置空。
 */
class CameraScannerController internal constructor() {
    internal var imageCapture: ImageCapture? = null
    internal var onCaptured: ((Bitmap?) -> Unit)? = null

    /** 主线程执行器：拍照回调统一回到主线程，避免后台线程改 Compose 状态。 */
    internal var mainExecutor: Executor? = null

    private val workerExecutor: Executor by lazy { Executors.newSingleThreadExecutor() }

    /** 触发一次拍照。必须在主线程调用；相机尚未绑定完成时返回 false。 */
    fun capture(): Boolean {
        val capture = imageCapture ?: return false
        val main = mainExecutor ?: return false
        capture.takePicture(
            workerExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val bitmap = imageProxyToBitmap(image)
                    image.close()
                    main.execute { onCaptured?.invoke(bitmap) }
                }

                override fun onError(exception: ImageCaptureException) {
                    main.execute { onCaptured?.invoke(null) }
                }
            }
        )
        return true
    }
}

@Composable
fun rememberCameraScannerController(): CameraScannerController {
    val context = LocalContext.current
    return remember {
        CameraScannerController().apply {
            mainExecutor = ContextCompat.getMainExecutor(context)
        }
    }
}

/**
 * CameraX 实时扫码预览 + ML Kit 条形码识别 + 拍照。
 *
 * 支持一维码（EAN-13、UPC、JAN、CODE-128 等）与二维码。
 * 识别到条码后回调 [onBarcodeScanned]；由调用方负责防抖与去重。
 * 预览在组合销毁时自动解绑并关闭分析线程，避免重复扫描时泄漏。
 */
@SuppressLint("UnsafeOptInUsageError")
@Composable
fun BarcodeScannerPreview(
    modifier: Modifier = Modifier,
    controller: CameraScannerController? = null,
    scanning: Boolean = true,
    onBarcodeScanned: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    controller?.mainExecutor = ContextCompat.getMainExecutor(context)
    val currentOnScanned = rememberUpdatedCallback(onBarcodeScanned)
    val currentScanning = rememberUpdatedBool(scanning)
    val executor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(
                    Barcode.FORMAT_EAN_13,
                    Barcode.FORMAT_EAN_8,
                    Barcode.FORMAT_UPC_A,
                    Barcode.FORMAT_UPC_E,
                    Barcode.FORMAT_CODE_128,
                    Barcode.FORMAT_CODE_39,
                    Barcode.FORMAT_QR_CODE,
                    Barcode.FORMAT_DATA_MATRIX
                )
                .build()
        )
    }

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)

            cameraProviderFuture.addListener({
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    analysis.setAnalyzer(executor) { imageProxy ->
                        if (!currentScanning[0]) {
                            imageProxy.close()
                            return@setAnalyzer
                        }
                        processImage(imageProxy, scanner) { raw ->
                            if (raw.isNotBlank() && currentScanning[0]) currentOnScanned(raw)
                        }
                    }
                    controller?.imageCapture = capture
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis,
                        capture
                    )
                } catch (_: Exception) {
                }
            }, ContextCompat.getMainExecutor(ctx))

            previewView
        },
        update = { /* 回调通过 rememberUpdatedCallback 始终指向最新值 */ }
    )

    DisposableEffect(lifecycleOwner) {
        onDispose {
            try {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            } catch (_: Exception) {
            }
            try {
                scanner.close()
            } catch (_: Exception) {
            }
            executor.shutdown()
        }
    }
}

/** 让扫码回调始终指向最新的 lambda，避免重组后拿到过期捕获。 */
@Composable
private fun rememberUpdatedCallback(callback: (String) -> Unit): (String) -> Unit {
    val ref = remember { arrayOfNulls<(String) -> Unit>(1) }
    ref[0] = callback
    return remember { { value: String -> ref[0]?.invoke(value) } }
}

@Composable
private fun rememberUpdatedBool(value: Boolean): BooleanArray {
    val ref = remember { BooleanArray(1) }
    ref[0] = value
    return ref
}

private fun processImage(
    imageProxy: ImageProxy,
    scanner: com.google.mlkit.vision.barcode.BarcodeScanner,
    onResult: (String) -> Unit
) {
    val mediaImage = imageProxy.image
    if (mediaImage == null) {
        imageProxy.close()
        return
    }
    val image = InputImage.fromMediaImage(
        mediaImage,
        imageProxy.imageInfo.rotationDegrees
    )
    scanner.process(image)
        .addOnSuccessListener { barcodes ->
            val first = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }
            first?.rawValue?.let(onResult)
        }
        .addOnCompleteListener { imageProxy.close() }
}

/** ImageProxy(jpeg) → 正方向 Bitmap。 */
private fun imageProxyToBitmap(image: ImageProxy): Bitmap? {
    return try {
        val bytes = image.planes[0].buffer.let { buffer ->
            ByteArray(buffer.remaining()).also { buffer.get(it) }
        }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        val rotation = image.imageInfo.rotationDegrees
        if (rotation == 0) {
            bitmap
        } else {
            val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap) bitmap.recycle()
            rotated
        }
    } catch (_: Exception) {
        null
    }
}
