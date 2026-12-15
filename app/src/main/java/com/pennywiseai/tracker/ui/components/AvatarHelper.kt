package com.pennywiseai.tracker.ui.components

/** Profile pictures are initials on a quiet colour, or the user's own photo. */
object AvatarHelper {
    /** No illustrated avatars: kept empty so the pickers built on it show none. */
    val avatarDrawables: List<Int> = emptyList()

    /** The colours behind initials; onboarding and Edit profile offer the same set. */
    val backgroundColors = listOf(
        0xFF14532D.toInt(), // Ledger green
        0xFF3F3F46.toInt(), // Graphite
        0xFF475569.toInt(), // Slate
        0xFF78716C.toInt(), // Stone
    )

    /** Old "avatar://INDEX" picks no longer resolve: they show initials. */
    @Suppress("UNUSED_PARAMETER")
    fun resolveAvatarDrawable(uri: String): Int? = null
}
