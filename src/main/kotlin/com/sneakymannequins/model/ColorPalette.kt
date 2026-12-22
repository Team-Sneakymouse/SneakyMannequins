package com.sneakymannequins.model

import java.awt.Color

/** One palette colour. [name] is the palette's own key (`hot_pink`); the HUD and `{color}` show it pretty-printed. */
data class NamedColor(val name: String, val color: Color)

/** A colour palette as Mannequins uses it, from `config.yml` or from SneakyColours. */
data class ColorPalette(
    val id: String,
    val colors: List<NamedColor>
)
