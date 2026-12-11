package de.snowii.extractor.extractors.non_registry

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import de.snowii.extractor.Extractor
import net.minecraft.SharedConstants
import net.minecraft.server.MinecraftServer
import net.minecraft.server.packs.PackType

class GameVersion : Extractor.Extractor {
    override fun fileName(): String {
        return "game_version.json"
    }

    override fun extract(server: MinecraftServer): JsonElement {
        val version = SharedConstants.getCurrentVersion()
        val json = JsonObject()
        json.addProperty("id", version.id())
        json.addProperty("name", version.name())
        json.addProperty("world_version", version.dataVersion().version())
        json.addProperty("series", version.dataVersion().series())
        json.addProperty("protocol_version", version.protocolVersion())
        json.addProperty("stable", version.stable())
        val dataPack = version.packVersion(PackType.SERVER_DATA)
        json.addProperty("data_pack_major", dataPack.major())
        json.addProperty("data_pack_minor", dataPack.minor())
        val resourcePack = version.packVersion(PackType.CLIENT_RESOURCES)
        json.addProperty("resource_pack_major", resourcePack.major())
        json.addProperty("resource_pack_minor", resourcePack.minor())
        return json
    }
}
