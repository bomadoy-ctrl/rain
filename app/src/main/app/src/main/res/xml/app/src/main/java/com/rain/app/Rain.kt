package com.rain.app

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import kotlin.random.Random

class Drop(var x: Float, var y: Float, var r: Float) {
    var vy = 0f
    var vx = 0f
    var wait = 0
}

class RainService : WallpaperService() {
    override fun onCreateEngine(): Engine = RainEngine()

    inner class RainEngine : Engine(), SensorEventListener {
        private val handler = Handler(Looper.getMainLooper())
        private val drops = ArrayList<Drop>()
        private val rnd = Random(System.nanoTime())
        private val sm = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        private val rect = RectF()
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val dark = Paint(Paint.ANTI_ALIAS_FLAG)
        private val light = Paint(Paint.ANTI_ALIAS_FLAG)
        private val spot = Paint(Paint.ANTI_ALIAS_FLAG)
        private val trail = Paint(Paint.ANTI_ALIAS_FLAG)
        private var bg: Bitmap? = null
        private var w = 0
        private var h = 0
        private var shown = false
        private var tiltX = 0f
        private var density = 50
        private var frameNo = 0
        private var lastTouch = 0L

        private val tick = object : Runnable {
            override fun run() {
                frame()
                if (shown) handler.postDelayed(this, 25)
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder?) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
            fill.style = Paint.Style.FILL
            fill.color = Color.argb(55, 255, 255, 255)
            dark.style = Paint.Style.STROKE
            dark.color = Color.argb(120, 0, 0, 0)
            light.style = Paint.Style.STROKE
            light.color = Color.argb(150, 255, 255, 255)
            spot.style = Paint.Style.FILL
            spot.color = Color.argb(220, 255, 255, 255)
            trail.style = Paint.Style.STROKE
            trail.strokeCap = Paint.Cap.ROUND
            trail.color = Color.argb(35, 255, 255, 255)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder?, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            w = width
            h = height
            makeBg()
            drops.clear()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            shown = visible
            handler.removeCallbacks(tick)
            if (visible) {
                val s = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
                if (s != null) sm.registerListener(this, s, SensorManager.SENSOR_DELAY_GAME)
                handler.post(tick)
            } else {
                sm.unregisterListener(this)
            }
        }

        override fun onDestroy() {
            shown = false
            handler.removeCallbacks(tick)
            sm.unregisterListener(this)
            super.onDestroy()
        }

        override fun onTouchEvent(event: MotionEvent?) {
            if (event == null) return
            if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE) {
                val now = System.currentTimeMillis()
                if (now - lastTouch > 70 && drops.size < 140) {
                    lastTouch = now
                    val dp = resources.displayMetrics.density
                    val d = Drop(event.x, event.y, (5f + rnd.nextFloat() * 5f) * dp)
                    d.wait = 4
                    drops.add(d)
                }
            }
        }

