package com.example.model

import kotlin.math.abs
import kotlin.random.Random

/**
 * Generates deterministic, musically tuned factory presets for all 36 modules.
 * Guarantees at least 52 presets per module (1,872+ total factory presets),
 * prominently including requested signature presets:
 * "Choongtai Delay", "Choongtai Gross Beat", "Trance Lead", "Hard Bass", "Sunday Pyar Lead".
 */
object PresetFactory {

    private val adjectives = listOf(
        "Midnight", "Crystal", "Velvet", "Golden", "Neon", "Subzero", "Warm", "Analog",
        "Electric", "Solar", "Cyber", "Lush", "Raw", "Deep", "Bright", "Silk",
        "Heavy", "Punchy", "Hyper", "Dreamy", "Arctic", "Tokyo", "Mumbai", "Desert",
        "Plasma", "Turbo", "Classic", "Future", "Vintage", "Phantom", "Savage", "Liquid",
        "Prism", "Titan", "Echo", "Golden Hour", "Skyline", "Starlight", "Cobalt", "Amber",
        "Wide", "Crisp", "Gritty", "Silky", "Floating", "Tight", "Massive", "Dark",
        "Ethereal", "Radiant", "Driven", "Pure", "Glassy", "Raging",
    )

    private val instrumentNouns = mapOf(
        "Leads" to listOf("Trance Lead", "Sunday Pyar Lead", "Saw Lead", "Festival Lead", "Anthem Lead", "Mono Lead", "Square Lead", "Scream Lead", "Bollywood Lead"),
        "Pads" to listOf("Aurora Pad", "Cloud Pad", "Warm Pad", "Cinema Pad", "Shimmer Pad", "String Pad", "Choir Pad", "Night Pad", "Analog Pad"),
        "Plucks" to listOf("Glass Pluck", "Tropical Pluck", "Trance Pluck", "Future Pluck", "Soft Pluck", "Kalimba Pluck", "Sharp Pluck", "Air Pluck", "Star Pluck"),
        "Basses" to listOf("Hard Bass", "Acid Bass", "Sub Bass", "Reese Bass", "Donk Bass", "Trap 808", "Growl Bass", "Pluck Bass", "Punch Bass"),
        "Strings" to listOf("Chamber Strings", "Violin Ensemble", "Cello Legato", "Film Strings", "Bright Strings", "Pizzicato", "Octave Strings", "Hybrid Strings", "Epic Strings"),
        "Choir" to listOf("Cathedral Choir", "Angelic Aah", "Ominous Ooh", "Synth Choir", "Female Air", "Male Bass Choir", "Ethereal Voices", "Vowel Pad", "Gospel Swell"),
        "Keys" to listOf("Grand EP", "Rhodes Silk", "Mello Keys", "Glass Keys", "Organ Draw", "House Piano", "Lo-Fi Keys", "Wurlitzer", "Bright Clav"),
        "Bells" to listOf("FM Bell", "Ice Bell", "Music Box", "Church Chime", "Steel Bell", "Gamelan", "Crystal Ding", "Celesta", "Metal Chime"),
        "Subs" to listOf("Clean Sub", "Saturated Sub", "Rumble Sub", "808 Boom", "Glide Sub", "Triangle Sub", "Club Sub", "Warm Sub", "Dark Sub"),
        "Chords" to listOf("Stab Chord", "Rave Chord", "House Seventh", "Future Stack", "Detuned Fifth", "Garage Chord", "Supersaw Stack", "Lush Ninth", "Org Chord"),
        "Arps" to listOf("Trance Arp", "Spark Arp", "Cyber Arp", "Pulse Arp", "Dream Arp", "Octave Arp", "Plucky Arp", "Acid Arp", "Crystal Arp"),
        "FX & Atmos" to listOf("Space Riser", "Wind Sweep", "Dark Drone", "Shimmer Wash", "Alien Texture", "Tension Bed", "Static Cloud", "Ion Sweep", "Void Echo"),
        "Cinematics" to listOf("Trailer Brass", "Tension Pulse", "Horizon Swell", "Starlight Drone", "Dark Impact", "Hope Strings", "Epic Horn", "Abyss Pad", "Dawn Choir"),
        "Vocal" to listOf("Vocal Chop", "Formant Lead", "Breath Pad", "Ah Slice", "Ooh Swell", "Pop Vox", "Airy Vox", "Robot Vox", "Chant"),
        "Textures" to listOf("Tape Bed", "Granular Mist", "Dust Pad", "Glass Wash", "Rain Keys", "Vinyl Atmos", "Nebula", "Warm Haze", "Foggy String"),
        "Trap Kits" to listOf("808 Metro Kit", "Dark Atlanta Kit", "Crisp Trap Kit", "Hard Bounce Kit", "Sub Heavy Kit", "Spinz Kit", "Triplet Hat Kit", "Rage Kit", "Night Trap Kit"),
        "EDM Kits" to listOf("Mainstage Kit", "Big Room Kit", "Future Rave Kit", "Progressive Kit", "Trance Punch Kit", "Bass House Kit", "Slap House Kit", "Electro Kit", "Festival Kit"),
        "House Kits" to listOf("Deep House Kit", "Tech House Kit", "909 Classic Kit", "Afro House Kit", "Disco Punch Kit", "Minimal Kit", "Garage Kit", "Piano House Kit", "Groove Kit"),
        "Lo-Fi Kits" to listOf("Dusty MPC Kit", "Vinyl Chill Kit", "Cassette Kit", "JazzHop Kit", "Rainy Day Kit", "BoomBap Kit", "Warm Tape Kit", "Study Beat Kit", "Soft Brush Kit"),
        "Drill Kits" to listOf("UK Drill Kit", "NY Drill Kit", "Sliding 808 Kit", "Snappy Snare Kit", "Dark Counter Kit", "Street Drill Kit", "Heavy Kick Kit", "Ice Hat Kit", "Steel Kit"),
        "Pop Kits" to listOf("Radio Pop Kit", "Bollywood Hit Kit", "Punjabi Dhol Kit", "Dance Pop Kit", "Modern Acoustic Kit", "Indie Pop Kit", "Synth Pop Kit", "Crisp Studio Kit", "Summer Kit"),
    )

