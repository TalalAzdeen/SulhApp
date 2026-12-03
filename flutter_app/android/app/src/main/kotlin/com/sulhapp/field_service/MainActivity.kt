package com.sulhapp.field_service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    private var orderLinks: MethodChannel? = null
    private var pendingLink: String? = null
    private val locations by lazy { requireNotNull(getSystemService(LocationManager::class.java)) }
    private val handler = Handler(Looper.getMainLooper())
    private var pendingPermission: MethodChannel.Result? = null
    private var pendingLocation: MethodChannel.Result? = null
    private var listener: LocationListener? = null
    private val timeout = Runnable { finishLocation(error = "unavailable") }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        stashLink(intent)
        orderLinks = MethodChannel(flutterEngine.dartExecutor.binaryMessenger, "sulh/order_links")
        orderLinks?.setMethodCallHandler { call, result ->
            if (call.method == "takeLink") {
                val link = pendingLink
                pendingLink = null
                result.success(link)
            } else {
                result.notImplemented()
            }
        }
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, "sulh/location")
            .setMethodCallHandler { call, result ->
                when (call.method) {
                    "status" -> result.success(status())
                    "request" -> requestLocation(result)
                    "position" -> readPosition(result)
                    "cancel" -> {
                        finishLocation(error = "cancelled")
                        result.success(null)
                    }
                    else -> result.notImplemented()
                }
            }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        stashLink(intent)
    }

    private fun stashLink(intent: Intent?) {
        val uri = intent?.data ?: return
        if (intent.action == Intent.ACTION_VIEW && uri.scheme == "sulhapp" && uri.host == "orders") {
            pendingLink = uri.toString()
            orderLinks?.invokeMethod("linkPending", null)
        }
    }

    private fun has(permission: String) =
        checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    private fun status(): Map<String, Any> {
        val enabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            locations.isLocationEnabled
        } else {
            locations.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                locations.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
        val accuracy = when {
            has(Manifest.permission.ACCESS_FINE_LOCATION) -> "precise"
            has(Manifest.permission.ACCESS_COARSE_LOCATION) -> "approximate"
            else -> "denied"
        }
        return mapOf("enabled" to enabled, "accuracy" to accuracy)
    }

    private fun requestLocation(result: MethodChannel.Result) {
        if (has(Manifest.permission.ACCESS_COARSE_LOCATION) ||
            has(Manifest.permission.ACCESS_FINE_LOCATION)) {
            result.success(status())
        } else if (pendingPermission != null) {
            result.error("busy", null, null)
        } else {
            pendingPermission = result
            requestPermissions(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                LOCATION_REQUEST,
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == LOCATION_REQUEST) {
            val result = pendingPermission
            pendingPermission = null
            result?.success(status())
        }
    }

    @SuppressLint("MissingPermission")
    private fun readPosition(result: MethodChannel.Result) {
        val precise = has(Manifest.permission.ACCESS_FINE_LOCATION)
        if (!precise && !has(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            result.error("denied", null, null)
            return
        }
        if (pendingLocation != null) {
            result.error("busy", null, null)
            return
        }
        val providers = if (precise) {
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        } else {
            listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
        }
        pendingLocation = result
        val update = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                val age = SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos
                if (listener === this && age in 0L..15_000_000_000L &&
                    location.hasAccuracy() && location.accuracy.isFinite() && location.accuracy >= 0) {
                    finishLocation(location)
                }
            }

            override fun onProviderDisabled(provider: String) {
                if (listener === this && providers.none(locations::isProviderEnabled)) {
                    finishLocation(error = "disabled")
                }
            }
            override fun onProviderEnabled(provider: String) = Unit
            @Deprecated("Required on older Android versions")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        listener = update
        try {
            val enabled = providers.filter(locations::isProviderEnabled)
            if (enabled.isEmpty()) {
                finishLocation(error = "disabled")
                return
            }
            enabled.forEach { locations.requestLocationUpdates(it, 0L, 0f, update, mainLooper) }
            handler.postDelayed(timeout, 15_000)
        } catch (_: SecurityException) {
            finishLocation(error = "denied")
        } catch (_: IllegalArgumentException) {
            finishLocation(error = "unavailable")
        }
    }

    private fun finishLocation(location: Location? = null, error: String = "unavailable") {
        handler.removeCallbacks(timeout)
        listener?.let(locations::removeUpdates)
        listener = null
        val result = pendingLocation
        pendingLocation = null
        if (location == null) {
            result?.error(error, null, null)
        } else {
            result?.success(
                mapOf(
                    "latitude" to location.latitude,
                    "longitude" to location.longitude,
                    "accuracy" to location.accuracy.toDouble(),
                    "timestamp" to location.time,
                )
            )
        }
    }

    override fun onStop() {
        finishLocation(error = "cancelled")
        super.onStop()
    }

    override fun onDestroy() {
        pendingPermission?.error("cancelled", null, null)
        pendingPermission = null
        super.onDestroy()
    }

    companion object {
        private const val LOCATION_REQUEST = 842
    }
}
