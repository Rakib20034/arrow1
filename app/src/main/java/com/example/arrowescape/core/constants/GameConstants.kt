package com.example.arrowescape.core.constants

object GameConstants {
    const val DEFAULT_MAX_HEARTS = 3
    const val CHALLENGE_MAX_HEARTS = 2
    const val LEVEL_POWERUP_CHARGES = 100
    const val INITIAL_FREE_HINTS = 100
    const val INITIAL_AUTO_CLEARS = 100
    const val INITIAL_XRAYS = 100
    const val INITIAL_HEART_REFILLS = 100
    const val DAILY_COMPLETION_BONUS_HINTS = 1
    const val CAMPAIGN_BONUS_HINT_INTERVAL = 5
    const val CAMPAIGN_BONUS_HEART_INTERVAL = 10
    const val DAILY_BONUS_HEART_STREAK_INTERVAL = 3

    const val TOTAL_CAMPAIGN_LEVELS = 200
    const val HANDCRAFTED_LEVEL_COUNT = 12

    const val ANIM_EXTRACTION_DURATION_MS = 380L
    const val ANIM_MISTAKE_DURATION_MS = 340L
    const val ANIM_HEART_LOSS_DURATION_MS = 450L
    const val ANIM_HINT_PULSE_DURATION_MS = 1800L
    const val ANIM_XRAY_DURATION_MS = 5000L
    const val SUPER_SOLVE_STEP_DELAY_MS = 45L

    const val MIN_BOARD_ZOOM = 0.85f
    const val MAX_BOARD_ZOOM = 4.5f

    private val SUPER_POWERUP_PASSWORDS = setOf("Chane", "chane")

    fun isSuperPowerUpPasswordValid(input: String): Boolean {
        return input.trim() in SUPER_POWERUP_PASSWORDS
    }
}
