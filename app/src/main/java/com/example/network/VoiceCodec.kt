package com.example.network

import kotlin.math.sqrt

/**
 * Lightweight 16kHz Mono IMA-ADPCM 4:1 voice codec with RMS voice activity detection
 * and multi-speaker PCM frame mixing.
 */
object VoiceCodec {
    const val SAMPLE_RATE_HZ = 16_000
    const val FRAME_SAMPLES = 320 // 20 ms at 16 kHz
    const val VAD_SPEAKING_THRESHOLD = 0.022f

    private val INDEX_TABLE = intArrayOf(
        -1, -1, -1, -1, 2, 4, 6, 8,
        -1, -1, -1, -1, 2, 4, 6, 8
    )

    private val STEP_TABLE = intArrayOf(
        7, 8, 9, 10, 11, 12, 13, 14, 16, 17,
        19, 21, 23, 25, 28, 31, 34, 37, 41, 45,
        50, 55, 60, 66, 73, 80, 88, 97, 107, 118,
        130, 143, 157, 173, 190, 209, 230, 253, 279, 307,
        337, 371, 408, 449, 494, 544, 598, 658, 724, 796,
        876, 963, 1060, 1166, 1282, 1411, 1552, 1707, 1878, 2066,
        2272, 2499, 2749, 3024, 3327, 3660, 4026, 4428, 4871, 5358,
        5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487, 12635, 13899,
        15289, 16818, 18500, 20350, 22385, 24623, 27086, 29794, 32767
    )

    fun computeNormalizedRms(samples: ShortArray, count: Int = samples.size): Float {
        if (count <= 0) return 0f
        var sumSq = 0.0
        for (i in 0 until count) {
            val normalized = samples[i] / 32768.0
            sumSq += normalized * normalized
        }
        return sqrt(sumSq / count).toFloat().coerceIn(0f, 1f)
    }

    /**
     * Encodes [count] 16-bit PCM samples into IMA-ADPCM bytes:
     * [predictorLo, predictorHi, stepIndex, reserved(0), packedNibbles...]
     */
    fun encodeImaAdpcm(samples: ShortArray, count: Int = samples.size): ByteArray {
        if (count <= 0) return ByteArray(0)
        val firstSample = samples[0].toInt()
        var predictor = firstSample
        var stepIndex = 0
        val nibbleCount = count - 1
        val out = ByteArray(4 + (nibbleCount + 1) / 2)
        out[0] = (predictor and 0xFF).toByte()
        out[1] = ((predictor ushr 8) and 0xFF).toByte()
        out[2] = stepIndex.toByte()
        out[3] = (count and 0xFF).toByte()

        var outPos = 4
        var highNibble = false
        var currentByte = 0

        for (i in 1 until count) {
            val sample = samples[i].toInt()
            val step = STEP_TABLE[stepIndex]
            var diff = sample - predictor
            var nibble = 0
            if (diff < 0) {
                nibble = 8
                diff = -diff
            }
            var delta = step shr 3
            if (diff >= step) {
                nibble = nibble or 4
                diff -= step
                delta += step
            }
            val halfStep = step shr 1
            if (diff >= halfStep) {
                nibble = nibble or 2
                diff -= halfStep
                delta += halfStep
            }
            val quarterStep = step shr 2
            if (diff >= quarterStep) {
                nibble = nibble or 1
                delta += quarterStep
            }

            predictor = if ((nibble and 8) != 0) predictor - delta else predictor + delta
            predictor = predictor.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            stepIndex = (stepIndex + INDEX_TABLE[nibble]).coerceIn(0, STEP_TABLE.lastIndex)

            if (!highNibble) {
                currentByte = nibble and 0x0F
                highNibble = true
            } else {
                currentByte = currentByte or ((nibble and 0x0F) shl 4)
                out[outPos++] = currentByte.toByte()
                highNibble = false
            }
        }
        if (highNibble) {
            out[outPos] = currentByte.toByte()
        }
        return out
    }

    fun decodeImaAdpcm(encoded: ByteArray, sampleCount: Int = FRAME_SAMPLES): ShortArray {
        if (encoded.size < 4 || sampleCount <= 0) return ShortArray(0)
        var predictor = ((encoded[1].toInt() shl 8) or (encoded[0].toInt() and 0xFF)).toShort().toInt()
        var stepIndex = (encoded[2].toInt() and 0xFF).coerceIn(0, STEP_TABLE.lastIndex)
        val availableSamples = minOf(sampleCount, 1 + (encoded.size - 4) * 2)
        val out = ShortArray(availableSamples)
        out[0] = predictor.toShort()

        var byteIdx = 4
        var highNibble = false
        for (i in 1 until availableSamples) {
            val rawByte = encoded[byteIdx].toInt() and 0xFF
            val nibble = if (!highNibble) {
                highNibble = true
                rawByte and 0x0F
            } else {
                highNibble = false
                byteIdx++
                (rawByte ushr 4) and 0x0F
            }

            val step = STEP_TABLE[stepIndex]
            var delta = step shr 3
            if ((nibble and 4) != 0) delta += step
            if ((nibble and 2) != 0) delta += step shr 1
            if ((nibble and 1) != 0) delta += step shr 2

            predictor = if ((nibble and 8) != 0) predictor - delta else predictor + delta
            predictor = predictor.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            stepIndex = (stepIndex + INDEX_TABLE[nibble]).coerceIn(0, STEP_TABLE.lastIndex)
            out[i] = predictor.toShort()
        }
        return out
    }

    fun mixFrames(frames: List<ShortArray>, length: Int = FRAME_SAMPLES): ShortArray {
        val mixed = ShortArray(length)
        if (frames.isEmpty()) return mixed
        for (i in 0 until length) {
            var sum = 0
            for (frame in frames) {
                if (i < frame.size) sum += frame[i].toInt()
            }
            mixed[i] = sum.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return mixed
    }
}