    private val effectNouns = mapOf(
        "Signature" to listOf("Choongtai Delay", "Choongtai Gross Beat", "Sunday Pyar Verb", "Club Pump", "Pro Chain", "Studio Gold", "Desi Bounce", "Trance Wash", "Master Glue"),
        "Echo" to listOf("Quarter Echo", "Dotted 8th", "Long Trail", "Warm Repeat", "Clear Dub", "Stereo Bounce", "Vocal Echo", "Lead Tail", "Tight Repeat"),
        "Ping-Pong" to listOf("Wide Ping-Pong", "Fast Bounce", "Triplet Ping", "Stereo Swing", "Crystal Pong", "Lead Width", "Synth Bounce", "Airy Ping", "Club Ping"),
        "Tape" to listOf("Space Tape", "Flutter Delay", "Warm Magnetic", "Old Reel", "Saturated Echo", "Dark Tape", "Dub Reel", "Wow Echo", "Lo-Fi Tape"),
        "Slapback" to listOf("Vocal Slap", "Retro Slap", "Short Room", "Tight Snare", "Guitar Slap", "Mono Slap", "Crisp Double", "Rock Slap", "Thickener"),
        "Ambient" to listOf("Endless Space", "Cloud Wash", "Dream Trail", "Nebula Tail", "Abyss Verb", "Horizon", "Deep Drift", "Mist Echo", "Floating"),
        "Mastering" to listOf("Loud Clear", "Warm Glue", "Radio Ready", "Sub Tight", "Air Shine", "Wide Master", "Club Punch", "Balanced", "Dynamic"),
        "Vocal" to listOf("Lead Vox", "Airy Vocal", "Rap Presence", "Warm Tube Vox", "Pop Shine", "Radio Vox", "Silky Top", "De-Mud", "Intimate"),
        "Bass" to listOf("Tight Sub", "Punch 808", "Warm Low", "Mono Bass", "Growl Boost", "Sub Control", "Kick Space", "Mud Cut", "Heavy Weight"),
        "Drums" to listOf("Bus Glue", "Snappy Kick", "Crushed Room", "Crisp Hats", "Parallel Smash", "Transient Hit", "Tight Kit", "Bright Snare", "Boom"),
        "Synth" to listOf("Lead Edge", "Pad Space", "Pluck Crisp", "Analog Sheen", "Wide Stack", "Bright Cut", "Clean Air", "Thickener", "Focus"),
        "Utility" to listOf("Flat Init", "Low Cut 80Hz", "High Cut 12k", "Mono Check", "Gain Trim", "Soft Tilt", "Clean Boost", "Dim -6dB", "Safe Cut"),
        "Half-Speed" to listOf("Half-Time Trap", "Slow Motion", "Double Drop", "Dark Half", "Blended 50%", "Sub Slow", "Dreamy Half", "Melodic Slow", "Heavy Slow"),
        "Stutters" to listOf("1/16 Glitch", "End Bar Roll", "Triplet Chop", "Snare Stutter", "Repeat 1/8", "Vocal Roll", "Drop Fill", "Rapid Fire", "Cut Repeat"),
        "Volume Gates" to listOf("Trance Gate", "Sidechain 4x4", "Pulse 1/8", "Syncopated", "Chopper", "Rhythm Gate", "Soft Breath", "Sharp Gate", "Triplet Pump"),
        "Tape Stop" to listOf("Slow Brake", "Fast Stop", "Bar End Drop", "Vinyl Stop", "Power Down", "Quarter Brake", "Dramatic Drop", "DJ Stop", "Pitch Dive"),
        "Trance" to listOf("Uplift Gate", "Euphoric", "Peak Pulse", "Driving 16th", "Hands Up", "Arp Gate", "Skyline", "Anthem", "Laser"),
        "Shimmer" to listOf("Octave Glow", "Angel Tail", "Crystal Sky", "Starlight", "Ethereal", "Lush Octave", "Heaven", "Bright Halo", "Glass Verb"),
        "Vintage Hall" to listOf("1980s Hall", "Concert Stage", "Golden Chamber", "Dark Hall", "Studio A", "Big Plate", "Classic Verb", "Warm Stage", "Drum Hall"),
        "Vinyl" to listOf("Crackly 33", "Warm LP", "Dusty Loop", "Old Record", "Soft Hiss", "Late Night LP", "Soul Sample", "Needle Drop", "Vintage Wax"),
        "VHS Tape" to listOf("Bad Tracking", "Warped VHS", "1994 Home", "Flutter Cam", "Fuzzy Edge", "Memory Tape", "Lost Reel", "Drift VHS", "Old VCR"),
        "Cassette" to listOf("Walkman", "Chrome Tape", "Lo-Fi Deck", "Warm Hiss", "Bedroom Pop", "Type II", "Overdrive Deck", "Wobble Tape", "Tape Crush"),
    )