        override fun onSensorChanged(e: SensorEvent?) {
            if (e == null) return
            tiltX += (-e.values[0] - tiltX) * 0.2f
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

        private fun makeBg() {
            if (w <= 0 || h <= 0) return
            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            val wf = w.toFloat()
            val hf = h.toFloat()
            p.shader = LinearGradient(
                0f, 0f, 0f, hf,
                intArrayOf(Color.rgb(12, 16, 28), Color.rgb(34, 44, 66), Color.rgb(70, 60, 70)),
                floatArrayOf(0f, 0.6f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRect(0f, 0f, wf, hf, p)
            p.shader = null
            val r = Random(7)
            var x = 0f
            while (x < wf) {
                val bw = 40f + r.nextFloat() * 90f
                val bh = hf * (0.18f + r.nextFloat() * 0.30f)
                p.color = Color.argb(200, 8, 10, 18)
                c.drawRect(x, hf - bh, x + bw, hf, p)
                p.color = Color.argb(160, 255, 200, 120)
                var wy = hf - bh + 20f
                while (wy < hf - 30f) {
                    var wx = x + 8f
                    while (wx < x + bw - 12f) {
                        if (r.nextFloat() < 0.35f) c.drawRect(wx, wy, wx + 6f, wy + 9f, p)
                        wx += 16f
                    }
                    wy += 22f
                }
                x += bw + 6f
            }
            for (i in 0 until 40) {
                val cx = r.nextFloat() * wf
                val cy = hf * (0.45f + r.nextFloat() * 0.5f)
                val rad = 20f + r.nextFloat() * 60f
                val col = when (r.nextInt(3)) {
                    0 -> Color.rgb(255, 170, 80)
                    1 -> Color.rgb(255, 220, 150)
                    else -> Color.rgb(120, 170, 255)
                }
                val rp = Paint(Paint.ANTI_ALIAS_FLAG)
                rp.shader = RadialGradient(
                    cx, cy, rad,
                    Color.argb(120, Color.red(col), Color.green(col), Color.blue(col)),
                    Color.argb(0, Color.red(col), Color.green(col), Color.blue(col)),
                    Shader.TileMode.CLAMP
                )
                c.drawCircle(cx, cy, rad, rp)
            }
            bg = b
        }

        private fun update() {
            frameNo++
            if (frameNo % 40 == 1) {
                density = getSharedPreferences("rain", Context.MODE_PRIVATE).getInt("density", 50)
            }
            val dp = resources.displayMetrics.density
            val want = 8 + density * 0.45f
            if (w > 0 && drops.size < want && rnd.nextFloat() < 0.3f) {
                val d = Drop(
                    rnd.nextFloat() * w,
                    rnd.nextFloat() * h,
                    (2.5f + rnd.nextFloat() * 5.5f) * dp
                )
                d.wait = 20 + rnd.nextInt(180)
                drops.add(d)
            }
            val iter = drops.iterator()
            while (iter.hasNext()) {
                val d = iter.next()
                if (d.wait > 0) {
                    d.wait--
                    d.r += 0.004f * dp
                    continue
                }
                val tv = (1.5f + d.r / dp * 0.7f) * dp
                d.vy += (tv - d.vy) * 0.08f
                d.vx = tiltX * 0.22f * dp + (rnd.nextFloat() - 0.5f) * 0.6f * dp
                d.x += d.vx
                d.y += d.vy
                if (rnd.nextFloat() < 0.012f) {
                    d.wait = 10 + rnd.nextInt(60)
                    d.vy = 0f
                }
                if (d.y - d.r > h || d.x < -50f || d.x > w + 50f) iter.remove()
            }
        }

        private fun draw(c: Canvas) {
            val b = bg
            if (b != null) c.drawBitmap(b, 0f, 0f, null) else c.drawColor(Color.BLACK)
            val dp = resources.displayMetrics.density
            dark.strokeWidth = 1.4f * dp
            light.strokeWidth = 1.2f * dp
            for (d in drops) {
                if (d.vy > 0.5f) {
                    trail.strokeWidth = d.r * 0.5f
                    c.drawLine(d.x, d.y - d.r, d.x - d.vx * 4f, d.y - d.r - d.vy * 7f, trail)
                }
                rect.set(d.x - d.r * 0.85f, d.y - d.r * 1.1f, d.x + d.r * 0.85f, d.y + d.r * 1.1f)
                c.drawOval(rect, fill)
                c.drawArc(rect, 20f, 140f, false, dark)
                c.drawArc(rect, 200f, 120f, false, light)
                c.drawCircle(d.x - d.r * 0.3f, d.y - d.r * 0.45f, d.r * 0.2f, spot)
            }
        }

        private fun frame() {
            val holder = surfaceHolder
            var c: Canvas? = null
            try {
                c = holder.lockCanvas()
                if (c != null) {
                    update()
                    draw(c)
                }
            } catch (e: Throwable) {
            } finally {
                if (c != null) {
                    try {
                        holder.unlockCanvasAndPost(c)
                    } catch (e: Throwable) {
                    }
                }
            }
        }
    }
}

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("rain", MODE_PRIVATE)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(48, 96, 48, 48)

        val t = TextView(this)
        val start = prefs.getInt("density", 50)
        t.text = "Yomg'ir zichligi: $start"
        root.addView(t)

        val sb = SeekBar(this)
        sb.max = 100
        sb.progress = start
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) {
                prefs.edit().putInt("density", p).apply()
                t.text = "Yomg'ir zichligi: $p"
            }

            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        root.addView(sb)

        val btn = Button(this)
        btn.text = "Oboyni qo'yish"
        btn.setOnClickListener {
            try {
                val i = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                i.putExtra(
                    WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                    ComponentName(this, RainService::class.java)
                )
                startActivity(i)
            } catch (e: Throwable) {
                try {
                    startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
                } catch (e2: Throwable) {
                    t.text = "Xato: $e2"
                }
            }
        }
        root.addView(btn)
        setContentView(root)
    }
}
