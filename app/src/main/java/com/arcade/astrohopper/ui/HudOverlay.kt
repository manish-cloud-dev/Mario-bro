package com.arcade.astrohopper.ui

import android.graphics.*
import android.view.MotionEvent
import com.arcade.astrohopper.model.ScreenState

class HudOverlay(private val v: PlatformerView) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    var leftHeld = false
    var rightHeld = false
    var downHeld = false
    var jumpHeld = false

    private val btnLeft = RectF()
    private val btnDown = RectF()
    private val btnRight = RectF()
    private val btnJump = RectF()
    private val btnFire = RectF()
    private val btnPause = RectF()

    // Pause menu buttons
    private val btnResume = RectF()
    private val btnRestart = RectF()
    private val btnMute = RectF()
    private val btnQuit = RectF()

    fun layoutButtons(w: Float, h: Float) {
        val pad = 24f
        val sz = 78f
        btnLeft.set(pad, h - pad - sz, pad + sz, h - pad)
        btnDown.set(pad + sz + 14f, h - pad - sz, pad + sz * 2 + 14f, h - pad)
        btnRight.set(pad + sz * 2 + 28f, h - pad - sz, pad + sz * 3 + 28f, h - pad)
        btnJump.set(w - pad - sz, h - pad - sz, w - pad, h - pad)
        btnFire.set(w - pad - sz * 2 - 16f, h - pad - sz, w - pad - sz - 16f, h - pad)
        btnPause.set(w - 116f, 20f, w - 24f, 66f)

        val cx = w * 0.5f
        val top = h * 0.34f
        btnResume.set(cx - 150f, top, cx + 150f, top + 54f)
        btnRestart.set(cx - 150f, top + 68f, cx + 150f, top + 122f)
        btnMute.set(cx - 150f, top + 136f, cx + 150f, top + 190f)
        btnQuit.set(cx - 150f, top + 204f, cx + 150f, top + 258f)
    }

    fun draw(c: Canvas, w: Float, h: Float) {
        paint.color = Color.WHITE
        paint.textSize = 26f
        paint.typeface = Typeface.DEFAULT_BOLD
        c.drawText("WORLD ${v.level.config.id}   SCORE ${v.score}   COINS ${v.coins}", 28f, 44f, paint)
        v.renderer.drawLifeHearts(c, v.lives)

        // Jetpack fuel bar when equipped
        if (v.player.hasJetpack) {
            paint.color = 0x88000000.toInt()
            c.drawRoundRect(220f, 68f, 340f, 84f, 6f, 6f, paint)
            paint.color = 0xFF00E5FF.toInt()
            c.drawRoundRect(222f, 70f, 222f + 116f * v.player.jetpackFuel, 82f, 5f, 5f, paint)
        }

        // Pause icon button
        paint.color = 0x66000000
        c.drawRoundRect(btnPause, 12f, 12f, paint)
        paint.color = Color.WHITE
        paint.textSize = 22f
        c.drawText("II", btnPause.centerX() - 8f, btnPause.centerY() + 8f, paint)

        // On-screen controls
        paint.textSize = 28f
        listOf(btnLeft to "◀", btnDown to "▼", btnRight to "▶", btnFire to "🔥", btnJump to "▲").forEach { (r, lbl) ->
            paint.color = 0x66000000
            c.drawRoundRect(r, 16f, 16f, paint)
            paint.color = Color.WHITE
            c.drawText(lbl, r.centerX() - 12f, r.centerY() + 10f, paint)
        }

        if (v.state != ScreenState.PLAYING) drawOverlay(c, w, h)
    }

    private fun drawOverlay(c: Canvas, w: Float, h: Float) {
        paint.color = 0xBB000000.toInt()
        c.drawRect(0f, 0f, w, h, paint)
        paint.color = Color.WHITE
        paint.textSize = 40f

        if (v.state == ScreenState.PAUSED) {
            c.drawText("GAME PAUSED", w * 0.5f - 140f, h * 0.25f, paint)
            val sfxLabel = if (v.sound.muted) "SFX: OFF" else "SFX: ON"
            listOf(
                btnResume to "RESUME",
                btnRestart to "RESTART STAGE",
                btnMute to sfxLabel,
                btnQuit to "QUIT"
            ).forEach { (r, label) ->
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
        val tx = event.x
        val ty = event.y

        if (v.state != ScreenState.PLAYING) {
            if (action != MotionEvent.ACTION_DOWN) return true
            when (v.state) {
                ScreenState.PAUSED -> when {
                    btnResume.contains(tx, ty) -> v.state = ScreenState.PLAYING
                    btnRestart.contains(tx, ty) -> { v.loadStage(v.stageIdx); v.state = ScreenState.PLAYING }
                    btnMute.contains(tx, ty) -> v.sound.muted = !v.sound.muted
                    btnQuit.contains(tx, ty) -> v.onExit()
                }
                ScreenState.STAGE_CLEAR -> { v.loadStage(v.stageIdx + 1); v.state = ScreenState.PLAYING }
                ScreenState.GAME_OVER, ScreenState.VICTORY_ALL -> v.resetNewRun()
                else -> v.state = ScreenState.PLAYING
            }
            return true
        }

        leftHeld = false; rightHeld = false; downHeld = false; jumpHeld = false
        for (i in 0 until event.pointerCount) {
            if (action == MotionEvent.ACTION_UP && i == event.actionIndex) continue
            val x = event.getX(i); val y = event.getY(i)
            val isDown = action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN
            when {
                btnLeft.contains(x, y) -> leftHeld = true
                btnRight.contains(x, y) -> rightHeld = true
                btnDown.contains(x, y) -> downHeld = true
                btnJump.contains(x, y) -> { jumpHeld = true; if (isDown) onJump() }
                btnFire.contains(x, y) -> if (isDown) onFire()
                btnPause.contains(x, y) -> if (action == MotionEvent.ACTION_DOWN) v.state = ScreenState.PAUSED
            }
        }
        return true
    }
}