    val allFactoryPresets: List<Preset> by lazy { generateAll() }

    private val byModule: Map<String, List<Preset>> by lazy {
        allFactoryPresets.groupBy { it.moduleId }
    }

    fun forModule(moduleId: String): List<Preset> = byModule[moduleId].orEmpty()

    /** Fast single-module handcrafted presets for instant first-frame startup without generating all 1,944 presets. */
    fun fastStarterPreset(moduleId: String, name: String): Preset? {
        val mod = ModuleCatalog.get(moduleId)
        return getHandcraftedFor(mod).firstOrNull { it.name == name }
            ?.copy(id = "fac_${mod.id}_sig_fast_${name.hashCode()}")
    }

    /** Returns handcrafted presets immediately without forcing full catalog generation. */
    fun quickPreviewFor(moduleId: String): List<Preset> {
        val mod = ModuleCatalog.get(moduleId)
        return getHandcraftedFor(mod).mapIndexed { idx, p ->
            p.copy(id = "fac_${mod.id}_quick_$idx")
        }
    }

    fun getSignaturePresets(): List<Preset> {
        val names = setOf(
            "Choongtai Delay",
            "Choongtai Gross Beat",
            "Trance Lead",
            "Hard Bass",
            "Sunday Pyar Lead",
        )
        return allFactoryPresets.filter { it.name in names }.distinctBy { "${it.moduleId}:${it.name}" }
    }

