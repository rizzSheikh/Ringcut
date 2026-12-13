package com.droid.ringcut.feature.editor.repository

import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

/** 16-bit mono 44.1 kHz sine. */
fun wav(dir: File, seconds: Double): File {
    val rate = 44_100
    val samples = (seconds * rate).toInt()
    val data = ByteBuffer.allocate(44 + samples * 2).order(ByteOrder.LITTLE_ENDIAN)
    data.put("RIFF".toByteArray()).putInt(36 + samples * 2).put("WAVEfmt ".toByteArray())
    data.putInt(16).putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
    data.put("data".toByteArray()).putInt(samples * 2)
    repeat(samples) { data.putShort((sin(2 * PI * 440 * it / rate) * 0.8 * Short.MAX_VALUE).toInt().toShort()) }
    return File.createTempFile("tone", ".wav", dir).apply { writeBytes(data.array()) }
}

/** The files in androidTest/assets/audio, copied to [dir]. */
fun assetSongs(dir: File): List<File> {
    val assets = InstrumentationRegistry.getInstrumentation().context.assets
    return assets.list("audio")!!.map { name ->
        File(dir, name).apply { outputStream().use { out -> assets.open("audio/$name").use { it.copyTo(out) } } }
    }
}
