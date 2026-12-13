package de.snowii.extractor.extractors

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import de.snowii.extractor.Extractor
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.MinecraftServer

class EnvironmentAttributes : Extractor.Extractor {
    override fun fileName(): String = "environment_attributes.json"

    override fun extract(server: MinecraftServer): JsonElement {
        val registry = BuiltInRegistries.ENVIRONMENT_ATTRIBUTE
        val attributes = JsonArray()
        for (attribute in registry) {
            val entry = JsonObject()
            entry.addProperty("id", registry.getId(attribute))
            entry.addProperty("name", registry.getKey(attribute)!!.path)
            entry.addProperty("type", BuiltInRegistries.ATTRIBUTE_TYPE.getKey(attribute.type())!!.path)
            entry.addProperty("syncable", attribute.isSyncable)
            entry.addProperty("positional", attribute.isPositional)
            entry.addProperty("spatially_interpolated", attribute.isSpatiallyInterpolated)
            attributes.add(entry)
        }
        return attributes
    }
}