    private fun generateAll(): List<Preset> {
        val list = mutableListOf<Preset>()
        for (mod in ModuleCatalog.allModules) {
            val modulePresets = buildPresetsForModule(mod)
            list.addAll(modulePresets)
        }
        return list
    }

    private fun buildPresetsForModule(mod: ModuleDef): List<Preset> {
        val rng = Random(mod.id.hashCode() * 31 + 17)
        val out = mutableListOf<Preset>()
        val targetCount = 54 // Comfortably above the minimum 50 presets per module

        // 1. Hand-crafted signature presets placed at the very top!
        val handcrafted = getHandcraftedFor(mod)
        handcrafted.forEachIndexed { idx, preset ->
            out.add(preset.copy(id = "fac_${mod.id}_sig_$idx"))
        }

        // 2. Category-balanced procedural yet musically coherent presets
        val cats = mod.presetCategories
        var idx = 0
        while (out.size < targetCount) {
            val cat = cats[idx % cats.size]
            val adj = adjectives[(idx * 7 + abs(mod.id.hashCode())) % adjectives.size]
            val nounPool = if (mod.category == ModuleCategory.INSTRUMENT) {
                instrumentNouns[cat] ?: listOf(cat.trimEnd('s'), "Patch", "Tone", "Voice")
            } else {
                effectNouns[cat] ?: listOf(cat, "Processor", "Color", "Tone", "FX", "Mix")
            }
            val noun = nounPool[(idx / cats.size) % nounPool.size]
            val candidateName = if (out.none { it.name.equals("$adj $noun", ignoreCase = true) }) {
                "$adj $noun"
            } else {
                "$adj $noun ${idx + 1}"
            }

            val params = synthesizeParams(mod, cat, idx, rng)
            out.add(
                Preset(
                    id = "fac_${mod.id}_$idx",
                    name = candidateName,
                    moduleId = mod.id,
                    category = cat,
                    folder = mod.defaultFolder,
                    author = "PatchRack Factory",
                    isFactory = true,
                    createdAt = 1700000000000L + idx * 1000L,
                    sourceFormat = "flmpst",
                    params = params,
                )
            )
            idx++
        }
        return out
    }

