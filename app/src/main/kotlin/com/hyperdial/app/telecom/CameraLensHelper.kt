package com.hyperdial.app.telecom

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.hyperdial.app.data.model.CameraLensOption
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Discovers real hardware lenses (ultrawide, wide 1x, telephoto 2x+, front/front-ultrawide),
 * monitors flash/torch availability safely, and detects ambient low-light conditions.
 */
class CameraLensHelper(private val context: Context) {

    private val cameraManager: CameraManager? =
        context.getSystemService(CameraManager::class.java)
    private val sensorManager: SensorManager? =
        context.getSystemService(SensorManager::class.java)

    private var torchCallback: CameraManager.TorchCallback? = null
    private var lightListener: SensorEventListener? = null

    private data class RawLens(
        val id: String,
        val facing: Int,
        val focalMm: Float,
        val eq35mm: Float,
        val hasFlash: Boolean,
        val maxDigitalZoom: Float,
        val minZoomRatio: Float,
        val maxZoomRatio: Float,
        val isLogical: Boolean,
        val physicalCount: Int
    )

    fun discoverCameraLenses(): List<CameraLensOption> {
        val manager = cameraManager ?: return emptyList()
        val rawList = mutableListOf<RawLens>()
        val ids = runCatching { manager.cameraIdList }.getOrDefault(emptyArray())

        ids.forEach { id ->
            val chars = runCatching { manager.getCameraCharacteristics(id) }.getOrNull()
                ?: return@forEach
            val facing = chars.get(CameraCharacteristics.LENS_FACING) ?: return@forEach
            if (facing != CameraCharacteristics.LENS_FACING_BACK &&
                facing != CameraCharacteristics.LENS_FACING_FRONT
            ) {
                return@forEach
            }
            val focalLengths = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
            val focalMm = focalLengths?.firstOrNull() ?: return@forEach
            val sensorSize = chars.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
            val eq35mm = if (sensorSize != null && sensorSize.width > 0.5f) {
                focalMm * (36f / sensorSize.width)
            } else {
                focalMm * 4.5f
            }
            val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            val maxDigital = (chars.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 1f)
                .takeIf { it.isFinite() && it >= 1f } ?: 1f
            val zoomRange = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                chars.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)
            } else {
                null
            }
            val minZoom = (zoomRange?.lower ?: 1f).takeIf { it.isFinite() && it > 0f } ?: 1f
            val maxZoom = (zoomRange?.upper ?: maxDigital)
                .takeIf { it.isFinite() && it >= minZoom } ?: maxDigital.coerceAtLeast(minZoom)
            val physicalIds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                chars.physicalCameraIds
            } else {
                emptySet()
            }

            rawList.add(
                RawLens(
                    id = id,
                    facing = facing,
                    focalMm = focalMm,
                    eq35mm = eq35mm,
                    hasFlash = hasFlash,
                    maxDigitalZoom = maxDigital,
                    minZoomRatio = minZoom,
                    maxZoomRatio = maxZoom,
                    isLogical = physicalIds.size > 1,
                    physicalCount = physicalIds.size
                )
            )
        }

        val rear = buildLensOptionsForFacing(
            rawList.filter { it.facing == CameraCharacteristics.LENS_FACING_BACK },
            isFront = false
        )
        val front = buildLensOptionsForFacing(
            rawList.filter { it.facing == CameraCharacteristics.LENS_FACING_FRONT },
            isFront = true
        )
        return rear + front
    }

    private fun buildLensOptionsForFacing(
        candidates: List<RawLens>,
        isFront: Boolean
    ): List<CameraLensOption> {
        if (candidates.isEmpty()) return emptyList()

        // Prefer standalone physical sensors when multiple camera IDs share the same focal length,
        // keeping distinct ultrawide / main / telephoto lenses.
        val grouped = mutableListOf<RawLens>()
        val sortedByPreference = candidates.sortedWith(
            compareBy<RawLens> { if (it.isLogical) 1 else 0 }
                .thenBy { it.id.toIntOrNull() ?: 99 }
        )
        sortedByPreference.forEach { raw ->
            val duplicate = grouped.any { existing ->
                abs(existing.eq35mm - raw.eq35mm) <= 3.5f
            }
            if (!duplicate) {
                grouped.add(raw)
            }
        }

        // Fallback main reference focal length (~23-26mm eq for rear wide, widest-or-standard for front)
        val refEq = if (isFront) {
            grouped.maxOf { it.eq35mm }.coerceAtLeast(18f)
        } else {
            grouped.minByOrNull { abs(it.eq35mm - 24f) }?.eq35mm ?: 24f
        }

        return grouped
            .sortedBy { it.eq35mm }
            .map { raw ->
                val rawRatio = (raw.eq35mm / refEq).coerceIn(0.4f, 10f)
                val roundedRatio = (rawRatio * 10f).roundToInt() / 10f
                val label = when {
                    isFront && roundedRatio < 0.9f -> "${formatZoom(roundedRatio)}x"
                    isFront -> "1x"
                    roundedRatio < 0.85f -> "${formatZoom(roundedRatio.coerceAtMost(0.7f))}x"
                    roundedRatio in 0.85f..1.25f -> "1x"
                    else -> {
                        val whole = roundedRatio.roundToInt()
                        if (abs(roundedRatio - whole) < 0.25f) "${whole}x" else "${formatZoom(roundedRatio)}x"
                    }
                }
                val isPrimary = !isFront && label == "1x" || isFront && label == "1x"
                CameraLensOption(
                    cameraId = raw.id,
                    label = label,
                    lensFacing = raw.facing,
                    focalLengthMm = raw.focalMm,
                    equivalentZoom = roundedRatio,
                    isLogicalMultiCamera = raw.isLogical,
                    hasFlash = raw.hasFlash,
                    maxDigitalZoom = raw.maxDigitalZoom,
                    minZoomRatio = raw.minZoomRatio,
                    maxZoomRatio = raw.maxZoomRatio,
                    isPrimary = isPrimary
                )
            }
    }

    private fun formatZoom(value: Float): String {
        val rounded = (value * 10f).roundToInt() / 10f
        return if (rounded == rounded.toInt().toFloat()) {
            rounded.toInt().toString()
        } else {
            rounded.toString()
        }
    }

    fun findFlashCameraId(preferredCameraId: String?): String? {
        val manager = cameraManager ?: return null
        if (preferredCameraId != null) {
            val hasFlash = runCatching {
                manager.getCameraCharacteristics(preferredCameraId)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }.getOrDefault(false)
            if (hasFlash) return preferredCameraId
        }
        return runCatching {
            manager.cameraIdList.firstOrNull { id ->
                val chars = manager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK &&
                    chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }

    fun setTorchEnabled(cameraId: String, enabled: Boolean): Result<Boolean> {
        val manager = cameraManager
            ?: return Result.failure(IllegalStateException("Camera service unavailable"))
        return try {
            manager.setTorchMode(cameraId, enabled)
            Result.success(enabled)
        } catch (e: CameraAccessException) {
            val msg = when (e.reason) {
                CameraAccessException.CAMERA_IN_USE,
                CameraAccessException.MAX_CAMERAS_IN_USE ->
                    "Torch unavailable while carrier video holds the camera"
                else -> "Unable to toggle torch on this camera"
            }
            Result.failure(IllegalStateException(msg, e))
        } catch (e: Throwable) {
            Result.failure(IllegalStateException("Torch unavailable on this device", e))
        }
    }

    fun startTorchMonitor(onTorchChanged: (cameraId: String, enabled: Boolean) -> Unit) {
        val manager = cameraManager ?: return
        stopTorchMonitor()
        val cb = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                onTorchChanged(cameraId, enabled)
            }
        }
        torchCallback = cb
        runCatching {
            manager.registerTorchCallback(cb, Handler(Looper.getMainLooper()))
        }
    }

    fun stopTorchMonitor() {
        val cb = torchCallback ?: return
        runCatching { cameraManager?.unregisterTorchCallback(cb) }
        torchCallback = null
    }

    fun startLowLightMonitor(onLowLightChanged: (Boolean) -> Unit) {
        val sm = sensorManager ?: return
        val lightSensor = sm.getDefaultSensor(Sensor.TYPE_LIGHT) ?: return
        stopLowLightMonitor()
        var isCurrentlyLow = false
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val lux = event?.values?.firstOrNull() ?: return
                val nextLow = when {
                    lux < 18f -> true
                    lux > 32f -> false
                    else -> isCurrentlyLow
                }
                if (nextLow != isCurrentlyLow) {
                    isCurrentlyLow = nextLow
                    onLowLightChanged(nextLow)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        lightListener = listener
        runCatching {
            sm.registerListener(listener, lightSensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    fun stopLowLightMonitor() {
        val listener = lightListener ?: return
        runCatching { sensorManager?.unregisterListener(listener) }
        lightListener = null
    }

    companion object {
        /**
         * Generates up to 4 clean tap-to-zoom stops strictly within the active camera's
         * reported capability range (e.g., 1x, 2x, 4x, 8x).
         */
        fun buildZoomPresets(maxZoom: Float): List<Float> {
            val safeMax = maxZoom.takeIf { it.isFinite() && it > 1.05f } ?: return emptyList()
            val stops = linkedSetOf(1f)
            val candidates = listOf(1.5f, 2f, 3f, 4f, 5f, 8f, 10f)
            candidates.forEach { stop ->
                if (stop < safeMax - 0.15f && stops.size < 3) {
                    if (stop == 1.5f && safeMax >= 2.2f) return@forEach
                    if (stop == 3f && safeMax >= 5.5f) return@forEach
                    if (stop == 4f && safeMax >= 7f) return@forEach
                    stops.add(stop)
                }
            }
            val roundedMax = (safeMax * 10f).roundToInt() / 10f
            if (roundedMax > (stops.lastOrNull() ?: 1f) + 0.15f) {
                stops.add(roundedMax)
            }
            return stops.toList()
        }
    }
}
