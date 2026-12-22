package com.sneakymannequins.model

/** Where a palette's colours came from. */
enum class PaletteSource {
    /** `layers.palettes` in `config.yml`. */
    CONFIG,

    /** SneakyColours, when it is installed and enabled. */
    SNEAKY_COLOURS
}

/**
 * Which palettes a layer option offers a player, in order.
 *
 * Palettes come from two sources, merged by [merge]: `layers.palettes` in `config.yml`, and SneakyColours when it is
 * enabled. When both define an id, SneakyColours wins. Mannequins owns the order and the free-per-layer lists (the
 * definitions file's `palettes-first`, `palettes`, `palettes-last`).
 *
 * - Each of the three lists comes from the option, else the layer, else the defaults; the result is
 *   first + middle + last, each id once (its first offered place).
 * - A ref without a permission is free on that layer. A ref with one is offered by [isUnlocked]: for a SneakyColours
 *   palette when the player has it unlocked there (the permission written in the definitions file isn't checked), for
 *   a config palette when the player has the ref's own permission.
 * - [DEFAULT] (the layer artwork's own colours) is always known. Any other unknown id is skipped.
 */
object PaletteResolution {
    /** The layer artwork's own colours: not a palette from either source. */
    const val DEFAULT = "default"

    /** The merged palettes, where each came from, and the ids both sources defined (SneakyColours' copy was kept). */
    data class Merged(
            val palettes: Map<String, ColorPalette>,
            val sources: Map<String, PaletteSource>,
            val duplicates: List<String>
    )

    /** [config] palettes plus [colours] palettes; on a shared id the [colours] palette wins. */
    fun merge(config: List<ColorPalette>, colours: List<ColorPalette>): Merged {
        val palettes = LinkedHashMap<String, ColorPalette>()
        val sources = HashMap<String, PaletteSource>()
        config.forEach {
            palettes[it.id] = it
            sources[it.id] = PaletteSource.CONFIG
        }
        val duplicates = colours.map { it.id }.filter { sources[it] == PaletteSource.CONFIG }.distinct()
        colours.forEach {
            palettes[it.id] = it
            sources[it.id] = PaletteSource.SNEAKY_COLOURS
        }
        return Merged(palettes, sources, duplicates)
    }

    /**
     * Whether the player is offered a locked [ref]. [sourceOf] says where the palette with an id came from (null when
     * unknown), [coloursUnlocked] whether the player has a SneakyColours palette unlocked, [hasPermission] whether the
     * player has a permission string.
     */
    fun isUnlocked(
            ref: PaletteRef,
            sourceOf: (String) -> PaletteSource?,
            coloursUnlocked: (String) -> Boolean,
            hasPermission: (String) -> Boolean
    ): Boolean =
            when (sourceOf(ref.id)) {
                PaletteSource.SNEAKY_COLOURS -> coloursUnlocked(ref.id)
                PaletteSource.CONFIG -> ref.permission == null || hasPermission(ref.permission)
                // `default` belongs to neither source, so its own permission decides.
                null -> ref.id == DEFAULT && (ref.permission == null || hasPermission(ref.permission))
            }

    /**
     * The palette ids offered, in order. [isKnown] says whether an id is a palette. [isUnlocked] says whether the
     * player is offered a locked ref; null when there is no player (bootstrap, randomise), which offers every locked ref.
     */
    fun resolve(
            defaults: PaletteSpec,
            layer: PaletteSpec,
            option: PaletteSpec,
            isKnown: (String) -> Boolean,
            isUnlocked: ((PaletteRef) -> Boolean)?
    ): List<String> {
        val first = option.first ?: layer.first ?: defaults.first ?: emptyList()
        val middle = option.palettes ?: layer.palettes ?: defaults.palettes ?: emptyList()
        val last = option.last ?: layer.last ?: defaults.last ?: emptyList()

        val seen = mutableSetOf<String>()
        return (first + middle + last)
                .filter { ref ->
                    val offered =
                            isKnownId(ref.id, isKnown) &&
                                    (ref.permission == null || isUnlocked?.invoke(ref) ?: true)
                    offered && seen.add(ref.id)
                }
                .map { it.id }
    }

    /** The ids in [spec] that are neither [DEFAULT] nor known palettes, in order, each once. */
    fun unknownIds(spec: PaletteSpec, isKnown: (String) -> Boolean): List<String> =
            listOfNotNull(spec.first, spec.palettes, spec.last)
                    .flatten()
                    .map { it.id }
                    .filterNot { isKnownId(it, isKnown) }
                    .distinct()

    private fun isKnownId(id: String, isKnown: (String) -> Boolean) = id == DEFAULT || isKnown(id)
}