    private fun getHandcraftedFor(mod: ModuleDef): List<Preset> {
        fun p(vararg pairs: Pair<String, Float>): Map<String, Float> {
            val base = ModuleCatalog.defaultParamsFor(mod.id).toMutableMap()
            pairs.forEach { (k, v) -> if (base.containsKey(k)) base[k] = v.coerceIn(0f, 1f) }
            return base
        }

        fun sig(name: String, cat: String, params: Map<String, Float>) = Preset(
            id = "",
            name = name,
            moduleId = mod.id,
            category = cat,
            folder = mod.defaultFolder,
            author = "PatchRack Signature",
            isFactory = true,
            isFavorite = true,
            sourceFormat = "flmpst",
            params = params,
        )

        return when (mod.id) {
            "nexus_style" -> listOf(
                sig("Trance Lead", "Leads", p("layer_mode" to 0.0f, "detune" to 0.72f, "cutoff" to 0.84f, "resonance" to 0.28f, "stereo_wid" to 0.86f, "shimmer" to 0.65f, "reverb_mix" to 0.45f, "attack" to 0.02f, "decay" to 0.4f, "sustain" to 0.86f, "release" to 0.34f)),
                sig("Sunday Pyar Lead", "Leads", p("layer_mode" to 0.0f, "detune" to 0.48f, "cutoff" to 0.78f, "resonance" to 0.24f, "stereo_wid" to 0.76f, "sub_mix" to 0.28f, "shimmer" to 0.72f, "reverb_mix" to 0.56f, "attack" to 0.06f, "decay" to 0.52f, "sustain" to 0.82f, "release" to 0.48f)),
                sig("Hard Bass", "Basses", p("layer_mode" to 0.6f, "detune" to 0.22f, "cutoff" to 0.42f, "resonance" to 0.46f, "stereo_wid" to 0.25f, "sub_mix" to 0.92f, "shimmer" to 0.12f, "reverb_mix" to 0.06f, "attack" to 0.01f, "decay" to 0.28f, "sustain" to 0.75f, "release" to 0.14f)),
                sig("Euphoria Pad", "Pads", p("layer_mode" to 0.2f, "detune" to 0.68f, "cutoff" to 0.52f, "stereo_wid" to 0.92f, "reverb_mix" to 0.7f, "attack" to 0.55f, "release" to 0.72f)),
                sig("Crystal Pluck", "Plucks", p("layer_mode" to 0.4f, "detune" to 0.38f, "cutoff" to 0.8f, "attack" to 0.01f, "decay" to 0.22f, "sustain" to 0.12f, "release" to 0.26f, "reverb_mix" to 0.44f)),
                sig("Cinema Strings", "Strings", p("layer_mode" to 0.8f, "detune" to 0.52f, "cutoff" to 0.66f, "stereo_wid" to 0.84f, "attack" to 0.38f, "sustain" to 0.88f, "release" to 0.54f, "reverb_mix" to 0.52f)),
                sig("Cathedral Choir", "Choir", p("layer_mode" to 1.0f, "detune" to 0.44f, "cutoff" to 0.62f, "shimmer" to 0.64f, "stereo_wid" to 0.9f, "attack" to 0.45f, "sustain" to 0.92f, "release" to 0.62f, "reverb_mix" to 0.68f)),
            )
            "harmor" -> listOf(
                sig("Trance Lead", "Leads", p("timbre" to 0.82f, "cutoff" to 0.86f, "resonance" to 0.32f, "prism" to 0.34f, "unison" to 0.76f, "detune" to 0.46f, "attack" to 0.02f, "sustain" to 0.86f, "release" to 0.3f, "drive" to 0.26f)),
                sig("Sunday Pyar Lead", "Leads", p("timbre" to 0.66f, "cutoff" to 0.76f, "harm_blur" to 0.28f, "unison" to 0.62f, "detune" to 0.36f, "attack" to 0.07f, "sustain" to 0.84f, "release" to 0.46f)),
                sig("Hard Bass", "Basses", p("timbre" to 0.9f, "cutoff" to 0.36f, "resonance" to 0.54f, "prism" to 0.14f, "drive" to 0.62f, "unison" to 0.3f, "detune" to 0.18f, "attack" to 0.01f, "sustain" to 0.8f)),
            )
            "sytrus" -> listOf(
                sig("Trance Lead", "Leads", p("fm_index" to 0.62f, "op_ratio" to 0.5f, "cutoff" to 0.84f, "unison" to 0.7f, "detune" to 0.42f, "attack" to 0.02f, "sustain" to 0.82f, "release" to 0.28f)),
                sig("Hard Bass", "Basses", p("fm_index" to 0.86f, "op_ratio" to 0.25f, "mod_env" to 0.34f, "cutoff" to 0.42f, "feedback" to 0.56f, "attack" to 0.01f, "sustain" to 0.78f)),
                sig("Sunday Pyar Lead", "Leads", p("fm_index" to 0.44f, "op_ratio" to 0.52f, "cutoff" to 0.74f, "unison" to 0.58f, "detune" to 0.34f, "attack" to 0.06f, "release" to 0.45f)),
            )
            "3x_osc" -> listOf(
                sig("Hard Bass", "Basses", p("osc1_wave" to 0.33f, "osc2_wave" to 0.66f, "osc3_wave" to 0.0f, "osc2_mix" to 0.84f, "osc3_mix" to 0.92f, "osc2_crs" to 0.5f, "detune" to 0.16f, "cutoff" to 0.38f, "resonance" to 0.48f, "attack" to 0.01f, "decay" to 0.24f, "release" to 0.12f)),
                sig("Trance Lead", "Leads", p("osc1_wave" to 0.33f, "osc2_wave" to 0.33f, "osc3_wave" to 0.33f, "osc2_mix" to 0.88f, "osc3_mix" to 0.65f, "detune" to 0.54f, "cutoff" to 0.86f, "resonance" to 0.26f, "attack" to 0.02f, "release" to 0.3f)),
            )
            "flex" -> listOf(
                sig("Sunday Pyar Lead", "Leads", p("brightness" to 0.78f, "warmth" to 0.66f, "detune" to 0.56f, "reverb_send" to 0.54f, "delay_send" to 0.38f, "attack" to 0.06f, "release" to 0.46f)),
                sig("Trance Lead", "Leads", p("brightness" to 0.92f, "detune" to 0.78f, "cutoff" to 0.88f, "reverb_send" to 0.42f, "delay_send" to 0.32f)),
                sig("Hard Bass", "Basses", p("brightness" to 0.48f, "warmth" to 0.86f, "detune" to 0.14f, "cutoff" to 0.38f, "resonance" to 0.44f, "reverb_send" to 0.05f, "delay_send" to 0.0f)),
            )
            "fruity_delay3" -> listOf(
                sig("Choongtai Delay", "Signature", p("time_div" to 0.28f, "feedback" to 0.62f, "wet" to 0.44f, "ping_pong" to 0.88f, "tone_cut" to 0.58f, "saturation" to 0.32f, "mod_depth" to 0.24f, "diffusion" to 0.36f)),
                sig("Dotted 8th Vocal", "Echo", p("time_div" to 0.28f, "feedback" to 0.52f, "wet" to 0.34f, "ping_pong" to 0.7f, "tone_cut" to 0.66f)),
                sig("Space Dub Trail", "Tape", p("time_div" to 0.57f, "feedback" to 0.74f, "wet" to 0.48f, "saturation" to 0.56f, "mod_depth" to 0.42f)),
            )
            "gross_beat" -> listOf(
                sig("Choongtai Gross Beat", "Signature", p("time_mix" to 0.92f, "vol_mix" to 0.78f, "time_slot" to 0.43f, "vol_slot" to 0.57f, "attack_smooth" to 0.1f, "release_smooth" to 0.24f, "sync_rate" to 0.28f, "pitch_drop" to 0.22f)),
                sig("Half-Time Trap", "Half-Speed", p("time_mix" to 1.0f, "vol_mix" to 0.2f, "time_slot" to 0.14f, "sync_rate" to 0.57f)),
                sig("Trance Gate 1/16", "Volume Gates", p("time_mix" to 0.0f, "vol_mix" to 0.95f, "vol_slot" to 0.28f, "attack_smooth" to 0.08f, "release_smooth" to 0.2f)),
            )
            "gross_beat_gate" -> listOf(
                sig("Choongtai Gross Beat", "Signature", p("pattern" to 0.57f, "depth" to 0.88f, "smooth" to 0.14f, "half_time" to 0.36f, "swing" to 0.18f, "rate" to 0.14f, "mix" to 0.92f)),
                sig("Euphoric 1/8 Gate", "Trance Gate", p("pattern" to 0.28f, "depth" to 0.9f, "smooth" to 0.1f, "half_time" to 0.0f, "rate" to 0.14f, "mix" to 0.95f)),
            )
            "valhalla" -> listOf(
                sig("Choongtai Delay", "Signature", p("reverb_mix" to 0.46f, "decay" to 0.72f, "shimmer" to 0.44f, "mod_depth" to 0.52f, "delay_mix" to 0.48f, "delay_time" to 0.28f, "delay_fdbk" to 0.62f, "high_cut" to 0.6f)),
                sig("Sunday Pyar Shimmer", "Shimmer", p("reverb_mix" to 0.62f, "decay" to 0.84f, "shimmer" to 0.74f, "mod_depth" to 0.58f, "delay_mix" to 0.32f, "delay_fdbk" to 0.48f)),
            )
            "rc20" -> listOf(
                sig("Vinyl Nostalgia", "Vinyl", p("noise" to 0.46f, "wobble" to 0.52f, "distort" to 0.34f, "digital" to 0.12f, "space" to 0.3f, "magnetic" to 0.38f, "tone" to 0.58f, "magnitude" to 0.82f)),
                sig("VHS Dream Tape", "VHS Tape", p("noise" to 0.34f, "wobble" to 0.78f, "distort" to 0.28f, "digital" to 0.22f, "space" to 0.46f, "magnetic" to 0.62f, "tone" to 0.5f, "magnitude" to 0.88f)),
            )
            "kickstart" -> listOf(
                sig("Classic 4x4 Pump", "4x4 Pump", p("mix" to 0.86f, "curve" to 0.2f, "rate" to 0.42f, "attack" to 0.06f, "release" to 0.64f)),
                sig("Future Bass Duck", "Future Bass", p("mix" to 0.94f, "curve" to 0.6f, "rate" to 0.42f, "attack" to 0.04f, "release" to 0.48f)),
            )
            else -> emptyList()
        }
    }

