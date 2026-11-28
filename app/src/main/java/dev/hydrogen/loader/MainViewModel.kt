package dev.hydrogen.loader

import android.app.Application
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

data class AppItem(val pkg: String, val label: String, val icon: ImageBitmap?, val installer: String?)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val ctx get() = getApplication<Application>()

    val shizuku = ShizukuBridge.state
    val floating = FloatingService.running

    var overlayGranted by mutableStateOf(false)
    var apps by mutableStateOf<List<AppItem>>(emptyList())
    var query by mutableStateOf("")
    var selected by mutableStateOf<String?>(null)
    var busy by mutableStateOf(false)
    val log = mutableStateListOf<String>()

    var size by mutableIntStateOf(Prefs.size(app))
    var opacity by mutableFloatStateOf(Prefs.opacity(app))
    var patched by mutableStateOf(Prefs.patched(app))

    init {
        log("hydrogen loader ready. grant shizuku, pick an app, hit patch.")
    }

    fun refresh() {
        overlayGranted = Settings.canDrawOverlays(ctx)
        ShizukuBridge.refresh()
        loadApps()
    }

    private fun log(s: String) {
        log.add(s)
        if (log.size > 80) log.removeAt(0)
    }

    private fun installerOf(pkg: String): String? = try {
        if (Build.VERSION.SDK_INT >= 30) ctx.packageManager.getInstallSourceInfo(pkg).installingPackageName
        else @Suppress("DEPRECATION") ctx.packageManager.getInstallerPackageName(pkg)
    } catch (e: Throwable) {
        null
    }

    fun loadApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val pm = ctx.packageManager
            val list = pm.getInstalledApplications(0)
                .filter { it.packageName != ctx.packageName && pm.getLaunchIntentForPackage(it.packageName) != null }
                .map {
                    val icon = runCatching { it.loadIcon(pm).toBitmap(72, 72).asImageBitmap() }.getOrNull()
                    AppItem(it.packageName, it.loadLabel(pm).toString(), icon, installerOf(it.packageName))
                }
                .sortedBy { it.label.lowercase() }
            apps = list
        }
    }

    fun filtered(): List<AppItem> {
        val q = query.trim().lowercase()
        return if (q.isEmpty()) apps else apps.filter { it.label.lowercase().contains(q) || it.pkg.lowercase().contains(q) }
    }

    private fun setInstaller(pkg: String, installer: String): Boolean {
        val cmd = "pm set-installer $pkg $installer 2>&1 || cmd package set-installer $pkg $installer 2>&1"
        val res = ShizukuBridge.exec(cmd)
        val msg = ShizukuBridge.clean(res)
        if (msg.isNotEmpty()) log("  $msg")
        return installerOf(pkg) == installer
    }

    fun patch(pkg: String) {
        if (busy) return
        busy = true
        viewModelScope.launch(Dispatchers.IO) {
            log("› patching $pkg")
            val cur = installerOf(pkg)
            if (cur != Prefs.PLAY_STORE && Prefs.original(ctx, pkg) == null) Prefs.setOriginal(ctx, pkg, cur ?: "none")
            if (setInstaller(pkg, Prefs.PLAY_STORE)) {
                patched = patched + pkg
                Prefs.setPatched(ctx, patched)
                log("✓ $pkg now reports ${Prefs.PLAY_STORE}")
            } else {
                log("✗ failed. is shizuku running + permission granted?")
            }
            busy = false
            loadApps()
        }
    }

    fun revert(pkg: String) {
        if (busy) return
        val orig = Prefs.original(ctx, pkg)
        if (orig == null || orig == "none") {
            log("✗ no known original installer for $pkg (it was sideloaded). can't revert exactly.")
            return
        }
        busy = true
        viewModelScope.launch(Dispatchers.IO) {
            log("› reverting $pkg → $orig")
            if (setInstaller(pkg, orig)) {
                patched = patched - pkg
                Prefs.setPatched(ctx, patched)
                log("✓ reverted")
            } else log("✗ revert failed")
            busy = false
            loadApps()
        }
    }

    fun repatchAll() {
        if (busy || patched.isEmpty()) return
        busy = true
        viewModelScope.launch(Dispatchers.IO) {
            log("› re-applying ${patched.size} app(s) (updates reset the installer)")
            for (p in patched) {
                val ok = setInstaller(p, Prefs.PLAY_STORE)
                log(if (ok) "✓ $p" else "✗ $p")
            }
            busy = false
            loadApps()
        }
    }

    fun toggleFloating() {
        val i = Intent(ctx, FloatingService::class.java)
        if (floating.value) {
            ctx.startService(i.setAction(FloatingService.ACTION_STOP))
        } else if (overlayGranted) {
            ContextCompat.startForegroundService(ctx, i)
        }
    }

    fun applyFloatingPrefs(commit: Boolean) {
        Prefs.setSize(ctx, size)
        Prefs.setOpacity(ctx, opacity)
        if (commit && floating.value) {
            ctx.startService(Intent(ctx, FloatingService::class.java).setAction(FloatingService.ACTION_UPDATE))
        }
    }
}
