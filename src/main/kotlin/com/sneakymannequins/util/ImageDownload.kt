package com.sneakymannequins.util

import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URL
import javax.imageio.ImageIO

/** Fetches skin and part images with limits on time, file size and picture size. */
object ImageDownload {
    private const val TIMEOUT_MS = 10_000
    private const val MAX_BYTES = 4 * 1024 * 1024
    private const val MAX_SIDE = 2048
    private const val MAX_REDIRECTS = 5

    /** [publicOnly] is for addresses typed by players: web addresses on the public internet only. */
    fun read(url: URL, publicOnly: Boolean = false): BufferedImage = decode(fetch(url, publicOnly))

    private fun fetch(start: URL, publicOnly: Boolean): ByteArray {
        var url = start
        repeat(MAX_REDIRECTS + 1) {
            if (publicOnly) requirePublic(url)
            val connection = url.openConnection()
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            if (connection !is HttpURLConnection) {
                return connection.getInputStream().use(::readLimited)
            }
            // Followed by hand, so that every hop is checked.
            connection.instanceFollowRedirects = false
            try {
                val location = connection.getHeaderField("Location")
                if (connection.responseCode !in 300..399 || location == null) {
                    return connection.inputStream.use(::readLimited)
                }
                val next = URL(url, location) // Tolerates spaces, as the built-in redirects do.
                if (!isWeb(next)) throw IOException("Unsupported redirect")
                url = next
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("Too many redirects")
    }

    private fun readLimited(input: java.io.InputStream): ByteArray {
        val deadline = System.nanoTime() + 3 * TIMEOUT_MS * 1_000_000L
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) return out.toByteArray()
            out.write(buffer, 0, n)
            if (out.size() > MAX_BYTES) throw IOException("Image file is too large")
            if (System.nanoTime() > deadline) throw IOException("Download took too long")
        }
    }

    private fun decode(bytes: ByteArray): BufferedImage {
        ImageIO.createImageInputStream(ByteArrayInputStream(bytes)).use { input ->
            val reader =
                    ImageIO.getImageReaders(input).asSequence().firstOrNull()
                            ?: throw IOException("Not an image")
            try {
                reader.input = input
                if (reader.getWidth(0) > MAX_SIDE || reader.getHeight(0) > MAX_SIDE) {
                    throw IOException("Image is too large")
                }
                return reader.read(0)
            } finally {
                reader.dispose()
            }
        }
    }

    private fun isWeb(url: URL) = url.protocol.lowercase() in setOf("http", "https")

    private fun requirePublic(url: URL) {
        if (!isWeb(url) || InetAddress.getAllByName(url.host).any { !isPublic(it) }) {
            throw IOException("Address not allowed")
        }
    }

    internal fun isPublic(address: InetAddress): Boolean {
        if (address.isLoopbackAddress ||
                        address.isAnyLocalAddress ||
                        address.isLinkLocalAddress ||
                        address.isSiteLocalAddress ||
                        address.isMulticastAddress
        ) {
            return false
        }
        val b = address.address.map { it.toInt() and 0xFF }
        return if (address is Inet6Address) {
            b[0] and 0xFE != 0xFC // unique local
        } else {
            b[0] != 0 && b[0] < 240 && !(b[0] == 100 && b[1] in 64..127) // carrier/overlay networks
        }
    }
}
