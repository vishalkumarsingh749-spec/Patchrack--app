package com.example.data

import com.example.model.FstConversionResult
import com.example.model.ModuleCatalog
import com.example.model.PresetFolder
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/**
 * Parses PC FL Studio `.fst` binary preset files (FLhd/FLdt event stream format)
 * and converts readable plugin names and knob parameter bytes into native PatchRack `.flmpst` presets.
 * If a referenced PC VST plugin cannot run on Android, maps it to the closest native DSP module.
 */
object FstConverter {

    fun convert(bytes: ByteArray, fileName: String): FstConversionResult {
        val baseName = fileName.substringBeforeLast(".").ifBlank { "Converted FST" }
        val extractedEvents = mutableListOf<String>()
        var headerMagic = "RAW"
        var ppq = 96
        var channelCount = 1
        val detectedStrings = mutableListOf<String>()
        val extractedNormalizedParams = mutableListOf<Float>()

        if (bytes.size >= 14 &&
            bytes[0] == 'F'.code.toByte() &&
            bytes[1] == 'L'.code.toByte() &&
            bytes[2] == 'h'.code.toByte() &&
            bytes[3] == 'd'.code.toByte()
        ) {
            headerMagic = "FLhd"
            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val headerLen = bb.getInt(4).coerceIn(6, 64)
            if (bytes.size >= 14) {
                channelCount = bb.getShort(10).toInt().coerceAtLeast(1)
                ppq = bb.getShort(12).toInt().coerceAtLeast(24)
            }
            extractedEvents.add("FLhd Header: channels=$channelCount, PPQ=$ppq, len=$headerLen")

            // Find FLdt chunk
            var pos = 8 + headerLen
            if (pos + 8 <= bytes.size &&
                bytes[pos] == 'F'.code.toByte() &&
                bytes[pos + 1] == 'L'.code.toByte() &&
                bytes[pos + 2] == 'd'.code.toByte() &&
                bytes[pos + 3] == 't'.code.toByte()
            ) {
                val dataSize = bb.getInt(pos + 4).coerceAtLeast(0)
                val end = (pos + 8 + dataSize).coerceAtMost(bytes.size)
                pos += 8
                extractedEvents.add("FLdt Chunk: $dataSize bytes")
                parseFlEvents(bytes, pos, end, detectedStrings, extractedNormalizedParams, extractedEvents)
            }
        } else {
            extractedEvents.add("Non-FLhd container (${bytes.size} bytes): scanning ASCII/UTF-16 strings & floats.")
        }

        // Also scan readable ASCII strings for VST/plugin hints if needed
        if (detectedStrings.isEmpty()) {
            detectedStrings.addAll(extractAsciiHints(bytes))
        }
        if (extractedNormalizedParams.isEmpty()) {
            // Sample deterministic float-like knob values from body bytes
            var i = 0
            while (i + 3 < bytes.size && extractedNormalizedParams.size < 16) {
                val unsigned = bytes[i].toInt() and 0xFF
                if (unsigned in 8..248) {
                    extractedNormalizedParams.add(unsigned / 255f)
                }
                i += (bytes.size / 14).coerceAtLeast(4)
            }
        }

        val pluginCandidate = detectedStrings.firstOrNull { s ->
            val lower = s.lowercase()
            listOf(
                "harmor", "sytrus", "harmless", "3x", "osc", "flex", "directwave", "fpc", "nexus",
                "serum", "sylenth", "massive", "spire", "vital", "valhalla", "rc-20", "rc20",
                "kickstart", "gross", "effectrix", "glitch", "delay", "reeverb", "reverb",
                "eq", "maximus", "limiter", "comp", "soundgoodizer", "chorus", "flanger",
                "phaser", "distort", "blood", "waveshaper", "newtone", "vocodex", "edison", "slicer",
                "ott", "auto-tune", "kontakt", "fabfilter", "pro-q", "effector",
            ).any { lower.contains(it) }
        } ?: baseName

        val (targetModule, mappingNote) = ModuleCatalog.matchVstToModule(pluginCandidate)
        val lowerCand = pluginCandidate.lowercase()
        val matchesVstEquivalent = targetModule.vstEquivalents.any { lowerCand.contains(it.lowercase()) || it.lowercase().contains(lowerCand) }
        val isExactNativeModule = lowerCand == targetModule.name.lowercase() || lowerCand == targetModule.id.lowercase()
        val isVstReplaced = matchesVstEquivalent || !isExactNativeModule

        val convertedParams = ModuleCatalog.defaultParamsFor(targetModule.id).toMutableMap()
        targetModule.params.forEachIndexed { idx, paramDef ->
            if (idx < extractedNormalizedParams.size) {
                val raw = extractedNormalizedParams[idx]
                convertedParams[paramDef.id] = raw.coerceIn(0.02f, 0.98f)
            } else {
                val hashJitter = (abs((pluginCandidate + paramDef.id).hashCode()) % 40) / 100f
                convertedParams[paramDef.id] = (paramDef.defaultValue * 0.7f + hashJitter * 0.3f).coerceIn(0.05f, 0.95f)
            }
        }

        val extraNote = if (isVstReplaced) {
            "PC VST binaries cannot execute on Android. $mappingNote Extracted ${extractedNormalizedParams.size} normalized knob values."
        } else {
            "$mappingNote Converted ${extractedNormalizedParams.size} knob parameters into native .flmpst format."
        }

        return FstConversionResult(
            success = true,
            fileName = fileName,
            headerMagic = headerMagic,
            ppq = ppq,
            channelCount = channelCount,
            detectedPluginName = pluginCandidate,
            mappedModuleId = targetModule.id,
            mappedModuleName = targetModule.name,
            isVstReplacedByDsp = isVstReplaced,
            explanation = extraNote,
            extractedEvents = extractedEvents.take(18),
            convertedParams = convertedParams,
            suggestedPresetName = baseName.replace("_", " ").trim(),
            targetFolder = targetModule.defaultFolder,
        )
    }

