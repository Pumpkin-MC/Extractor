package de.snowii.extractor.extractors.non_registry

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import de.snowii.extractor.Extractor
import net.minecraft.server.MinecraftServer
import net.minecraft.util.CommonColors
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.component.FireworkExplosion
import net.minecraft.world.level.material.MapColor

class DyeColors : Extractor.Extractor {
    override fun fileName(): String {
        return "dye_colors.json"
    }

    override fun extract(server: MinecraftServer): JsonElement {
        val array = JsonArray()
        for (color in DyeColor.entries) {
            val json = JsonObject()
            json.addProperty("id", color.id)
            json.addProperty("name", color.getName())
            json.addProperty("map_color_id", MapColor.DYE_TO_DEFAULT_COLOR.pick(color).id)
            json.addProperty("terracotta_color_id", MapColor.DYE_TO_TERRACOTTA_COLOR.pick(color).id)
            json.addProperty("texture_diffuse_color", CommonColors.TEXTURE_TINT_COLORS.pick(color) and 0xFFFFFF)
            json.addProperty("firework_color", FireworkExplosion.defaultFireworkTint(color) and 0xFFFFFF)
            array.add(json)
        }
        return array
    }
}
