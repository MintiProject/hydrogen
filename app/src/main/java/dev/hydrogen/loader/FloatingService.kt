package dev.hydrogen.loader

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.provider.Settings
import android.view.*
import android.view.animation.DecelerateInterpolator
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.Executors
import kotlin.math.hypot

class FloatingService : Service() {

    companion object {
        const val ACTION_STOP = "dev.hydrogen.loader.STOP"
        const val ACTION_UPDATE = "dev.hydrogen.loader.UPDATE"
        private const val CHANNEL = "hydrogen_floating"
        val running = MutableStateFlow(false)
    }

    private lateinit var wm: WindowManager
    private var view: FloatingButtonView? = null
    private var lp: WindowManager.LayoutParams? = null
    private val io = Executors.newSingleThreadExecutor()
    private val main by lazy { Handler(mainLooper) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        ShizukuBridge.init()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_UPDATE -> {
                if (view != null) rebuildView()
                return START_STICKY
            }
        }

        ServiceCompat.startForeground(
            this, 1, buildNotification(),
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        )

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (view == null) addView()
        running.value = true
        return START_STICKY
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Floating button", NotificationManager.IMPORTANCE_LOW))
        }
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(
            this, 1, Intent(this, FloatingService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("Hydrogen button is active")
            .setContentText("Tap the floating button to send F1")
            .setContentIntent(open)
            .addAction(0, "Stop", stop)
            .setOngoing(true)
            .build()
    }

    private fun rebuildView() {
        view?.let { runCatching { wm.removeView(it) } }
        view = null
        addView()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun addView() {
        val dm = resources.displayMetrics
        val size = (Prefs.size(this) * dm.density).toInt()
        val pad = (size * 0.25f).toInt()
        val total = size + 2 * pad

        val params = WindowManager.LayoutParams(
            total, total,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            val sx = Prefs.posX(this@FloatingService)
            val sy = Prefs.posY(this@FloatingService)
            x = if (sx >= 0) sx.coerceAtMost(dm.widthPixels - total) else dm.widthPixels - total
            y = if (sy >= 0) sy.coerceAtMost(dm.heightPixels - total) else dm.heightPixels / 3
        }
        lp = params

        val v = FloatingButtonView(this, size, pad)
        v.alpha = Prefs.opacity(this)

        val slop = ViewConfiguration.get(this).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var dragging = false

        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY
                    startX = params.x; startY = params.y
                    dragging = false
                    v.setPressedVisual(true)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (!dragging && hypot(dx, dy) > slop) dragging = true
                    if (dragging) {
                        val d = resources.displayMetrics
                        params.x = (startX + dx).toInt().coerceIn(0, d.widthPixels - total)
                        params.y = (startY + dy).toInt().coerceIn(0, d.heightPixels - total)
                        runCatching { wm.updateViewLayout(v, params) }
                    }
                }
                MotionEvent.ACTION_UP -> {
                    v.setPressedVisual(false)
                    if (dragging) snapToEdge(v, params, total) else pressF1(v)
                }
                MotionEvent.ACTION_CANCEL -> v.setPressedVisual(false)
            }
            true
        }

        wm.addView(v, params)
        view = v
    }

    private fun snapToEdge(v: View, p: WindowManager.LayoutParams, total: Int) {
        val w = resources.displayMetrics.widthPixels
        val target = if (p.x + total / 2 < w / 2) 0 else w - total
        ValueAnimator.ofInt(p.x, target).apply {
            duration = 220
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                p.x = it.animatedValue as Int
                runCatching { wm.updateViewLayout(v, p) }
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(a: android.animation.Animator) {
                    Prefs.setPos(this@FloatingService, p.x, p.y)
                }
            })
            start()
        }
    }

    private fun pressF1(v: View) {
        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        io.execute {
            val r = ShizukuBridge.pressF1()
            if (!ShizukuBridge.ok(r)) {
                main.post { Toast.makeText(this, "F1 failed — is Shizuku running?", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    override fun onDestroy() {
        view?.let { runCatching { wm.removeView(it) } }
        view = null
        running.value = false
        io.shutdown()
        super.onDestroy()
    }
}
