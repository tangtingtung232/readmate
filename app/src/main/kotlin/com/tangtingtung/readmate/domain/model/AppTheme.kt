package com.tangtingtung.readmate.domain.model

/**
 * The theme the user has chosen for the app UI.
 *
 * [FOLLOW_SYSTEM] delegates to the system dark-mode setting.
 *
 * Requirements: 6.1, 6.2
 */
enum class AppTheme {
    LIGHT,
    DARK,
    FOLLOW_SYSTEM,
}
