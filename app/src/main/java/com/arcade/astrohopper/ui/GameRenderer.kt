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
    
    fun drawLifeHearts(c: Canvas, lives: Int, maxDisplay: Int = 5) {
        val count = lives.coerceIn(0, maxDisplay)
        for (i in 0 until count) {
            val hx = 28f + i * 34f
            val hy = 66f
            paint.color = 0xFFFF1744.toInt()
            c.drawCircle(hx + 7f, hy + 7f, 7f, paint)
            c.drawCircle(hx + 17f, hy + 7f, 7f, paint)
            path.reset()
            path.moveTo(hx, hy + 9f)
            path.lineTo(hx + 24f, hy + 9f)
            path.lineTo(hx + 12f, hy + 23f)
            path.close()
            c.drawPath(path, paint)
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
    fun drawPlayer(c: Canvas, p: Player, time: Float) {
        if (p.invulnTimer > 0f && !p.isStarActive && (time * 18f).toInt() % 2 == 0) return
        val cx = p.x + p.width * 0.5f

        // Rainbow Invincibility Star Aura
        if (p.isStarActive) {
            paint.color = Color.HSVToColor(110, floatArrayOf((time * 360f) % 360f, 0.9f, 1f))
            c.drawCircle(cx, p.y + p.height * 0.5f, p.height * 0.65f, paint)
        }

        // Jetpack Thruster Pack & Flame
        if (p.hasJetpack) {
            val packX = if (p.facingRight) p.x - 8f else p.x + p.width - 2f
            paint.color = 0xFFCFD8DC.toInt()
            c.drawRoundRect(packX, p.y + 14f, packX + 10f, p.y + p.height - 10f, 4f, 4f, paint)
            if (!p.onGround && p.vy < 40f) {
                paint.color = 0xFFFF6D00.toInt()
                c.drawCircle(packX + 5f, p.y + p.height - 4f, 6f + sin(time * 30f) * 2f, paint)
            }
        }

        // Suit Body & Overalls
        paint.color = when {
            p.isStarActive -> Color.HSVToColor(floatArrayOf((time * 420f) % 360f, 0.85f, 1f))
            p.power == PowerState.FIRE -> 0xFFFFFFFF.toInt()
            else -> 0xFFE53935.toInt()
        }
        c.drawRoundRect(p.x + 4f, p.y + 16f, p.x + p.width - 4f, p.y + p.height - 6f, 8f, 8f, paint)
        paint.color = if (p.power == PowerState.FIRE) 0xFFD32F2F.toInt() else 0xFF1E88E5.toInt()
        c.drawRect(p.x + 6f, p.y + p.height * 0.52f, p.x + p.width - 6f, p.y + p.height - 6f, paint)

        // Helmet & Visor
        paint.color = 0xFFFFCC80.toInt()
        c.drawCircle(cx, p.y + 13f, 12f, paint)
        paint.color = 0xFF00E5FF.toInt()
        val visorX = if (p.facingRight) cx + 2f else cx - 10f
        c.drawRoundRect(visorX, p.y + 8f, visorX + 9f, p.y + 15f, 3f, 3f, paint)

        // Boots
        paint.color = 0xFF4E342E.toInt()
        c.drawRoundRect(p.x + 3f, p.y + p.height - 8f, p.x + 15f, p.y + p.height, 3f, 3f, paint)
        c.drawRoundRect(p.x + p.width - 15f, p.y + p.height - 8f, p.x + p.width - 3f, p.y + p.height, 3f, 3f, paint)
    }

    fun drawEnemy(c: Canvas, e: Enemy, time: Float) {
        if (!e.alive && e.squishedTimer <= 0f) return
        when (e.type) {
            EnemyType.WALKER_BOT -> {
                paint.color = 0xFF8D6E63.toInt()
                c.drawArc(e.x, e.y, e.x + e.width, e.y + e.height * 1.2f, 180f, 180f, true, paint)
                paint.color = 0xFFFFEB3B.toInt()
                c.drawCircle(e.x + 12f, e.y + 16f, 4f, paint)
                c.drawCircle(e.x + 26f, e.y + 16f, 4f, paint)
            }
            EnemyType.SHELL_TROOPER -> {
                paint.color = 0xFF2E7D32.toInt()
                c.drawRoundRect(e.x + 2f, e.y + 8f, e.x + e.width - 2f, e.y + e.height, 12f, 12f, paint)
                paint.color = 0xFFFFF59D.toInt()
                c.drawCircle(e.x + 10f, e.y + 10f, 7f, paint)
            }
            EnemyType.LAVA_BOSS -> {
                // Spiked Dark Shell & Armored Torso
                paint.color = 0xFF212121.toInt()
                c.drawRoundRect(e.x + 6f, e.y + 14f, e.x + e.width - 6f, e.y + e.height, 18f, 18f, paint)
                paint.color = 0xFFD84315.toInt()
                c.drawRoundRect(e.x + 14f, e.y + 24f, e.x + e.width - 14f, e.y + e.height - 6f, 10f, 10f, paint)
                // Horns & Glowing Eyes
                paint.color = 0xFFFFECB3.toInt()
                c.drawCircle(e.x + 18f, e.y + 12f, 8f, paint)
                c.drawCircle(e.x + e.width - 18f, e.y + 12f, 8f, paint)
                paint.color = 0xFFFF1744.toInt()
                c.drawCircle(e.x + 24f, e.y + 32f, 5f + sin(time * 10f), paint)
                // Boss HP Bar
                paint.color = 0xFF424242.toInt()
                c.drawRect(e.x, e.y - 14f, e.x + e.width, e.y - 6f, paint)
                paint.color = 0xFFFF3D00.toInt()
                c.drawRect(e.x, e.y - 14f, e.x + e.width * (e.hp / 6f), e.y - 6f, paint)
            }
        }
    }

    fun drawPowerUp(c: Canvas, item: PowerUpItem, time: Float) {
        if (item.collected) return
        val cx = item.x + 18f
        val cy = item.y + 18f
        when (item.type) {
            ItemType.MUSHROOM -> {
                paint.color = 0xFFE53935.toInt()
                c.drawArc(item.x, item.y, item.x + 36f, item.y + 34f, 180f, 180f, true, paint)
                paint.color = 0xFFFFF8E1.toInt()
                c.drawRect(item.x + 10f, item.y + 18f, item.x + 26f, item.y + 34f, paint)
            }
            ItemType.FIRE_FLOWER -> {
                paint.color = 0xFFFF6F00.toInt()
                c.drawCircle(cx, cy - 4f, 13f, paint)
                paint.color = 0xFFFFEE58.toInt()
                c.drawCircle(cx, cy - 4f, 6f, paint)
            }
            ItemType.STAR_POWER -> {
                paint.color = Color.HSVToColor(floatArrayOf((time * 400f) % 360f, 0.9f, 1f))
                c.drawCircle(cx, cy, 14f, paint)
                paint.color = 0xFF212121.toInt()
                c.drawCircle(cx - 4f, cy - 2f, 2.2f, paint)
                c.drawCircle(cx + 4f, cy - 2f, 2.2f, paint)
            }
            ItemType.JETPACK -> {
                paint.color = 0xFF00B0FF.toInt()
                c.drawRoundRect(item.x + 6f, item.y + 4f, item.x + 30f, item.y + 32f, 6f, 6f, paint)
                paint.color = 0xFFFFAB00.toInt()
                c.drawRect(item.x + 10f, item.y + 28f, item.x + 26f, item.y + 36f, paint)
            }
        }
    }
}
