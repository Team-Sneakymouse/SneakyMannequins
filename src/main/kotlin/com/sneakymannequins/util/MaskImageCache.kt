package com.sneakymannequins.util

import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.FileTime
import javax.imageio.ImageIO

/**
 * The most recently used mask images, decoded. A file that was written again since is
 * read again, so remasking needs no extra step. The images are shared: never draw on them.
 */
object MaskImageCache {
    private const val MAX_IMAGES = 512

    private class Entry(val modified: FileTime, val size: Long, val image: BufferedImage)

    private val images =
            object : LinkedHashMap<Path, Entry>(64, 0.75f, true) {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Path, Entry>) =
                        size > MAX_IMAGES
            }

    /** The mask at [path], or null when it is missing or unreadable. */
    fun get(path: Path): BufferedImage? {
        return try {
            val file = Files.readAttributes(path, BasicFileAttributes::class.java)
            val modified = file.lastModifiedTime()
            val size = file.size()
            synchronized(images) { images[path] }
                    ?.takeIf { it.modified == modified && it.size == size }
                    ?.let { return it.image }
            val image = ImageIO.read(path.toFile()) ?: return null
            synchronized(images) { images[path] = Entry(modified, size, image) }
            image
        } catch (_: Exception) {
            null
        }
    }
}
