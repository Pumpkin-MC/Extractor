package de.snowii.extractor.extractors.non_registry

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import de.snowii.extractor.Extractor
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.MinecraftServer

class CommandRegistries : Extractor.Extractor {
    override fun fileName(): String {
        return "command_registries.json"
    }

    override fun extract(server: MinecraftServer): JsonElement {
        val json = JsonObject()
        json.add("argument_type", ids(BuiltInRegistries.COMMAND_ARGUMENT_TYPE))
        json.add("suggestion_type", ids(BuiltInRegistries.COMMAND_SUGGESTION_TYPE))
        json.add("context_key_set", ids(BuiltInRegistries.CONTEXT_KEY_SET))
        return json
    }

    private fun <T : Any> ids(registry: Registry<T>): JsonObject {
        val json = JsonObject()
        for (entry in registry) {
            json.addProperty(registry.getKey(entry)!!.toString(), registry.getId(entry))
        }
        return json
    }
}
