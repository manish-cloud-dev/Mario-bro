package com.arcade.astrohopper.ui

import android.graphics.*
import com.arcade.astrohopper.model.*
import com.arcade.astrohopper.world.*
import kotlin.math.sin

class GameRenderer {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    fun drawParallaxBackground(
        c: Canvas, w: Float, h: Float, camX: Float, time: Float, cfg: StageConfig
    ) {
        paint.shader = LinearGradient(0f, 0f, 0f, h, cfg.skyTop, cfg.skyBottom, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        // Distant Mountains (0.2x parallax)
        paint.color = if (cfg.isFortress) 0xFF3E1414.toInt() else 0x4437474F
        val mSpan = 340f
        val mOffset = -(camX * 0.2f) % mSpan
        for (i in -1..5) {
            val bx = mOffset + i * mSpan
            path.reset()
            path.moveTo(bx, h)
            path.lineTo(bx + 150f, h * 0.42f)
            path.lineTo(bx + 310f, h)
            path.close()
            c.drawPath(path, paint)
        }

        // Animated Clouds / Ash Embers (0.35x parallax + drift)
        paint.color = if (cfg.isFortress) 0x66FF5722 else 0xCCFFFFFF.toInt()
        val cSpan = 300f
        val cOffset = -((camX * 0.35f + time * 18f) % cSpan)
        for (i in -1..5) {
            val cx = cOffset + i * cSpan
            val cy = h * (0.18f + (i % 2) * 0.09f)
            c.drawCircle(cx, cy, 24f, paint)
            c.drawCircle(cx + 22f, cy - 8f, 28f, paint)
            c.drawCircle(cx + 46f, cy, 22f, paint)
        }
    }

    fun drawTile(c: Canvas, tile: TileType, x: Float, y: Float, s: Float, time: Float, cfg: StageConfig) {
        when (tile) {
            TileType.GROUND -> {
                paint.color = cfg.groundBodyColor
                c.drawRect(x, y, x + s, y + s, paint)
                paint.color = cfg.groundTopColor
                c.drawRect(x, y, x + s, y + 10f, paint)
            }
            TileType.BRICK -> {
                paint.color = 0xFFB7410E.toInt()
                c.drawRoundRect(x + 1f, y + 1f, x + s - 1f, y + s - 1f, 6f, 6f, paint)
                paint.color = 0xFF5D2006.toInt()
                c.drawLine(x, y + s * 0.5f, x + s, y + s * 0.5f, paint)
            }
            TileType.Q_COIN, TileType.Q_POWER, TileType.Q_STAR, TileType.Q_JETPACK -> {
                val pulse = (sin(time * 6f) * 20f).toInt()
                paint.color = Color.rgb(255, (193 + pulse).coerceIn(0, 255), 7)
                c.drawRoundRect(x + 2f, y + 2f, x + s - 2f, y + s - 2f, 8f, 8f, paint)
                paint.color = 0xFF4E342E.toInt()
                paint.textSize = 26f
                paint.typeface = Typeface.DEFAULT_BOLD
                val glyph = when (tile) {
                    TileType.Q_STAR -> "★"
                    TileType.Q_JETPACK -> "▲"
                    else -> "?"
                }
                c.drawText(glyph, x + 15f, y + 33f, paint)
            }
            TileType.USED_BLOCK -> {
                paint.color = 0xFF6D4C41.toInt()
                c.drawRoundRect(x + 2f, y + 2f, x + s - 2f, y + s - 2f, 6f, 6f, paint)
            }
            TileType.PIPE, TileType.WARP_PIPE -> {
                val glow = if (tile == TileType.WARP_PIPE) (sin(time * 5f) * 40f).toInt() else 0
                paint.color = Color.rgb(30, (180 + glow).coerceIn(0, 255), 70)
                c.drawRoundRect(x + 2f, y, x + s - 2f, y + s, 6f, 6f, paint)
                if (tile == TileType.WARP_PIPE) {
                    paint.color = 0xFFFFFF8D.toInt()
                    paint.textSize = 18f
                    c.drawText("▼", x + 15f, y + 28f, paint)
                }
            }
            TileType.LAVA -> {
                val wave = sin(time * 5f + x * 0.05f) * 4f
                paint.color = 0xFFD84315.toInt()
                c.drawRect(x, y + 8f + wave, x + s, y + s, paint)
                paint.color = 0xFFFFAB00.toInt()
                c.drawRect(x, y + 8f + wave, x + s, y + 15f + wave, paint)
            }
            TileType.FLAG_POLE -> {
                paint.color = 0xFFCFD8DC.toInt()
                c.drawRect(x + s * 0.44f, y, x + s * 0.56f, y + s, paint)
            }
            TileType.EMPTY -> Unit
        }
    }
