package com.example

import com.example.data.FstConverter
import com.example.model.ModuleCatalog
import com.example.model.PresetFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun catalogAndPresetsMeetRequirements() {
        assertEquals(36, ModuleCatalog.allModules.size)
        for (mod in ModuleCatalog.allModules) {
            val presets = PresetFactory.forModule(mod.id)
            assertTrue("Module ${mod.id} has fewer than 50 presets: ${presets.size}", presets.size >= 50)
        }
        val names = PresetFactory.allFactoryPresets.map { it.name }.toSet()
        assertTrue("Missing Choongtai Delay", "Choongtai Delay" in names)
        assertTrue("Missing Choongtai Gross Beat", "Choongtai Gross Beat" in names)
        assertTrue("Missing Trance Lead", "Trance Lead" in names)
        assertTrue("Missing Hard Bass", "Hard Bass" in names)
        assertTrue("Missing Sunday Pyar Lead", "Sunday Pyar Lead" in names)
    }

    @Test
    fun fstConverterParsesFlhdAndMapsVst() {
        val sample = FstConverter.buildSampleFstBytes(
            pluginName = "ValhallaVintageVerb",
            knobValues = listOf(0.45f, 0.8f, 0.55f, 0.35f, 0.6f),
        )
        val result = FstConverter.convert(sample, "Hall_Lush.fst")
        assertTrue(result.success)
        assertEquals("FLhd", result.headerMagic)
        assertEquals("valhalla", result.mappedModuleId)
        assertTrue(result.isVstReplacedByDsp)
        assertTrue(result.convertedParams.isNotEmpty())
    }
}
