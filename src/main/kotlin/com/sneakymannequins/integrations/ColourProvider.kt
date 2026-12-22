package com.sneakymannequins.integrations

import com.sneakymannequins.model.ColorPalette
import org.bukkit.entity.Player

/**
 * An outside supplier of colour palettes (SneakyColours), added to the palettes in `config.yml`.
 * Nothing here names a SneakyColours type, so this interface loads without the plugin; see [SneakyColoursProvider].
 */
interface ColourProvider {
    /** Every palette the supplier has. */
    fun palettes(): List<ColorPalette>

    /** Whether [player] has the supplier's palette [paletteId] unlocked. */
    fun hasUnlocked(player: Player, paletteId: String): Boolean
}
