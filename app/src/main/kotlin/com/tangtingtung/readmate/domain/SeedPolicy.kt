package com.tangtingtung.readmate.domain

/**
 * The Room database lifecycle events that are relevant to the Default Seed.
 *
 * Requirements: 21.4, 21.5, 21.7
 */
enum class DbLifecycleEvent {
    CREATE,
    UPGRADE_FROM_V1,
    OPEN,
}

/**
 * Decides whether the Default Seed runs for a database lifecycle event.
 *
 * The seed runs exactly once per database lifetime, by construction: on the
 * `CREATE` callback for fresh installs and on the `MIGRATION_1_2` upgrade for
 * version 1.0 installs. No event that can repeat (`OPEN`) ever seeds, so a
 * deleted Default Category is never recreated (Requirement 21.7, 21.8).
 *
 * Requirements: 21.4, 21.5, 21.7
 */
object SeedPolicy {

    /** True only for [DbLifecycleEvent.CREATE] and [DbLifecycleEvent.UPGRADE_FROM_V1]. */
    fun seedsOn(event: DbLifecycleEvent): Boolean = when (event) {
        DbLifecycleEvent.CREATE -> true
        DbLifecycleEvent.UPGRADE_FROM_V1 -> true
        DbLifecycleEvent.OPEN -> false
    }
}
