package de.basecore.klangkiste2.core

import java.io.DataInputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal object TafReader {
    private const val BLOCK = 4096

    /** Extracts Ogg/Opus without re-encoding and returns chapter starts in milliseconds. */
    fun extract(source: InputStream, target: OutputStream): List<Long> {
        val input = DataInputStream(source)
        val length = input.readInt()
        require(length in 1..BLOCK - 4) { "Ungültiger TAF-Header" }
        val header = ByteArray(BLOCK - 4).also { input.readFully(it) }
        val blocks = chapterBlocks(header.copyOf(length))
        val remaining = blocks.toMutableSet()
        val chapters = sortedSetOf(0L)
        var offset = BLOCK.toLong()
        var granule = 0L
        var preSkip = 0
        var first = true
        var ended = false
        val page = ByteArray(27)
        while (true) {
            val next = input.read()
            if (next == -1) break
            require(!ended) { "Unerwartete Daten nach dem Ogg-Ende" }
            page[0] = next.toByte()
            input.readFully(page, 1, 26)
            require(page.copyOfRange(0, 4).contentEquals("OggS".encodeToByteArray()) && page[4] == 0.toByte()) { "Ungültige Ogg-Seite" }
            val segments = ByteArray(page[26].toInt() and 255).also { input.readFully(it) }
            val data = ByteArray(segments.sumOf { it.toInt() and 255 }).also { input.readFully(it) }
            if (first) {
                require(data.size >= 19 && data.copyOfRange(0, 8).contentEquals("OpusHead".encodeToByteArray())) { "TAF enthält keinen Opus-Strom" }
                preSkip = (data[10].toInt() and 255) or ((data[11].toInt() and 255) shl 8)
                first = false
            }
            if (offset % BLOCK == 0L && remaining.remove(offset / BLOCK)) {
                chapters += (granule - preSkip).coerceAtLeast(0L) / 48
            }
            val position = ByteBuffer.wrap(page, 6, 8).order(ByteOrder.LITTLE_ENDIAN).long
            if (position >= 0) granule = position
            target.write(page)
            target.write(segments)
            target.write(data)
            offset += page.size + segments.size + data.size
            ended = page[5].toInt() and 4 != 0
        }
        require(!first && ended && granule > preSkip && remaining.isEmpty()) { "TAF ist unvollständig oder enthält ungültige Kapitelmarken" }
        return chapters.toList()
    }

    private fun chapterBlocks(header: ByteArray): Set<Long> {
        var cursor = 0
        fun varint(limit: Int): Long {
            var value = 0L
            for (shift in 0..63 step 7) {
                require(cursor < limit) { "Abgeschnittener TAF-Header" }
                val byte = header[cursor++].toInt() and 255
                require(shift != 63 || byte <= 1) { "Ungültiger TAF-Header" }
                value = value or ((byte and 127).toLong() shl shift)
                if (byte < 128) return value
            }
            error("Ungültiger TAF-Header")
        }
        fun advance(size: Long): Int {
            require(size in 0L..(header.size - cursor).toLong()) { "Ungültige TAF-Feldlänge" }
            return cursor + size.toInt()
        }
        val blocks = mutableSetOf<Long>()
        while (cursor < header.size) {
            val tag = varint(header.size)
            require(tag > 0)
            val chapter = tag ushr 3 == 4L
            when ((tag and 7).toInt()) {
                0 -> { val value = varint(header.size); if (chapter) blocks += value }
                1 -> cursor = advance(8)
                2 -> {
                    val end = advance(varint(header.size))
                    if (chapter) while (cursor < end) blocks += varint(end)
                    else cursor = end
                }
                5 -> cursor = advance(4)
                else -> error("Unbekannter TAF-Feldtyp")
            }
        }
        // Zero is an implicit start marker, not an Ogg page in the header.
        blocks.remove(0L)
        require(blocks.all { it in 1L..0xffff_ffffL }) { "Ungültiger TAF-Kapitelblock" }
        return blocks
    }
}