    private fun synthesizeParams(mod: ModuleDef, category: String, seedIndex: Int, rng: Random): Map<String, Float> {
        val catBias = when (category.lowercase()) {
            "leads", "bright", "screaming", "aggressive" -> mapOf("cutoff" to 0.82f, "detune" to 0.55f, "attack" to 0.04f, "sustain" to 0.84f, "drive" to 0.35f)
            "pads", "ambient", "shimmer", "atmospheric", "choir", "strings" -> mapOf("attack" to 0.55f, "release" to 0.68f, "cutoff" to 0.56f, "reverb_mix" to 0.62f, "stereo_wid" to 0.84f)
            "plucks", "stutters", "short", "tight" -> mapOf("attack" to 0.01f, "decay" to 0.24f, "sustain" to 0.14f, "release" to 0.22f, "cutoff" to 0.72f)
            "basses", "subs", "808 grit", "hard clip" -> mapOf("cutoff" to 0.38f, "resonance" to 0.44f, "sub_mix" to 0.82f, "drive" to 0.52f, "sustain" to 0.76f)
            "bells", "keys" -> mapOf("attack" to 0.02f, "decay" to 0.46f, "sustain" to 0.35f, "release" to 0.42f, "fm_index" to 0.58f)
            "half-speed", "tape stop" -> mapOf("time_mix" to 0.92f, "pitch_drop" to 0.45f, "half_time" to 0.75f)
            "vinyl", "vhs tape", "cassette", "lo-fi" -> mapOf("noise" to 0.45f, "wobble" to 0.58f, "digital" to 0.28f, "tone" to 0.52f)
            else -> emptyMap()
        }

        val map = mutableMapOf<String, Float>()
        for (p in mod.params) {
            val base = catBias[p.id] ?: p.defaultValue
            val jitter = (rng.nextFloat() - 0.5f) * 0.44f
            val waveShift = ((seedIndex * 13 + p.id.hashCode()) % 17 - 8) / 48f
            val v = (base + jitter * 0.75f + waveShift * 0.35f).coerceIn(0.02f, 0.98f)
            map[p.id] = v
        }
        return map
    }
}
