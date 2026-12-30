package com.sneakymannequins.nms.v26_4

import com.sneakymannequins.SneakyMannequins
import com.sneakymannequins.nms.v26_2.VolatileHandler262

/** 26.4 kept everything the 26.2 handler uses: the text display's data, and the spawn, entity data and remove packets. */
class VolatileHandler264(plugin: SneakyMannequins) : VolatileHandler262(plugin) {
    override val targetMinecraftVersion: String = "26.4"
}
