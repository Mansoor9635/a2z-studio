package com.a2z.studio.engine

import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build
import com.a2z.studio.model.CodecCapabilities
import com.arthenica.ffmpegkit.FFmpegKitConfig

/**
 * Queries real device MediaCodec encoders and verifies LGPL FFmpeg native availability.
 * No hardcoded or fake codec claims.
 */
object CapabilityRegistry {
    @Volatile
    private var cached: CodecCapabilities? = null

    /** Returns cached capabilities without triggering native FFmpeg library load on the main thread. */
    fun cachedOrNull(): CodecCapabilities? = cached

    fun inspect(): CodecCapabilities {
        cached?.let { return it }
        val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        var hwH264 = false
        var hwHevc = false
        var hwVp9 = false
        var hwAac = false
        var swOpus = false
        val details = mutableListOf<String>()

        for (info in codecList.codecInfos) {
            if (!info.isEncoder) continue
            val isHw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                info.isHardwareAccelerated
            } else {
                !info.name.startsWith("OMX.google.", ignoreCase = true) &&
                    !info.name.startsWith("c2.android.", ignoreCase = true)
            }
            for (type in info.supportedTypes) {
                when {
                    type.equals(MediaFormat.MIMETYPE_VIDEO_AVC, true) && isHw -> {
                        hwH264 = true; details.add("HW H.264: ${info.name}")
                    }
                    type.equals(MediaFormat.MIMETYPE_VIDEO_HEVC, true) && isHw -> {
                        hwHevc = true; details.add("HW HEVC: ${info.name}")
                    }
                    type.equals(MediaFormat.MIMETYPE_VIDEO_VP9, true) && isHw -> {
                        hwVp9 = true; details.add("HW VP9: ${info.name}")
                    }
                    type.equals(MediaFormat.MIMETYPE_AUDIO_AAC, true) && isHw -> {
                        hwAac = true; details.add("HW AAC: ${info.name}")
                    }
                    type.equals(MediaFormat.MIMETYPE_AUDIO_OPUS, true) -> {
                        swOpus = true
                    }
                }
            }
        }

        val (ffmpegOk, ffmpegText) = runCatching {
            val ver = FFmpegKitConfig.getFFmpegVersion()
            if (ver.isNullOrBlank()) false to "FFmpeg native library unavailable"
            else true to "FFmpeg $ver (LGPL)"
        }.getOrElse { err ->
            false to "FFmpeg unavailable: ${err.message ?: err.javaClass.simpleName}"
        }

        return CodecCapabilities(
            hasHwH264 = hwH264,
            hasHwHevc = hwHevc,
            hasHwVp9 = hwVp9,
            hasHwAac = hwAac,
            hasSwOpus = swOpus,
            ffmpegAvailable = ffmpegOk,
            ffmpegSummary = ffmpegText,
            encoderDetails = details.distinct().take(12)
        ).also { cached = it }
    }
}
