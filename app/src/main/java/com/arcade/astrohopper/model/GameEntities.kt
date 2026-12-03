package com.arcade.astrohopper.model

enum class ScreenState { START_MENU, PLAYING, PAUSED, STAGE_CLEAR, GAME_OVER, VICTORY_ALL }
enum class PowerState { SMALL, SUPER, FIRE }
enum class EnemyType { WALKER_BOT, SHELL_TROOPER, LAVA_BOSS }
enum class ItemType { MUSHROOM, FIRE_FLOWER, STAR_POWER, JETPACK }

data class MovingPlatform(
    var x: Float, var y: Float, val width: Float, val height: Float,
    val startX: Float, val endX: Float, val speed: Float, var dir: Float = 1f
) {
    var deltaX: Float = 0f
}

data class Player(
    var x: Float = 96f,
    var y: Float = 200f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var power: PowerState = PowerState.SMALL,
    var facingRight: Boolean = true,
    var onGround: Boolean = false,
    var coyoteTimer: Float = 0f,
    var invulnTimer: Float = 0f,
    var starTimer: Float = 0f,
    var jetpackFuel: Float = 0f,
    var hasJetpack: Boolean = false,
    var animTimer: Float = 0f,
    var ridingPlatform: MovingPlatform? = null
) {
    val width: Float get() = 34f
    val height: Float get() = if (power == PowerState.SMALL) 42f else 62f
    val isStarActive: Boolean get() = starTimer > 0f
}

data class Enemy(
    var x: Float, var y: Float, val type: EnemyType,
    var vx: Float = -95f, var vy: Float = 0f,
    var hp: Int = if (type == EnemyType.LAVA_BOSS) 6 else 1,
    var alive: Boolean = true, var squishedTimer: Float = 0f,
    var shellSliding: Boolean = false, var attackCooldown: Float = 2.2f,
    val homeX: Float = x
) {
    val width: Float get() = if (type == EnemyType.LAVA_BOSS) 78f else 38f
    val height: Float get() = if (type == EnemyType.LAVA_BOSS) 84f else 38f
}

data class PowerUpItem(
    var x: Float, var y: Float, val type: ItemType,
    var vx: Float = 75f, var vy: Float = 0f,
    var emergeY: Float = y - 44f, var emerging: Boolean = true, var collected: Boolean = false
)

data class Fireball(
    var x: Float, var y: Float, var vx: Float, var vy: Float = 0f,
    val fromBoss: Boolean = false, var active: Boolean = true, var life: Float = 2.8f
)

data class WarpPipe(
    val entryCol: Int, val entryRow: Int,
    val destX: Float, val destY: Float,
    val isReturnPipe: Boolean = false, val glowing: Boolean = true
)

data class PopCoin(var x: Float, var y: Float, var vy: Float = -340f, var life: Float = 0.55f)
