package com.snap.memories

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Surface
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher

class MainActivity : Activity() {
    private lateinit var snapView: SnapView
    private lateinit var camera: CameraController
    private var askedCamera = false
    private var backCallback: OnBackInvokedCallback? = null

    private val prefs by lazy { getSharedPreferences("snap", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Fonts.init(this)
        askedCamera = prefs.getBoolean("snap-asked-camera", false)
        val rotation = { displayRotationDegrees() }
        snapView = SnapView(this, rotation)
        camera = CameraController(this, rotation, object : CameraController.Listener {
            override fun onCameraStatus(status: CameraStatus) {
                snapView.onCameraStatus(status)
            }

            override fun onCameraFrame(bitmap: Bitmap, mirrored: Boolean) {
                snapView.onCameraFrame(bitmap, mirrored)
            }
        })
        snapView.camera = camera
        snapView.onRequestCamera = { requestCamera() }
        setContentView(snapView)
        setupWindow()
        snapView.setOnApplyWindowInsetsListener { v, insets ->
            applyInsets(v, insets)
            insets
        }
        setupBack()
        snapView.requestApplyInsets()
    }

    private fun setupWindow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.statusBarColor = Color.TRANSPARENT
            window.navigationBarColor = Color.TRANSPARENT
            window.insetsController?.setSystemBarsAppearance(
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
            )
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
                View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            window.statusBarColor = Color.TRANSPARENT
            window.navigationBarColor = Color.TRANSPARENT
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun applyInsets(v: View, insets: WindowInsets) {
        val l: Int
        val t: Int
        val r: Int
        val b: Int
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val i = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            l = i.left; t = i.top; r = i.right; b = i.bottom
        } else {
            @Suppress("DEPRECATION")
            l = insets.systemWindowInsetLeft
            @Suppress("DEPRECATION")
            t = insets.systemWindowInsetTop
            @Suppress("DEPRECATION")
            r = insets.systemWindowInsetRight
            @Suppress("DEPRECATION")
            b = insets.systemWindowInsetBottom
        }
        snapView.setInsetsPx(l, t, r, b)
    }

    private fun setupBack() {
        if (Build.VERSION.SDK_INT >= 33) {
            val cb = OnBackInvokedCallback {
                if (!snapView.handleBack()) finish()
            }
            backCallback = cb
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (!snapView.handleBack()) {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    private fun displayRotationDegrees(): Int {
        val rotation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display?.rotation ?: Surface.ROTATION_0
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.rotation
        }
        return when (rotation) {
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }
    }

    private fun requestCamera() {
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            camera.start()
            return
        }
        if (askedCamera && !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
            openAppSettings()
            return
        }
        askedCamera = true
        prefs.edit().putBoolean("snap-asked-camera", true).apply()
        requestPermissions(arrayOf(Manifest.permission.CAMERA), REQ_CAMERA)
    }

    private fun openAppSettings() {
        try {
            startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", packageName, null),
                )
            )
        } catch (_: Throwable) {
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_CAMERA) return
        if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            camera.start()
        } else {
            snapView.onCameraStatus(CameraStatus.DENIED)
        }
    }

    override fun onStop() {
        super.onStop()
        val wasActive = snapView.currentCameraStatus == CameraStatus.LIVE || snapView.currentCameraStatus == CameraStatus.REQUESTING
        camera.stop()
        if (wasActive) snapView.onCameraInterrupted()
    }

    override fun onResume() {
        super.onResume()
        if (snapView.currentPhase == SnapView.Phase.WALL &&
            snapView.currentCameraStatus == CameraStatus.ENDED &&
            checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
            !camera.isRunning
        ) {
            camera.start()
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        snapView.refreshLayout()
        snapView.requestApplyInsets()
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= 33) {
            backCallback?.let { onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it) }
        }
        camera.stop()
        snapView.release()
        super.onDestroy()
    }

    companion object {
        private const val REQ_CAMERA = 431
    }
}
