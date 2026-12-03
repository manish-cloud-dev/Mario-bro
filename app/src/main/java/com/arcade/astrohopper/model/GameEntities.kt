package com.arcade.astrohopper.model

enum class ScreenState {
    START_MENU,
    PLAYING,
    PAUSED,
    STAGE_CLEAR,
    GAME_OVER,
    VICTORY_ALL
}

enum class PowerState {
    SMALL,
    SUPER,
    FIRE
}

enum class EnemyKind {
    WALKER_BOT,
    SHELL_TROOPER
}

data class Player(
    var x: Float = 96f,
    var y: Float = 300f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var facingRight: Boolean = true,
    var onGround: Boolean = false,
    var coyoteTimer: Float = 0f,
    var powerState: PowerState = PowerState.SMALL,
    var invulnTimer: Float = 0f,
    var animTimer: Float = 0f
) {
    val width: Float get() = 34f
    val height: Float get() = if (powerState == PowerState.SMALL) 42f else 68f
}

data class Enemy(
    val kind: EnemyKind,
    var x: Float,
    var y: Float,
    var vx: Float = -75f,
    var vy: Float = 0f,
    var alive: Boolean = true,
    var isShell: Boolean = false,
    var shellSliding: Boolean = false
) {
    val width: Float get() = 36f
    val height: Float get() = if (kind == EnemyKind.SHELL_TROOPER && !isShell) 48f else 34f
}

enum class PowerUpKind {
    MUSHROOM,
    FIRE_FLOWER
}

data class PowerUpItem(
    val kind: PowerUpKind,
    var x: Float,
    var y: Float,
    var vx: Float = 85f,
    var vy: Float = 0f,
    var active: Boolean = true
)

data class Fireball(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float = 180f,
    var active: Boolean = true
)

data class MovingPlatform(
    val minX: Float,
    val maxX: Float,
    var x: Float,
    val y: Float,
    val width: Float = 128f,
    val height: Float = 22f,
    var vx: Float = 95f
)

data class PopCoin(
    var x: Float,
    var y: Float,
    var vy: Float = -360f,
    var life: Float = 0.55f
)
