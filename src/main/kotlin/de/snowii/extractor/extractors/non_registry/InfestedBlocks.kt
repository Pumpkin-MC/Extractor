package de.snowii.extractor.extractors.non_registry

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import de.snowii.extractor.Extractor
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.MinecraftServer
import net.minecraft.world.level.block.InfestedBlock

class InfestedBlocks : Extractor.Extractor {
    override fun fileName(): String = "infested_blocks.json"

    override fun extract(server: MinecraftServer): JsonElement {
        val blocks = BuiltInRegistries.BLOCK
        val hosts = JsonObject()
        for (block in blocks) {
            if (block is InfestedBlock) {
                hosts.addProperty(blocks.getKey(block).path, blocks.getKey(block.hostBlock).path)
            }
        }
        return hosts
    }
}
