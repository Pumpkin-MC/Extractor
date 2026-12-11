package de.snowii.extractor.extractors.non_registry

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import de.snowii.extractor.Extractor
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.MinecraftServer
import net.minecraft.sounds.SoundEvent
import net.minecraft.world.level.block.state.properties.WoodType
import java.lang.reflect.Modifier

class WoodTypes : Extractor.Extractor {
    override fun fileName(): String {
        return "wood_types.json"
    }

    private val woodTypes: List<WoodType> = WoodType::class.java.fields
        .filter { Modifier.isStatic(it.modifiers) && it.type == WoodType::class.java }
        .map { it.get(null) as WoodType }

    private fun soundName(sound: SoundEvent): String =
        BuiltInRegistries.SOUND_EVENT.getKey(sound)?.path ?: error("Unregistered wood sound ${sound.location()}")

    override fun extract(server: MinecraftServer): JsonElement {
        val array = JsonArray()
        for (type in woodTypes) {
            val json = JsonObject()
            json.addProperty("name", type.name())
            json.addProperty("set_type", BlockSetTypes.nameOf(type.setType()))
            json.addProperty("sound_type", type.blockSoundSet().identifier().toString())
            json.addProperty("hanging_sign_sound_type", type.hangingSignSoundSet().identifier().toString())
            json.addProperty("fence_gate_close", soundName(type.fenceGateClose()))
            json.addProperty("fence_gate_open", soundName(type.fenceGateOpen()))
            array.add(json)
        }
        return array
    }
}
