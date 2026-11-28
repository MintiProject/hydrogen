package dev.hydrogen.loader

import android.content.ComponentName
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import kotlinx.coroutines.flow.MutableStateFlow
import rikka.shizuku.Shizuku

object ShizukuBridge {
    enum class State { NOT_RUNNING, NO_PERMISSION, READY }

    private const val REQ = 4242
    val state = MutableStateFlow(State.NOT_RUNNING)

    @Volatile private var service: IUserService? = null
    private var inited = false
    private var binding = false

    private val args by lazy {
        Shizuku.UserServiceArgs(ComponentName(BuildConfig.APPLICATION_ID, UserService::class.java.name))
            .daemon(false)
            .processNameSuffix("shell")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val conn = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            binding = false
            service = if (binder != null && binder.pingBinder()) IUserService.Stub.asInterface(binder) else null
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
        }
    }

    fun init() {
        if (inited) return
        inited = true
        Shizuku.addBinderReceivedListenerSticky { refresh() }
        Shizuku.addBinderDeadListener {
            service = null
            binding = false
            refresh()
        }
        Shizuku.addRequestPermissionResultListener { _, _ -> refresh() }
        refresh()
    }

    fun refresh() {
        state.value = try {
            when {
                !Shizuku.pingBinder() || Shizuku.isPreV11() -> State.NOT_RUNNING
                Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED -> State.NO_PERMISSION
                else -> State.READY
            }
        } catch (e: Throwable) {
            State.NOT_RUNNING
        }
        if (state.value == State.READY && service == null) bind()
    }

    /** @return false if the user permanently denied it and has to enable it inside Shizuku. */
    fun requestPermission(): Boolean {
        return try {
            if (Shizuku.shouldShowRequestPermissionRationale()) false
            else {
                Shizuku.requestPermission(REQ)
                true
            }
        } catch (e: Throwable) {
            false
        }
    }

    private fun bind() {
        if (binding) return
        binding = true
        try {
            Shizuku.bindUserService(args, conn)
        } catch (e: Throwable) {
            binding = false
        }
    }

    /** Blocking. Call off the main thread. */
    fun exec(cmd: String): String {
        var s = service
        if (s == null) {
            refresh()
            val t = System.currentTimeMillis()
            while (service == null && System.currentTimeMillis() - t < 4000) Thread.sleep(50)
            s = service
        }
        if (s == null) return "shizuku not ready\n[exit -1]"
        return try {
            s.exec(cmd)
        } catch (e: Throwable) {
            "error: ${e.message}\n[exit -1]"
        }
    }

    fun ok(result: String) = result.trimEnd().endsWith("[exit 0]")

    fun clean(result: String) = result.replace(Regex("\\[exit -?\\d+]\\s*$"), "").trim()

    /** KEYCODE_F1 = 131 */
    fun pressF1() = exec("input keyevent 131")
}
