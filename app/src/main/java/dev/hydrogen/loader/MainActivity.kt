package dev.hydrogen.loader

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import dev.hydrogen.loader.ui.HydrogenApp
import dev.hydrogen.loader.ui.HydrogenTheme

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()
    private val notifLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ShizukuBridge.init()

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)

        setContent {
            HydrogenTheme {
                HydrogenApp(
                    vm = vm,
                    onShizukuAction = ::shizukuAction,
                    onOverlay = {
                        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refresh()
    }

    private fun shizukuAction() {
        when (ShizukuBridge.state.value) {
            ShizukuBridge.State.NOT_RUNNING -> {
                val launch = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                if (launch != null) startActivity(launch)
                else {
                    Toast.makeText(this, "Shizuku isn't installed — opening download page", Toast.LENGTH_LONG).show()
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")))
                }
            }
            ShizukuBridge.State.NO_PERMISSION -> {
                if (!ShizukuBridge.requestPermission()) {
                    Toast.makeText(this, "Permission was denied — allow Hydrogen Loader inside the Shizuku app", Toast.LENGTH_LONG).show()
                }
            }
            ShizukuBridge.State.READY -> {}
        }
    }
}
