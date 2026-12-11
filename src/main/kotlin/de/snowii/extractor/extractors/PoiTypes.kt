package de.snowii.extractor.extractors

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import de.snowii.extractor.Extractor
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.server.MinecraftServer
import net.minecraft.world.level.block.Block

class PoiTypes : Extractor.Extractor {
    override fun fileName(): String {
        return "poi_types.json"
    }

    override fun extract(server: MinecraftServer): JsonElement {
        val json = JsonObject()
        val registry = server.registryAccess().lookupOrThrow(Registries.POINT_OF_INTEREST_TYPE)
        for (holder in registry.listElements()) {
            val poi = holder.value()
            val poiJson = JsonObject()
            poiJson.addProperty("id", registry.getId(poi))
            poiJson.addProperty("max_tickets", poi.maxTickets())
            poiJson.addProperty("valid_range", poi.validRange())

            val blocks = JsonArray()
            poi.matchingStates()
                .map { BuiltInRegistries.BLOCK.getKey(it.block).toString() }
                .distinct()
                .sorted()
                .forEach(blocks::add)
            poiJson.add("blocks", blocks)

            val stateIds = JsonArray()
            poi.matchingStates().map(Block::getId).sorted().forEach(stateIds::add)
            poiJson.add("state_ids", stateIds)

            json.add(holder.key().identifier().path, poiJson)
        }
        return json
    }
}
