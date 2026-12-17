package com.medtech.quietloop.audio

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.random.Random

object SyntheticNoiseGenerator {

    private const val SAMPLE_RATE = 44100
    private const val DURATION_SECONDS = 6
    private const val NUM_SAMPLES = SAMPLE_RATE * DURATION_SECONDS

    fun getOrCreateNoiseWav(context: Context, soundId: String): File {
        val dir = File(context.cacheDir, "synthetic_audio").apply { mkdirs() }
        val file = File(dir, "$soundId.wav")
        if (file.exists() && file.length() > 44) return file

        val samples = when (soundId) {
            "white_noise" -> generateWhiteNoise()
            "pink_noise" -> generatePinkNoise()
            "brown_noise" -> generateBrownNoise()
            else -> generatePinkNoise()
        }

        writeWavFile(file, samples)
        return file
    }

    private fun generateWhiteNoise(): ShortArray {
        val out = ShortArray(NUM_SAMPLES)
        for (i in 0 until NUM_SAMPLES) {
            out[i] = ((Random.nextFloat() * 2f - 1f) * 0.35f * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun generatePinkNoise(): ShortArray {
        val out = ShortArray(NUM_SAMPLES)
        var b0 = 0.0
        var b1 = 0.0
        var b2 = 0.0
        var b3 = 0.0
        var b4 = 0.0
        var b5 = 0.0
        var b6 = 0.0
        for (i in 0 until NUM_SAMPLES) {
            val white = Random.nextDouble() * 2.0 - 1.0
            b0 = 0.99886 * b0 + white * 0.0555179
            b1 = 0.99332 * b1 + white * 0.0750759
            b2 = 0.96900 * b2 + white * 0.1538520
            b3 = 0.86650 * b3 + white * 0.3104856
            b4 = 0.55000 * b4 + white * 0.5329522
            b5 = -0.7616 * b5 - white * 0.0168980
            val pink = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362) * 0.08
            b6 = white * 0.115926
            out[i] = (pink.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun generateBrownNoise(): ShortArray {
        val out = ShortArray(NUM_SAMPLES)
        var lastOut = 0.0
        for (i in 0 until NUM_SAMPLES) {
            val white = Random.nextDouble() * 2.0 - 1.0
            lastOut = (lastOut + 0.02 * white) / 1.02
            val brown = (lastOut * 2.6).coerceIn(-1.0, 1.0)
            out[i] = (brown * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun writeWavFile(file: File, samples: ShortArray) {
        val dataSize = samples.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataSize)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16) // PCM chunk size
            putShort(1) // AudioFormat = PCM
            putShort(1) // Mono
            putInt(SAMPLE_RATE)
            putInt(SAMPLE_RATE * 2)
            putShort(2) // BlockAlign
            putShort(16) // BitsPerSample
            put("data".toByteArray())
            putInt(dataSize)
        }

        val pcmBuffer = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        samples.forEach { pcmBuffer.putShort(it) }

        FileOutputStream(file).use { fos ->
            fos.write(header.array())
            fos.write(pcmBuffer.array())
        }
    }
}
