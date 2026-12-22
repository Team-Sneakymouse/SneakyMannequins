package com.sneakymannequins.model

import com.sneakycolours.api.Palette
import java.awt.Color

/** One palette colour. [name] is the palette's own key (`hot_pink`); the HUD and `{color}` show it pretty-printed. */
data class NamedColor(val name: String, val color: Color)

/** A colour palette as Mannequins uses it. The palettes themselves are SneakyColours'; see [fromSneakyColours]. */
data class ColorPalette(
    val id: String,
    val colors: List<NamedColor>
) {
    companion object {
        /** SneakyColours' [palette], with its colours in their order and under their own names. */
        fun fromSneakyColours(palette: Palette): ColorPalette =
            ColorPalette(palette.id, palette.colours.map { NamedColor(it.name, Color(it.rgb)) })
    }
}
