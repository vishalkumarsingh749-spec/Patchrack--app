package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.model.AutomationClip
import com.example.model.EngineType
import com.example.model.MASTER_NODE_ID
import com.example.model.ModuleCatalog
import com.example.model.ModuleCategory
import com.example.model.PatchCable
import com.example.model.RackNode
import com.example.model.SidechainState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

data class AudioTelemetry(
    val leftPeak: Float = 0f,
    val rightPeak: Float = 0f,
    val sidechainGr: Float = 0f, // 0..1 gain reduction visual
    val beatPhase: Float = 0f, // 0..1 inside current bar (4 beats)
    val scopeSamples: FloatArray = FloatArray(96),
    val modulatedValues: Map<String, Float> = emptyMap(), // "nodeId:paramId" -> 0..1
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AudioTelemetry) return false
        return leftPeak == other.leftPeak &&
            rightPeak == other.rightPeak &&
            sidechainGr == other.sidechainGr &&
            beatPhase == other.beatPhase &&
            modulatedValues == other.modulatedValues
    }

    override fun hashCode(): Int {
        var result = leftPeak.hashCode()
        result = 31 * result + rightPeak.hashCode()
        result = 31 * result + sidechainGr.hashCode()
        result = 31 * result + beatPhase.hashCode()
        result = 31 * result + modulatedValues.hashCode()
        return result
    }
}

private class SynthVoice {
    var active: Boolean = false
    var midiNote: Int = 60
    var freq: Float = 261.63f
    var velocity: Float = 0.85f
    var phase1: Float = 0f
    var phase2: Float = 0f
    var phase3: Float = 0f
    var modPhase: Float = 0f
    var env: Float = 0f
    var gateOpen: Boolean = false
    var envStage: Int = 0 // 0=idle, 1=attack, 2=decay, 3=sustain, 4=release
    var lpState: Float = 0f
    var age: Long = 0L
}

private class DrumVoice {
    var active: Boolean = false
    var padIndex: Int = 0
    var phase: Float = 0f
    var env: Float = 0f
    var ageSamples: Int = 0
    var maxSamples: Int = 12000
}

private class NodeDspState(sampleRate: Int) {
    val delayLen = sampleRate * 2
    val delayBufL = FloatArray(delayLen)
    val delayBufR = FloatArray(delayLen)
    var delayIdx = 0

    val revBufA = FloatArray((sampleRate * 0.043f).toInt().coerceAtLeast(256))
    val revBufB = FloatArray((sampleRate * 0.059f).toInt().coerceAtLeast(256))
    val revBufC = FloatArray((sampleRate * 0.071f).toInt().coerceAtLeast(256))
    var revIdxA = 0
    var revIdxB = 0
    var revIdxC = 0

    val modDelayLen = 4096
    val modDelayL = FloatArray(modDelayLen)
    val modDelayR = FloatArray(modDelayLen)
    var modDelayIdx = 0

    val stutterLen = sampleRate
    val stutterBufL = FloatArray(stutterLen)
    val stutterBufR = FloatArray(stutterLen)
    var stutterWriteIdx = 0
    var stutterReadPos = 0f

    var lpL = 0f
    var lpR = 0f
    var hpL = 0f
    var hpR = 0f
    var envFollow = 0f
    var lfoPhase = 0f
    var holdSampleL = 0f
    var holdSampleR = 0f
    var holdCounter = 0
}

class AudioDspEngine {
    private val sampleRate = 44100
    private val bufferFrames = 512

    @Volatile private var running = false
    private var renderThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    @Volatile var isPlaying: Boolean = false
    @Volatile var bpm: Float = 128f
    @Volatile var masterGain: Float = 0.78f
    @Volatile var auditionPatternEnabled: Boolean = true
    @Volatile var audioUnlocked: Boolean = false

    @Volatile private var nodes: List<RackNode> = emptyList()
    @Volatile private var cables: List<PatchCable> = emptyList()
    @Volatile private var automationClips: List<AutomationClip> = emptyList()
    @Volatile private var sidechainState: SidechainState = SidechainState()

    private val voices = Array(6) { SynthVoice() }
    private val drumVoices = Array(8) { DrumVoice() }
    private val nodeStates = HashMap<String, NodeDspState>()
    private val rng = Random(42)

    private var voiceAgeCounter = 0L
    private var sampleClock = 0L
    private var sidechainEnv = 0f
    private var prevStepIndex = -1
    private var lastAutoModMap: Map<String, Float> = emptyMap()
    private val scopeRing = FloatArray(96)
    private var scopeIdx = 0

    // Chord progression for transport groove preview (Am - F - C - G)
    private val arpNotes = intArrayOf(
        57, 60, 64, 69, 64, 60, 67, 64,
        53, 57, 60, 65, 60, 57, 64, 60,
        60, 64, 67, 72, 67, 64, 71, 67,
        55, 59, 62, 67, 62, 59, 64, 62,
    )

    private val _telemetry = MutableStateFlow(AudioTelemetry())
    val telemetry: StateFlow<AudioTelemetry> = _telemetry.asStateFlow()

    fun updateGraph(
        newNodes: List<RackNode>,
        newCables: List<PatchCable>,
        newClips: List<AutomationClip>,
        newSidechain: SidechainState,
    ) {
        nodes = newNodes
        cables = newCables
        automationClips = newClips
        sidechainState = newSidechain
    }

