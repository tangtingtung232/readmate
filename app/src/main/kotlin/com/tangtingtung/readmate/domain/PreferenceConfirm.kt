package com.tangtingtung.readmate.domain

/**
 * Pure utility for the pending-selection + OK/Cancel confirm pattern used by
 * language and theme preferences.
 *
 * This object has no Android dependencies so it can be property-tested on the JVM.
 *
 * Requirements: 5.2, 5.3, 6.2, 6.3
 */
object PreferenceConfirm {

    /**
     * Returns the value that should be committed after the user either confirms
     * or cancels a pending preference selection.
     *
     * - If [confirmed] is `true` and [candidate] is non-null, the [candidate] is applied.
     * - Otherwise, the [previous] value is kept unchanged.
     *
     * @param previous  The currently committed preference value.
     * @param candidate The pending selection, or `null` if none was made.
     * @param confirmed `true` when the user pressed OK, `false` for Cancel.
     * @return The value to store as the new committed preference.
     */
    fun <T> apply(previous: T, candidate: T?, confirmed: Boolean): T =
        if (confirmed && candidate != null) candidate else previous
}
