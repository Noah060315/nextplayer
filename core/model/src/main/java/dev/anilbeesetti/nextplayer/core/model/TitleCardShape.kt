package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class TitleCardShape {
    ROUNDED,
    SQUIRCLE,
    ARCH,
    CUT_CORNER,
    SHARP,
}
