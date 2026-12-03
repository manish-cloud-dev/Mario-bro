package com.arcade.astrohopper.ui

import android.graphics.*
import android.view.MotionEvent
import com.arcade.astrohopper.model.ScreenState
import kotlin.math.hypot

class HudOverlay(private val v: PlatformerView) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    // Normalized analog joystick axes (-1f..1f)
    var joyX = 0f
    var joyY = 0f
    var jumpHeld = false

    private var joyPointerId = -1
    private var joyBaseX = 170f
    private var joyBaseY = 500f
    private var joyKnobX = 170f
    private var joyKnobY = 500f
    private var joyRadius = 92f

    private var jumpCenterX = 0f
    private var jumpCenterY = 0f
    private var fireCenterX = 0f
    private var fireCenterY = 0f
    private var actionRadius = 56f

    private val btnPause = RectF()
    private val btnResume = RectF()
    private val btnRestart = RectF()
    private val btnMute = RectF()
    private val btnQuit = RectF()

    fun layoutButtons(w: Float, h: Float) {
        joyRadius = (h * 0.14f).coerceIn(72f, 115f)
        joyBaseX = joyRadius + 56f
        joyBaseY = h - joyRadius - 44f
        joyKnobX = joyBaseX
        joyKnobY = joyBaseY

        actionRadius = (h * 0.09f).coerceIn(48f, 72f)
        jumpCenterX = w - actionRadius - 44f
        jumpCenterY = h - actionRadius - 44f
        fireCenterX = jumpCenterX - actionRadius * 2.35f
        fireCenterY = jumpCenterY + 12f

        btnPause.set(w - 116f, 20f, w - 24f, 66f)
        val cx = w * 0.5f
        val top = h * 0.34f
        btnResume.set(cx - 150f, top, cx + 150f, top + 54f)
        btnRestart.set(cx - 150f, top + 68f, cx + 150f, top + 122f)
        btnMute.set(cx - 150f, top + 136f, cx + 150f, top + 190f)
        btnQuit.set(cx - 150f, top + 204f, cx + 150f, top + 258f)
    }

    fun draw(c: Canvas, w: Float, h: Float) {
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.textSize = 26f
        paint.typeface = Typeface.DEFAULT_BOLD
        c.drawText("WORLD ${v.level.config.id}   SCORE ${v.score}   COINS ${v.coins}", 28f, 44f, paint)
        v.renderer.drawLifeHearts(c, v.lives)

        if (v.player.hasJetpack) {
            paint.color = 0x55000000
            c.drawRoundRect(220f, 68f, 340f, 84f, 6f, 6f, paint)
            paint.color = 0xCC00E5FF.toInt()
            c.drawRoundRect(222f, 70f, 222f + 116f * v.player.jetpackFuel, 82f, 5f, 5f, paint)
        }

        // 90% Transparent Pause Button
        paint.color = Color.argb(26, 255, 255, 255)
        c.drawRoundRect(btnPause, 12f, 12f, paint)
        paint.color = Color.argb(140, 255, 255, 255)
        paint.textSize = 22f
        c.drawText("II", btnPause.centerX() - 8f, btnPause.centerY() + 8f, paint)

        // 90% Transparent Analog Joystick (Outer Ring + Inner Thumb Knob)
        paint.color = Color.argb(26, 255, 255, 255)
        c.drawCircle(joyBaseX, joyBaseY, joyRadius, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = Color.argb(55, 255, 255, 255)
        c.drawCircle(joyBaseX, joyBaseY, joyRadius, paint)

        paint.style = Paint.Style.FILL
        paint.color = Color.argb(46, 255, 255, 255)
        c.drawCircle(joyKnobX, joyKnobY, joyRadius * 0.42f, paint)

        // 90% Transparent Action Circles (Jump & Fire)
        drawActionCircle(c, jumpCenterX, jumpCenterY, actionRadius, "JUMP")
        drawActionCircle(c, fireCenterX, fireCenterY, actionRadius * 0.88f, "FIRE")

        if (v.state != ScreenState.PLAYING) drawOverlay(c, w, h)
    }

    private fun drawActionCircle(c: Canvas, cx: Float, cy: Float, r: Float, label: String) {
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(26, 255, 255, 255)
        c.drawCircle(cx, cy, r, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = Color.argb(55, 255, 255, 255)
        c.drawCircle(cx, cy, r, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(110, 255, 255, 255)
        paint.textSize = 20f
        c.drawText(label, cx - paint.measureText(label) * 0.5f, cy + 7f, paint)
    }

    private fun drawOverlay(c: Canvas, w: Float, h: Float) {
        paint.style = Paint.Style.FILL
        paint.color = 0xBB000000.toInt()
        c.drawRect(0f, 0f, w, h, paint)
        paint.color = Color.WHITE
        paint.textSize = 40f

        if (v.state == ScreenState.PAUSED) {
            c.drawText("GAME PAUSED", w * 0.5f - 140f, h * 0.25f, paint)
            val sfxLabel = if (v.sound.muted) "SFX: OFF" else "SFX: ON"
            listOf(btnResume to "RESUME", btnRestart to "RESTART STAGE", btnMute to sfxLabel, btnQuit to "QUIT").forEach { (r, label) ->
                paint.color = 0xFF37474F.toInt()
                c.drawRoundRect(r, 12f, 12f, paint)
                paint.color = Color.WHITE
                paint.textSize = 24f
                c.drawText(label, r.left + 28f, r.centerY() + 8f, paint)
            }
            return
        }

        val title = when (v.state) {
            ScreenState.START_MENU -> "SUPER ASTRO HOPPER — 3 LIVES — TAP TO START"
            ScreenState.STAGE_CLEAR -> "STAGE CLEAR! — TAP FOR NEXT WORLD"
            ScreenState.VICTORY_ALL -> "LAVA BOSS DEFEATED! — TAP TO PLAY AGAIN"
            else -> "GAME OVER (0 LIVES) — TAP TO RETRY"
        }
        c.drawText(title, w * 0.13f, h * 0.5f, paint)
    }

    fun handleTouch(event: MotionEvent, onJump: () -> Unit, onFire: () -> Unit): Boolean {
        val action = event.actionMasked
        val idx = event.actionIndex

        if (v.state != ScreenState.PLAYING) {
            if (action != MotionEvent.ACTION_DOWN) return true
            when (v.state) {
                ScreenState.PAUSED -> when {
                    btnResume.contains(event.x, event.y) -> v.state = ScreenState.PLAYING
                    btnRestart.contains(event.x, event.y) -> { v.loadStage(v.stageIdx); v.state = ScreenState.PLAYING }
                    btnMute.contains(event.x, event.y) -> v.sound.muted = !v.sound.muted
                    btnQuit.contains(event.x, event.y) -> v.onExit()
                }
                ScreenState.STAGE_CLEAR -> { v.loadStage(v.stageIdx + 1); v.state = ScreenState.PLAYING }
                ScreenState.GAME_OVER, ScreenState.VICTORY_ALL -> v.resetNewRun()
                else -> v.state = ScreenState.PLAYING
            }
            return true
        }

        when (action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = event.getX(idx); val y = event.getY(idx)
                val pid = event.getPointerId(idx)
                when {
                    btnPause.contains(x, y) -> v.state = ScreenState.PAUSED
                    hypot(x - jumpCenterX, y - jumpCenterY) <= actionRadius * 1.35f -> {
                        jumpHeld = true; onJump()
                    }
                    hypot(x - fireCenterX, y - fireCenterY) <= actionRadius * 1.35f -> onFire()
                    x < v.width * 0.5f && joyPointerId == -1 -> {
                        joyPointerId = pid
                        joyBaseX = x; joyBaseY = y
                        updateJoystick(x, y)
                    }
                }
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.pointerCount) {
                    if (event.getPointerId(i) == joyPointerId) {
                        updateJoystick(event.getX(i), event.getY(i))
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                val pid = event.getPointerId(idx)
                if (pid == joyPointerId || action == MotionEvent.ACTION_CANCEL) {
                    joyPointerId = -1
                    joyX = 0f; joyY = 0f
                    joyKnobX = joyBaseX; joyKnobY = joyBaseY
                }
                val x = event.getX(idx); val y = event.getY(idx)
                if (hypot(x - jumpCenterX, y - jumpCenterY) <= actionRadius * 1.5f) jumpHeld = false
            }
        }
        return true
    }

    private fun updateJoystick(tx: Float, ty: Float) {
        val dx = tx - joyBaseX
        val dy = ty - joyBaseY
        val dist = hypot(dx, dy)
        val clamped = dist.coerceAtMost(joyRadius)
        val angle = kotlin.math.atan2(dy, dx)
        joyKnobX = joyBaseX + kotlin.math.cos(angle) * clamped
        joyKnobY = joyBaseY + kotlin.math.sin(angle) * clamped
        joyX = (joyKnobX - joyBaseX) / joyRadius
        joyY = (joyKnobY - joyBaseY) / joyRadius
    }
}