    @Synchronized
    fun ensureStarted() {
        audioUnlocked = true
        if (!running) {
            start()
        } else {
            val track = audioTrack
            if (track != null && track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                try {
                    track.play()
                } catch (_: Exception) {
                }
            }
        }
    }

    @Synchronized
    fun start() {
        if (running) return
        running = true
        try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(bufferFrames * 4)

            audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build(),
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            audioTrack?.play()
        } catch (_: Exception) {
            // Audio device unavailable (e.g., headless unit test); DSP loop still updates telemetry cleanly.
            audioTrack = null
        }

        renderThread = Thread({ renderLoop() }, "PatchRackDspThread").apply {
            priority = Thread.MAX_PRIORITY
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running = false
        renderThread?.join(400)
        renderThread = null
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        } catch (_: Exception) {
        }
        audioTrack = null
    }

    fun noteOn(midiNote: Int, velocity: Float = 0.88f) {
        ensureStarted()
        synchronized(voices) {
            val existing = voices.firstOrNull { it.active && it.midiNote == midiNote }
            val v = existing
                ?: voices.firstOrNull { !it.active }
                ?: voices.minByOrNull { it.age }
                ?: voices[0]
            v.active = true
            v.midiNote = midiNote
            v.freq = 440f * 2f.pow((midiNote - 69) / 12f)
            v.velocity = velocity.coerceIn(0.1f, 1f)
            v.gateOpen = true
            v.envStage = 1
            v.age = ++voiceAgeCounter
        }
    }

    fun noteOff(midiNote: Int) {
        synchronized(voices) {
            voices.forEach {
                if (it.active && it.midiNote == midiNote) {
                    it.gateOpen = false
                    it.envStage = 4
                }
            }
        }
    }

    fun triggerChordAudition(rootMidi: Int = 60) {
        ensureStarted()
        val notes = intArrayOf(rootMidi, rootMidi + 3, rootMidi + 7, rootMidi + 12)
        notes.forEach { noteOn(it, 0.72f) }
        Thread {
            try {
                Thread.sleep(520)
            } catch (_: InterruptedException) {
            }
            notes.forEach { noteOff(it) }
        }.start()
    }

    fun triggerDrumPad(padIndex: Int) {
        ensureStarted()
        synchronized(drumVoices) {
            val v = drumVoices.firstOrNull { !it.active } ?: drumVoices[0]
            v.active = true
            v.padIndex = padIndex.coerceIn(0, 15)
            v.phase = 0f
            v.env = 1f
            v.ageSamples = 0
            v.maxSamples = when (padIndex % 4) {
                0 -> (sampleRate * 0.42f).toInt()
                1 -> (sampleRate * 0.28f).toInt()
                2 -> (sampleRate * 0.18f).toInt()
                else -> (sampleRate * 0.32f).toInt()
            }
        }
        // Trigger sidechain compression bus when kick pad fires
        if (padIndex == 0 || padIndex == 4) {
            sidechainEnv = 1f
        }
    }

    fun triggerSidechainPulse() {
        sidechainEnv = 1f
    }

    private fun renderLoop() {
        val pcm = ShortArray(bufferFrames * 2)
        var telemetryTick = 0

        while (running) {
            val currentNodes = nodes
            val currentCables = cables
            val currentClips = automationClips
            val sc = sidechainState
            val nodeMap = currentNodes.associateBy { it.id }

            // Compute topological order of active modules from Patcher cables
            val orderedEffectNodes = computeOrderedNodes(currentNodes, currentCables)
                .filter { ModuleCatalog.get(it.moduleId).category != ModuleCategory.INSTRUMENT }
            val instrumentNodes = currentNodes.filter {
                ModuleCatalog.get(it.moduleId).category == ModuleCategory.INSTRUMENT && !it.bypassed
            }

            // Evaluate automation clips at buffer rate
            val samplesPerBeat = (sampleRate * 60f / bpm.coerceIn(60f, 200f)).coerceAtLeast(1000f)
            val totalBeats = sampleClock / samplesPerBeat
            val autoOverrides = HashMap<String, Float>()
            for (clip in currentClips) {
                if (!clip.enabled || clip.points.isEmpty()) continue
                val phase = ((totalBeats / clip.rateBeats.coerceAtLeast(0.25f)) % 1f).let {
                    if (it < 0f) it + 1f else it
                }
                val valSampled = sampleCurve(clip.points, phase)
                val baseVal = nodeMap[clip.targetNodeId]?.params?.get(clip.targetParamId) ?: 0.5f
                val blended = (baseVal * (1f - clip.depth) + valSampled * clip.depth).coerceIn(0f, 1f)
                autoOverrides["${clip.targetNodeId}:${clip.targetParamId}"] = blended
            }
            lastAutoModMap = autoOverrides

            var maxL = 0f
            var maxR = 0f
            var lastGr = 0f

            // Helper to read effective param value (manual + live automation clip)
            fun p(node: RackNode, paramId: String): Float {
                return autoOverrides["${node.id}:$paramId"]
                    ?: node.params[paramId]
                    ?: ModuleCatalog.defaultParamsFor(node.moduleId)[paramId]
                    ?: 0.5f
            }

            for (i in 0 until bufferFrames) {
                sampleClock++
                val beatPos = sampleClock / samplesPerBeat
                val barPhase = ((beatPos / 4f) % 1f)

                // Internal transport groove playback when Play is enabled
                if (isPlaying && auditionPatternEnabled) {
                    val step16 = (beatPos * 4f).toInt()
                    if (step16 != prevStepIndex) {
                        prevStepIndex = step16
                        val note = arpNotes[step16 % arpNotes.size]
                        if (step16 % 2 == 0) {
                            noteOn(note, if (step16 % 4 == 0) 0.78f else 0.58f)
                        } else {
                            noteOff(arpNotes[(step16 - 1 + arpNotes.size) % arpNotes.size])
                        }
                        if (step16 % 4 == 0) {
                            // Beat kick pulse for FPC or sidechain ducking
                            if (instrumentNodes.any { it.moduleId == "fpc" }) {
                                triggerDrumPad(0)
                            }
                            if (sc.enabled && sc.tempoSync) {
                                sidechainEnv = 1f
                            }
                        } else if (step16 % 4 == 2 && instrumentNodes.any { it.moduleId == "fpc" }) {
                            triggerDrumPad(1) // Snare backbeat
                        }
                        if (step16 % 2 == 1 && instrumentNodes.any { it.moduleId == "fpc" }) {
                            triggerDrumPad(6) // Hi-hat
                        }
                    }
                } else if (!isPlaying && prevStepIndex != -1) {
                    prevStepIndex = -1
                    synchronized(voices) {
                        voices.forEach { if (it.active) it.envStage = 4 }
                    }
                }

                // Synthesize all active instrument nodes summed into stereo bus
                var outL = 0f
                var outR = 0f
                if (instrumentNodes.isNotEmpty()) {
                    for (inst in instrumentNodes) {
                        val mod = ModuleCatalog.get(inst.moduleId)
                        val (il, ir) = renderInstrumentSample(mod.engineType, inst, ::p)
                        outL += il
                        outR += ir
                    }
                    val invCount = 1f / instrumentNodes.size.toFloat().coerceAtLeast(1f)
                    outL *= invCount
                    outR *= invCount
                }

                // Process through connected Patcher Effect & 3rd-Party FX nodes in topological order
                for (fx in orderedEffectNodes) {
                    if (fx.bypassed) continue
                    val mod = ModuleCatalog.get(fx.moduleId)
                    val state = nodeStates.getOrPut(fx.id) { NodeDspState(sampleRate) }
                    val processed = processEffectSample(
                        mod.engineType,
                        fx,
                        state,
                        outL,
                        outR,
                        barPhase,
                        samplesPerBeat,
                        ::p,
                    )
                    outL = processed.first
                    outR = processed.second
                }

                // Global Sidechain Compression Bus
                if (sc.enabled) {
                    val releaseCoeff = exp(-1f / (sampleRate * (0.04f + sc.releaseMs * 0.45f)))
                    sidechainEnv *= releaseCoeff
                    val gr = (sidechainEnv * sc.depth * sc.ratio).coerceIn(0f, 0.96f)
                    val scGain = 1f - gr
                    outL *= scGain
                    outR *= scGain
                    lastGr = gr
                } else {
                    sidechainEnv *= 0.998f
                    lastGr = 0f
                }

                // Master gain + gentle safety soft clipper
                outL = tanh((outL * masterGain * 1.15f).toDouble()).toFloat()
                outR = tanh((outR * masterGain * 1.15f).toDouble()).toFloat()

                val absL = abs(outL)
                val absR = abs(outR)
                if (absL > maxL) maxL = absL
                if (absR > maxR) maxR = absR

                if (i % 5 == 0) {
                    scopeRing[scopeIdx] = (outL + outR) * 0.5f
                    scopeIdx = (scopeIdx + 1) % scopeRing.size
                }

                pcm[i * 2] = (outL * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                pcm[i * 2 + 1] = (outR * 32767f).toInt().coerceIn(-32768, 32767).toShort()
            }

            val track = audioTrack
            if (track != null) {
                try {
                    track.write(pcm, 0, pcm.size)
                } catch (_: Exception) {
                }
            } else {
                try {
                    Thread.sleep(11)
                } catch (_: InterruptedException) {
                    break
                }
            }

            if (++telemetryTick >= 3) {
                telemetryTick = 0
                val orderedScope = FloatArray(scopeRing.size)
                for (s in scopeRing.indices) {
                    orderedScope[s] = scopeRing[(scopeIdx + s) % scopeRing.size]
                }
                val beatPos = (sampleClock / samplesPerBeat)
                _telemetry.value = AudioTelemetry(
                    leftPeak = maxL.coerceIn(0f, 1f),
                    rightPeak = maxR.coerceIn(0f, 1f),
                    sidechainGr = lastGr,
                    beatPhase = ((beatPos / 4f) % 1f),
                    scopeSamples = orderedScope,
                    modulatedValues = lastAutoModMap,
                )
            }
        }
    }

    private fun renderInstrumentSample(
        engine: EngineType,
        node: RackNode,
        p: (RackNode, String) -> Float,
    ): Pair<Float, Float> {
        if (engine == EngineType.FPC) {
            return renderFpcDrums(node, p)
        }

        var sumL = 0f
        var sumR = 0f
        val atkSec = 0.002f + p(node, "attack") * 0.7f
        val decSec = 0.03f + p(node, "decay") * 0.9f
        val susLvl = if (engine == EngineType.THREE_X_OSC) 0.7f else p(node, "sustain")
        val relSec = 0.02f + p(node, "release") * 1.1f
        val cutoffNorm = p(node, "cutoff")
        val filterAlpha = (0.04f + cutoffNorm * cutoffNorm * 0.9f).coerceIn(0.03f, 0.98f)
        val detune = p(node, "detune") * 0.018f
        val spread = if (engine == EngineType.NEXUS_ROMPLER) p(node, "stereo_wid") else 0.55f

        val atkInc = 1f / (atkSec * sampleRate)
        val decInc = 1f / (decSec * sampleRate)
        val relInc = 1f / (relSec * sampleRate)

        synchronized(voices) {
            for (v in voices) {
                if (!v.active) continue

                when (v.envStage) {
                    1 -> {
                        v.env += atkInc
                        if (v.env >= 1f) {
                            v.env = 1f
                            v.envStage = 2
                        }
                    }
                    2 -> {
                        v.env -= decInc * (1f - susLvl).coerceAtLeast(0.15f)
                        if (v.env <= susLvl) {
                            v.env = susLvl
                            v.envStage = 3
                        }
                    }
                    3 -> {
                        v.env = susLvl
                        if (!v.gateOpen) v.envStage = 4
                    }
                    4 -> {
                        v.env -= relInc
                        if (v.env <= 0.001f) {
                            v.env = 0f
                            v.active = false
                            v.envStage = 0
                            continue
                        }
                    }
                }

                val inc = v.freq / sampleRate
                v.phase1 = (v.phase1 + inc) % 1f
                v.phase2 = (v.phase2 + inc * (1f + detune)) % 1f
                v.phase3 = (v.phase3 + inc * (1f - detune)) % 1f
                val opRatio = 1f + ((p(node, "op_ratio") * 4f).toInt().coerceAtLeast(0)) * 0.5f
                v.modPhase = (v.modPhase + inc * opRatio) % 1f

                val rawL: Float
                val rawR: Float
                when (engine) {
                    EngineType.HARMOR -> {
                        val timbre = p(node, "timbre")
                        val prism = p(node, "prism")
                        val s1 = sin(v.phase1 * 2f * PI.toFloat())
                        val s2 = (2f * v.phase2 - 1f) * timbre
                        val s3 = sin((v.phase3 * (2f + prism * 2f)) * 2f * PI.toFloat()) * 0.35f
                        rawL = (s1 * 0.45f + s2 * 0.5f + s3 * 0.3f)
                        rawR = (s1 * 0.45f + (2f * v.phase3 - 1f) * timbre * 0.5f + s3 * 0.3f)
                    }
                    EngineType.SYTRUS -> {
                        val fmIdx = p(node, "fm_index") * 4.5f * (0.35f + v.env * 0.65f)
                        val mod = sin(v.modPhase * 2f * PI.toFloat()) * fmIdx
                        rawL = sin((v.phase1 * 2f * PI.toFloat()) + mod)
                        rawR = sin((v.phase2 * 2f * PI.toFloat()) + mod * 0.96f)
                    }
                    EngineType.HARMLESS -> {
                        val pluck = p(node, "pluck")
                        val sub = sin(v.phase1 * PI.toFloat()) * p(node, "sub_osc") * 0.45f
                        val saw1 = 2f * v.phase2 - 1f
                        val saw2 = 2f * v.phase3 - 1f
                        rawL = (saw1 * (0.4f + pluck * 0.4f) + sub) * 0.72f
                        rawR = (saw2 * (0.4f + pluck * 0.4f) + sub) * 0.72f
                    }
                    EngineType.THREE_X_OSC -> {
                        val o1 = oscWave(v.phase1, (p(node, "osc1_wave") * 3f).toInt())
                        val o2 = oscWave(v.phase2, (p(node, "osc2_wave") * 3f).toInt()) * p(node, "osc2_mix")
                        val o3 = oscWave((v.phase1 * 0.5f) % 1f, (p(node, "osc3_wave") * 3f).toInt()) * p(node, "osc3_mix")
                        val mix = (o1 + o2 * 0.8f + o3 * 0.7f) * 0.46f
                        rawL = mix
                        rawR = mix * 0.98f + (o2 - o1) * 0.1f
                    }
                    EngineType.FLEX -> {
                        val bright = p(node, "brightness")
                        val warm = p(node, "warmth")
                        val saw = (2f * v.phase2 - 1f) * bright + (2f * v.phase3 - 1f) * bright
                        val sine = sin(v.phase1 * 2f * PI.toFloat()) * warm
                        rawL = (saw * 0.34f + sine * 0.5f)
                        rawR = ((2f * v.phase3 - 1f) * bright * 0.65f + sine * 0.5f) * 0.85f
                    }
                    EngineType.DIRECTWAVE -> {
                        val tone = p(node, "sample_tone")
                        val h1 = sin(v.phase1 * 2f * PI.toFloat())
                        val h2 = sin(v.phase1 * 4f * PI.toFloat()) * tone * 0.55f
                        val h3 = sin(v.phase1 * 6f * PI.toFloat()) * tone * 0.25f
                        val w = (h1 + h2 + h3) * 0.55f
                        rawL = w
                        rawR = w * 0.94f + sin(v.phase2 * 2f * PI.toFloat()) * 0.18f
                    }
                    EngineType.NEXUS_ROMPLER -> {
                        val modeIdx = (p(node, "layer_mode") * 5f).toInt().coerceIn(0, 5)
                        val sub = sin(v.phase1 * PI.toFloat()) * p(node, "sub_mix") * 0.5f
                        val shimmer = sin(v.phase1 * 4f * PI.toFloat()) * p(node, "shimmer") * 0.28f
                        when (modeIdx) {
                            0 -> { // Lead supersaw
                                rawL = ((2f * v.phase1 - 1f) + (2f * v.phase2 - 1f) + shimmer) * 0.42f + sub * 0.5f
                                rawR = ((2f * v.phase1 - 1f) + (2f * v.phase3 - 1f) + shimmer) * 0.42f + sub * 0.5f
                            }
                            1 -> { // Pad lush
                                rawL = (sin(v.phase2 * 2f * PI.toFloat()) + (2f * v.phase3 - 1f) * 0.35f) * 0.55f
                                rawR = (sin(v.phase3 * 2f * PI.toFloat()) + (2f * v.phase2 - 1f) * 0.35f) * 0.55f
                            }
                            2 -> { // Pluck
                                val plkEnv = (v.env * v.env)
                                rawL = (2f * v.phase2 - 1f) * 0.7f * plkEnv + shimmer * plkEnv
                                rawR = (2f * v.phase3 - 1f) * 0.7f * plkEnv + shimmer * plkEnv
                            }
                            3 -> { // Bass
                                rawL = (sin(v.phase1 * PI.toFloat()) * 0.75f + (2f * v.phase1 - 1f) * 0.45f) * 0.65f
                                rawR = rawL
                            }
                            4 -> { // Strings
                                val bow = sin(v.phase2 * 2f * PI.toFloat()) * 0.4f + (2f * v.phase3 - 1f) * 0.45f
                                rawL = bow * 0.65f
                                rawR = (sin(v.phase3 * 2f * PI.toFloat()) * 0.4f + (2f * v.phase2 - 1f) * 0.45f) * 0.65f
                            }
                            else -> { // Choir formant
                                val vox = sin(v.phase1 * 2f * PI.toFloat()) * 0.5f +
                                    sin(v.phase2 * 6f * PI.toFloat()) * 0.25f +
                                    sin(v.phase3 * 10f * PI.toFloat()) * 0.14f
                                rawL = vox * 0.72f
                                rawR = vox * 0.72f * (0.8f + spread * 0.2f)
                            }
                        }
                    }
                    else -> {
                        rawL = sin(v.phase1 * 2f * PI.toFloat()) * 0.6f
                        rawR = rawL
                    }
                }

                // Voice 1-pole LP filter
                val mono = (rawL + rawR) * 0.5f
                v.lpState += filterAlpha * (mono - v.lpState)
                val side = (rawL - rawR) * 0.5f * (0.3f + spread)
                val envGain = v.env * v.velocity * 0.38f
                sumL += (v.lpState + side) * envGain
                sumR += (v.lpState - side) * envGain
            }
        }
        return sumL to sumR
    }

    private fun renderFpcDrums(node: RackNode, p: (RackNode, String) -> Float): Pair<Float, Float> {
        var outL = 0f
        var outR = 0f
        val kickTune = 40f + p(node, "kick_tune") * 65f
        val punch = p(node, "kick_punch")
        val drive = 1f + p(node, "kit_drive") * 2.5f
        val lvl = p(node, "master_lvl")

        synchronized(drumVoices) {
            for (dv in drumVoices) {
                if (!dv.active) continue
                dv.ageSamples++
                val progress = dv.ageSamples.toFloat() / dv.maxSamples.toFloat().coerceAtLeast(1f)
                if (progress >= 1f) {
                    dv.active = false
                    continue
                }
                val s: Float = when (dv.padIndex % 4) {
                    0 -> { // Kick
                        val freq = kickTune + (140f * punch) * exp(-progress * 14f)
                        dv.phase += freq / sampleRate
                        sin(dv.phase * 2f * PI.toFloat()) * exp(-progress * 6.2f) * 1.1f
                    }
                    1 -> { // Snare
                        val body = sin(dv.phase * 2f * PI.toFloat()) * exp(-progress * 14f) * 0.5f
                        dv.phase += 190f / sampleRate
                        val noise = (rng.nextFloat() * 2f - 1f) * exp(-progress * 10f) * p(node, "snare_snap")
                        (body + noise) * 0.9f
                    }
                    2 -> { // Hat
                        (rng.nextFloat() * 2f - 1f) * exp(-progress * (18f - p(node, "hat_decay") * 10f)) * p(node, "hat_crisp") * 0.65f
                    }
                    else -> { // Clap / Perc
                        val f = 260f + p(node, "perc_pitch") * 340f
                        dv.phase += f / sampleRate
                        val burst = (rng.nextFloat() * 2f - 1f) * exp(-progress * 11f) * p(node, "clap_spread")
                        sin(dv.phase * 2f * PI.toFloat()) * exp(-progress * 8f) * 0.45f + burst * 0.6f
                    }
                }
                val shaped = tanh((s * drive).toDouble()).toFloat() * lvl * 0.62f
                outL += shaped
                outR += shaped
            }
        }
        return outL to outR
    }

    private fun oscWave(phase: Float, mode: Int): Float = when (mode.coerceIn(0, 3)) {
        0 -> sin(phase * 2f * PI.toFloat())
        1 -> 2f * phase - 1f
        2 -> if (phase < 0.5f) 1f else -1f
        else -> 1f - 4f * abs(phase - 0.5f)
    }

    private fun processEffectSample(
        engine: EngineType,
        node: RackNode,
        st: NodeDspState,
        inL: Float,
        inR: Float,
        barPhase: Float,
        samplesPerBeat: Float,
        p: (RackNode, String) -> Float,
    ): Pair<Float, Float> {
        return when (engine) {
            EngineType.PEQ2 -> {
                val lowG = (p(node, "low_gain") - 0.5f) * 2.2f
                val highG = (p(node, "high_gain") - 0.5f) * 2.2f
                val outG = 0.5f + p(node, "output")
                st.lpL += 0.03f * (inL - st.lpL)
                st.lpR += 0.03f * (inR - st.lpR)
                val hiL = inL - st.lpL
                val hiR = inR - st.lpR
                ((inL + st.lpL * lowG * 0.6f + hiL * highG * 0.5f) * outG) to
                    ((inR + st.lpR * lowG * 0.6f + hiR * highG * 0.5f) * outG)
            }
            EngineType.DELAY3 -> {
                val divIdx = (p(node, "time_div") * 7f).toInt().coerceIn(0, 7)
                val mults = floatArrayOf(0.25f, 0.5f, 0.75f, 1f, 1.5f, 2f, 4f, 4f)
                val delaySamples = (samplesPerBeat * mults[divIdx]).toInt().coerceIn(100, st.delayLen - 1)
                val readIdx = (st.delayIdx - delaySamples + st.delayLen) % st.delayLen
                val fdbk = (p(node, "feedback") * 0.86f).coerceIn(0f, 0.88f)
                val wet = p(node, "wet")
                val ping = p(node, "ping_pong")
                val dL = st.delayBufL[readIdx]
                val dR = st.delayBufR[readIdx]
                val sat = 1f + p(node, "saturation") * 1.4f
                st.delayBufL[st.delayIdx] = tanh(((inL + (dL * (1f - ping) + dR * ping) * fdbk) * sat).toDouble()).toFloat()
                st.delayBufR[st.delayIdx] = tanh(((inR + (dR * (1f - ping) + dL * ping) * fdbk) * sat).toDouble()).toFloat()
                st.delayIdx = (st.delayIdx + 1) % st.delayLen
                (inL * (1f - wet * 0.45f) + dL * wet) to (inR * (1f - wet * 0.45f) + dR * wet)
            }
            EngineType.REEVERB2, EngineType.VALHALLA -> {
                val wet = if (engine == EngineType.VALHALLA) p(node, "reverb_mix") else p(node, "wet")
                val decay = (0.35f + p(node, "decay") * 0.56f).coerceIn(0.2f, 0.92f)
                val mono = (inL + inR) * 0.5f
                val a = st.revBufA[st.revIdxA]
                val b = st.revBufB[st.revIdxB]
                val c = st.revBufC[st.revIdxC]
                st.revBufA[st.revIdxA] = mono + a * decay
                st.revBufB[st.revIdxB] = mono + b * (decay * 0.94f)
                st.revBufC[st.revIdxC] = mono + c * (decay * 0.89f)
                st.revIdxA = (st.revIdxA + 1) % st.revBufA.size
                st.revIdxB = (st.revIdxB + 1) % st.revBufB.size
                st.revIdxC = (st.revIdxC + 1) % st.revBufC.size
                var vL = (a + c) * 0.5f
                var vR = (b + c) * 0.5f
                // Optional Valhalla integrated echo tail
                if (engine == EngineType.VALHALLA) {
                    val dMix = p(node, "delay_mix")
                    val dSamples = (samplesPerBeat * 0.75f).toInt().coerceIn(200, st.delayLen - 1)
                    val ri = (st.delayIdx - dSamples + st.delayLen) % st.delayLen
                    val dL = st.delayBufL[ri]
                    val dR = st.delayBufR[ri]
                    st.delayBufL[st.delayIdx] = inL + dR * p(node, "delay_fdbk") * 0.75f
                    st.delayBufR[st.delayIdx] = inR + dL * p(node, "delay_fdbk") * 0.75f
                    st.delayIdx = (st.delayIdx + 1) % st.delayLen
                    vL += dL * dMix
                    vR += dR * dMix
                }
                (inL * (1f - wet * 0.35f) + vL * wet) to (inR * (1f - wet * 0.35f) + vR * wet)
            }
            EngineType.CHORUS, EngineType.FLANGER, EngineType.PHASER -> {
                val mix = p(node, "mix")
                val rate = 0.2f + p(node, "rate") * 5f
                val depth = p(node, "depth")
                st.lfoPhase = (st.lfoPhase + rate / sampleRate) % 1f
                val lfo = sin(st.lfoPhase * 2f * PI.toFloat())
                val baseMs = if (engine == EngineType.FLANGER) 2.5f else 14f
                val offset = ((baseMs + lfo * depth * 5f).coerceIn(0.5f, 30f) * sampleRate / 1000f).toInt()
                val ri = (st.modDelayIdx - offset + st.modDelayLen) % st.modDelayLen
                val fdbk = if (engine == EngineType.FLANGER) p(node, "feedback") * 0.65f else 0.15f
                val dL = st.modDelayL[ri]
                val dR = st.modDelayR[ri]
                st.modDelayL[st.modDelayIdx] = inL + dL * fdbk
                st.modDelayR[st.modDelayIdx] = inR + dR * fdbk
                st.modDelayIdx = (st.modDelayIdx + 1) % st.modDelayLen
                (inL * (1f - mix * 0.5f) + dL * mix) to (inR * (1f - mix * 0.5f) + dR * mix)
            }
            EngineType.DISTORTION, EngineType.BLOOD_OVERDRIVE, EngineType.WAVESHAPER -> {
                val drive = 1f + p(node, if (engine == EngineType.BLOOD_OVERDRIVE) "pre_amp" else if (engine == EngineType.WAVESHAPER) "pre_gain" else "drive") * 7f
                val mix = if (engine == EngineType.BLOOD_OVERDRIVE) 0.9f else p(node, "mix")
                val wL = tanh((inL * drive).toDouble()).toFloat()
                val wR = tanh((inR * drive).toDouble()).toFloat()
                (inL * (1f - mix) + wL * mix) to (inR * (1f - mix) + wR * mix)
            }
            EngineType.MAXIMUS, EngineType.LIMITER, EngineType.COMPRESSOR, EngineType.MULTIBAND_COMP, EngineType.SOUNDGOODIZER -> {
                val boost = when (engine) {
                    EngineType.SOUNDGOODIZER -> 1f + p(node, "amount") * 1.4f
                    EngineType.MAXIMUS -> 1f + p(node, "master_sat") * 1.3f
                    else -> 1.25f
                }
                val l = tanh((inL * boost).toDouble()).toFloat()
                val r = tanh((inR * boost).toDouble()).toFloat()
                l to r
            }
            EngineType.STEREO_ENHANCER -> {
                val width = p(node, "width") * 2f
                val mid = (inL + inR) * 0.5f
                val side = (inL - inR) * 0.5f * width
                val pan = (p(node, "pan") - 0.5f) * 2f
                ((mid + side) * (1f - max(0f, pan) * 0.5f)) to ((mid - side) * (1f - max(0f, -pan) * 0.5f))
            }
            EngineType.BALANCE -> {
                val vol = p(node, "volume") * 1.4f
                val pan = (p(node, "pan") - 0.5f) * 2f
                val mute = if (p(node, "mute") > 0.5f) 0f else 1f
                (inL * vol * mute * (1f - max(0f, pan))) to (inR * vol * mute * (1f - max(0f, -pan)))
            }
            EngineType.GROSS_BEAT, EngineType.GROSS_BEAT_GATE -> {
                val vMix = if (engine == EngineType.GROSS_BEAT) p(node, "vol_mix") else p(node, "depth")
                val step = ((barPhase * 16f).toInt()) % 16
                val patIdx = ((if (engine == EngineType.GROSS_BEAT) p(node, "vol_slot") else p(node, "pattern")) * 7f).toInt()
                val gateOn = when (patIdx % 4) {
                    0 -> step % 2 == 0
                    1 -> step % 4 != 3
                    2 -> step in intArrayOf(0, 2, 3, 5, 6, 8, 10, 11, 13, 14)
                    else -> step % 4 == 0 || step % 4 == 2
                }
                val targetGain = if (gateOn) 1f else (1f - vMix)
                st.envFollow += 0.015f * (targetGain - st.envFollow)
                // Stutter / half-time buffer record
                st.stutterBufL[st.stutterWriteIdx] = inL
                st.stutterBufR[st.stutterWriteIdx] = inR
                st.stutterWriteIdx = (st.stutterWriteIdx + 1) % st.stutterLen
                val tMix = if (engine == EngineType.GROSS_BEAT) p(node, "time_mix") else p(node, "half_time")
                if (tMix > 0.1f && step >= 12) {
                    st.stutterReadPos = (st.stutterReadPos + 0.5f) % (samplesPerBeat.coerceAtMost(st.stutterLen.toFloat()))
                    val ri = (st.stutterWriteIdx - st.stutterReadPos.toInt() + st.stutterLen) % st.stutterLen
                    val sl = st.stutterBufL[ri] * st.envFollow
                    val sr = st.stutterBufR[ri] * st.envFollow
                    (inL * (1f - tMix) + sl * tMix) to (inR * (1f - tMix) + sr * tMix)
                } else {
                    (inL * st.envFollow) to (inR * st.envFollow)
                }
            }
            EngineType.KICKSTART -> {
                val mix = p(node, "mix")
                val beatPhase = (barPhase * 4f) % 1f
                val duck = beatPhase.pow(0.45f + p(node, "release") * 1.1f).coerceIn(0f, 1f)
                val g = (1f - mix) + duck * mix
                (inL * g) to (inR * g)
            }
            EngineType.RC20 -> {
                val noiseAmt = p(node, "noise") * 0.035f
                val wobble = p(node, "wobble")
                val crush = p(node, "digital")
                val mag = p(node, "magnitude")
                st.lfoPhase = (st.lfoPhase + 2.8f / sampleRate) % 1f
                val modOff = (8f + sin(st.lfoPhase * 2f * PI.toFloat()) * wobble * 24f).toInt().coerceIn(1, 200)
                st.modDelayL[st.modDelayIdx] = inL
                st.modDelayR[st.modDelayIdx] = inR
                val ri = (st.modDelayIdx - modOff + st.modDelayLen) % st.modDelayLen
                var wL = st.modDelayL[ri]
                var wR = st.modDelayR[ri]
                st.modDelayIdx = (st.modDelayIdx + 1) % st.modDelayLen
                if (crush > 0.05f) {
                    val levels = (32f - crush * 24f).coerceAtLeast(4f)
                    wL = (wL * levels).toInt() / levels
                    wR = (wR * levels).toInt() / levels
                }
                val crackle = if (rng.nextFloat() < 0.002f) (rng.nextFloat() * 2f - 1f) * 4f * noiseAmt else (rng.nextFloat() * 2f - 1f) * noiseAmt
                (inL * (1f - mag) + (wL + crackle) * mag) to (inR * (1f - mag) + (wR + crackle) * mag)
            }
            EngineType.EFFECTRIX, EngineType.GLITCH2 -> {
                val mix = p(node, "mix")
                val holdEvery = (1 + (p(node, if (engine == EngineType.GLITCH2) "decimate" else "crush_step") * 12f).toInt())
                if (st.holdCounter++ >= holdEvery) {
                    st.holdCounter = 0
                    st.holdSampleL = inL
                    st.holdSampleR = inR
                }
                (inL * (1f - mix * 0.65f) + st.holdSampleL * mix * 0.65f) to
                    (inR * (1f - mix * 0.65f) + st.holdSampleR * mix * 0.65f)
            }
            EngineType.EFFECTOR -> {
                val x = p(node, "param_x")
                val y = p(node, "param_y")
                val mix = p(node, "mix")
                val alpha = (0.04f + x * 0.9f).coerceIn(0.03f, 0.95f)
                st.lpL += alpha * (inL - st.lpL)
                st.lpR += alpha * (inR - st.lpR)
                val ringFreq = 60f + y * 900f
                st.lfoPhase = (st.lfoPhase + ringFreq / sampleRate) % 1f
                val ring = sin(st.lfoPhase * 2f * PI.toFloat())
                val fxL = st.lpL * (1f - y * 0.4f + ring * y * 0.4f)
                val fxR = st.lpR * (1f - y * 0.4f + ring * y * 0.4f)
                (inL * (1f - mix) + fxL * mix) to (inR * (1f - mix) + fxR * mix)
            }
            EngineType.SLICER -> {
                val step = ((barPhase * 16f).toInt()) % 16
                val dec = p(node, "decay")
                val phaseInStep = (barPhase * 16f) % 1f
                val g = if (step % 2 == 0) (1f - phaseInStep * (1f - dec)).coerceIn(0.1f, 1f) else dec * 0.7f
                (inL * g) to (inR * g)
            }
            EngineType.NEWTONE, EngineType.VOCODEX -> {
                val mix = p(node, "mix")
                val modFreq = if (engine == EngineType.VOCODEX) 220f + p(node, "formant") * 1200f else 6f + p(node, "vibrato") * 12f
                st.lfoPhase = (st.lfoPhase + modFreq / sampleRate) % 1f
                val car = sin(st.lfoPhase * 2f * PI.toFloat())
                val fxL = if (engine == EngineType.VOCODEX) inL * (0.4f + abs(car) * 0.8f) else inL * (0.9f + car * 0.1f)
                val fxR = if (engine == EngineType.VOCODEX) inR * (0.4f + abs(car) * 0.8f) else inR * (0.9f + car * 0.1f)
                (inL * (1f - mix) + fxL * mix) to (inR * (1f - mix) + fxR * mix)
            }
            EngineType.EDISON -> {
                val norm = 0.7f + p(node, "normalize") * 0.5f
                (inL * norm) to (inR * norm)
            }
            else -> inL to inR
        }
    }

    private fun computeOrderedNodes(allNodes: List<RackNode>, allCables: List<PatchCable>): List<RackNode> {
        val nodeMap = allNodes.associateBy { it.id }
        val inDegree = HashMap<String, Int>()
        val adj = HashMap<String, MutableList<String>>()
        allNodes.forEach { inDegree[it.id] = 0; adj[it.id] = mutableListOf() }
        for (c in allCables) {
            if (c.toNodeId == MASTER_NODE_ID || !nodeMap.containsKey(c.toNodeId) || !nodeMap.containsKey(c.fromNodeId)) continue
            adj[c.fromNodeId]?.add(c.toNodeId)
            inDegree[c.toNodeId] = (inDegree[c.toNodeId] ?: 0) + 1
        }
        val queue = ArrayDeque<String>()
        inDegree.forEach { (id, deg) -> if (deg == 0) queue.add(id) }
        val ordered = mutableListOf<RackNode>()
        while (queue.isNotEmpty()) {
            val id = queue.removeFirst()
            nodeMap[id]?.let { ordered.add(it) }
            adj[id]?.forEach { next ->
                val nd = (inDegree[next] ?: 1) - 1
                inDegree[next] = nd
                if (nd == 0) queue.add(next)
            }
        }
        // Fallback append any remaining unconnected or cyclic nodes
        val seen = ordered.map { it.id }.toSet()
        allNodes.filter { it.id !in seen }.forEach { ordered.add(it) }
        return ordered
    }

    private fun sampleCurve(points: List<Float>, phase: Float): Float {
        if (points.size == 1) return points[0]
        val scaled = phase.coerceIn(0f, 0.9999f) * (points.size - 1)
        val idx = scaled.toInt().coerceIn(0, points.lastIndex - 1)
        val frac = scaled - idx
        return points[idx] * (1f - frac) + points[idx + 1] * frac
    }
}