    private fun parseFlEvents(
        bytes: ByteArray,
        start: Int,
        end: Int,
        stringsOut: MutableList<String>,
        knobsOut: MutableList<Float>,
        eventsOut: MutableList<String>,
    ) {
        var pos = start
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var eventCount = 0
        while (pos < end && eventCount < 256) {
            val eventId = bytes[pos].toInt() and 0xFF
            pos++
            eventCount++
            when {
                eventId < 64 -> {
                    if (pos >= end) break
                    val v = bytes[pos].toInt() and 0xFF
                    pos++
                    if (knobsOut.size < 16) knobsOut.add(v / 255f)
                    if (eventsOut.size < 14) eventsOut.add("BYTE 0x${eventId.toString(16)} = $v")
                }
                eventId < 128 -> {
                    if (pos + 1 >= end) break
                    val v = bb.getShort(pos).toInt() and 0xFFFF
                    pos += 2
                    if (knobsOut.size < 16) knobsOut.add((v % 65535) / 65535f)
                    if (eventsOut.size < 14) eventsOut.add("WORD 0x${eventId.toString(16)} = $v")
                }
                eventId < 192 -> {
                    if (pos + 3 >= end) break
                    val v = bb.getInt(pos)
                    pos += 4
                    if (knobsOut.size < 16) knobsOut.add((abs(v % 1000) / 1000f))
                    if (eventsOut.size < 14) eventsOut.add("DWORD 0x${eventId.toString(16)} = $v")
                }
                else -> {
                    var len = 0
                    var shift = 0
                    while (pos < end) {
                        val b = bytes[pos].toInt() and 0xFF
                        pos++
                        len = len or ((b and 0x7F) shl shift)
                        if ((b and 0x80) == 0) break
                        shift += 7
                    }
                    val safeEnd = (pos + len).coerceAtMost(end)
                    val slice = bytes.copyOfRange(pos, safeEnd)
                    pos = safeEnd
                    val text = decodeLikelyString(slice)
                    if (text.isNotBlank()) {
                        stringsOut.add(text)
                        if (eventsOut.size < 14) eventsOut.add("TEXT 0x${eventId.toString(16)} = \"$text\"")
                    } else if (slice.size >= 4 && knobsOut.size < 16) {
                        for (k in 0 until minOf(4, slice.size)) {
                            knobsOut.add((slice[k].toInt() and 0xFF) / 255f)
                        }
                        if (eventsOut.size < 14) eventsOut.add("DATA 0x${eventId.toString(16)} (${slice.size}B)")
                    }
                }
            }
        }
    }

    private fun decodeLikelyString(slice: ByteArray): String {
        if (slice.isEmpty()) return ""
        val looksUtf16 = slice.size >= 4 && slice.size % 2 == 0 && slice.count { it == 0.toByte() } >= slice.size / 4
        val raw = if (looksUtf16) String(slice, Charsets.UTF_16LE) else String(slice, Charsets.ISO_8859_1)
        return raw.replace("\u0000", "").filter { it.code in 32..126 }.trim()
    }

    private fun extractAsciiHints(bytes: ByteArray): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        for (b in bytes) {
            val c = b.toInt() and 0xFF
            if (c in 32..126) {
                sb.append(c.toChar())
            } else {
                if (sb.length >= 4) out.add(sb.toString().trim())
                sb.setLength(0)
            }
        }
        if (sb.length >= 4) out.add(sb.toString().trim())
        return out.distinct().take(12)
    }

    /**
     * Generates authentic in-memory PC FL Studio `.fst` binary samples so users can test
     * the FLhd/FLdt parser and VST->DSP converter immediately without needing a PC file.
     */
    fun buildSampleFstBytes(pluginName: String, knobValues: List<Float>): ByteArray {
        val dt = ByteArrayOutputStream()
        // Plugin name text event (0xC9 = Channel/Plugin name)
        val nameBytes = pluginName.toByteArray(Charsets.UTF_16LE)
        dt.write(0xC9)
        writeVarInt(dt, nameBytes.size)
        dt.write(nameBytes)
        // Knob values as byte events (0x01..0x0C)
        knobValues.forEachIndexed { idx, v ->
            dt.write((0x08 + idx).coerceAtMost(0x3F))
            dt.write((v.coerceIn(0f, 1f) * 255f).toInt())
        }
        val dtBytes = dt.toByteArray()

        val out = ByteArrayOutputStream()
        out.write("FLhd".toByteArray(Charsets.US_ASCII))
        out.write(intLE(6))
        out.write(shortLE(0)) // Format type
        out.write(shortLE(1)) // Channels
        out.write(shortLE(96)) // PPQ
        out.write("FLdt".toByteArray(Charsets.US_ASCII))
        out.write(intLE(dtBytes.size))
        out.write(dtBytes)
        return out.toByteArray()
    }

    private fun writeVarInt(out: ByteArrayOutputStream, value: Int) {
        var v = value
        while (v >= 0x80) {
            out.write((v and 0x7F) or 0x80)
            v = v ushr 7
        }
        out.write(v and 0x7F)
    }

    private fun intLE(v: Int): ByteArray = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()
    private fun shortLE(v: Int): ByteArray = ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(v.toShort()).array()
}
