package com.sneakymannequins.util

import com.sun.net.httpserver.HttpServer
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import javax.imageio.ImageIO
import kotlin.test.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class ImageFilesTest {
    @TempDir lateinit var root: Path

    private fun png(width: Int, height: Int = width): ByteArray =
        ByteArrayOutputStream().also {
            ImageIO.write(BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB), "png", it)
        }.toByteArray()

    @Test fun `mask is decoded once until its file changes`() {
        val file = root.resolve("hat_mask_1.png")
        assertNull(MaskImageCache.get(file))
        Files.write(file, png(64))
        val first = assertNotNull(MaskImageCache.get(file))
        assertSame(first, MaskImageCache.get(file))
        Files.write(file, png(32))
        Files.setLastModifiedTime(file, FileTime.fromMillis(System.currentTimeMillis() + 5000))
        assertEquals(32, MaskImageCache.get(file)!!.width)
        Files.delete(file)
        assertNull(MaskImageCache.get(file))
    }

    @Test fun `downloads follow redirects and refuse oversized pictures`() {
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        fun serve(path: String, body: ByteArray) = server.createContext(path) {
            it.sendResponseHeaders(200, body.size.toLong())
            it.responseBody.use { out -> out.write(body) }
        }
        serve("/skin.png", png(64))
        serve("/huge.png", png(4000, 10))
        server.createContext("/moved") {
            it.responseHeaders.add("Location", "/skin.png?name=my skin")
            it.sendResponseHeaders(302, -1)
            it.close()
        }
        server.start()
        try {
            fun url(path: String) = URI("http://127.0.0.1:${server.address.port}$path").toURL()
            assertEquals(64, ImageDownload.read(url("/skin.png")).width)
            assertEquals(64, ImageDownload.read(url("/moved")).width)
            assertFailsWith<IOException> { ImageDownload.read(url("/huge.png")) }
            assertFailsWith<IOException> { ImageDownload.read(url("/skin.png"), publicOnly = true) }
        } finally {
            server.stop(0)
        }
        assertFailsWith<IOException> { ImageDownload.read(root.toUri().toURL(), publicOnly = true) }
    }

    @Test fun `only public addresses count as public`() {
        for (ip in listOf("127.0.0.1", "10.0.0.5", "172.18.0.1", "192.168.1.1", "169.254.1.1", "0.0.0.0",
            "100.64.0.1", "::1", "fd00::1", "fe80::1")) assertFalse(ImageDownload.isPublic(InetAddress.getByName(ip)), ip)
        for (ip in listOf("1.1.1.1", "2606:4700:4700::1111")) assertTrue(ImageDownload.isPublic(InetAddress.getByName(ip)), ip)
    }
}
