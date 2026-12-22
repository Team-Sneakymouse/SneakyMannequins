package com.sneakymannequins.model

/**
 * Which palettes a layer option offers a player, in order.
 *
 * Mannequins owns the order and the free-per-layer lists (the definitions file's `palettes-first`, `palettes`,
 * `palettes-last`); SneakyColours owns the colours and who has which palette unlocked.
 *
 * - Each of the three lists comes from the option, else the layer, else the defaults; the result is
 *   first + middle + last, each id once (its first offered place).
 * - A ref without a permission is free on that layer. A ref with one is offered when the player has the palette
 *   unlocked in SneakyColours ([hasUnlocked]); the permission text written in the definitions file isn't checked.
 * - [DEFAULT] (the layer artwork's own colours) is always known. Any other id SneakyColours doesn't know is skipped.
 */
object PaletteResolution {
    /** The layer artwork's own colours: not a SneakyColours palette. */
    const val DEFAULT = "default"

    /**
     * The palette ids offered, in order. [isKnown] says whether SneakyColours has a palette id. [hasUnlocked] says
     * whether the player has it unlocked; null when there is no player (bootstrap, randomise), which offers every
     * locked ref.
     */
    fun resolve(
            defaults: PaletteSpec,
            layer: PaletteSpec,
            option: PaletteSpec,
            isKnown: (String) -> Boolean,
            hasUnlocked: ((String) -> Boolean)?
    ): List<String> {
        val first = option.first ?: layer.first ?: defaults.first ?: emptyList()
        val middle = option.palettes ?: layer.palettes ?: defaults.palettes ?: emptyList()
        val last = option.last ?: layer.last ?: defaults.last ?: emptyList()

        val seen = mutableSetOf<String>()
        return (first + middle + last)
                .filter { ref ->
                    val offered =
                            isKnownId(ref.id, isKnown) &&
                                    (ref.permission == null || hasUnlocked?.invoke(ref.id) ?: true)
                    offered && seen.add(ref.id)
                }
                .map { it.id }
    }

    /** The ids in [spec] that are neither [DEFAULT] nor known to SneakyColours, in order, each once. */
    fun unknownIds(spec: PaletteSpec, isKnown: (String) -> Boolean): List<String> =
            listOfNotNull(spec.first, spec.palettes, spec.last)
                    .flatten()
                    .map { it.id }
                    .filterNot { isKnownId(it, isKnown) }
                    .distinct()

    private fun isKnownId(id: String, isKnown: (String) -> Boolean) = id == DEFAULT || isKnown(id)
}
