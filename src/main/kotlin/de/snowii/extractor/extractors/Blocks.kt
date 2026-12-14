package de.snowii.extractor.extractors

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import de.snowii.extractor.Extractor
import de.snowii.extractor.extractors.non_registry.BlockSetTypes
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.Holder
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.server.MinecraftServer
import net.minecraft.sounds.SoundEvent
import net.minecraft.tags.BlockTags
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.level.EmptyBlockGetter
import net.minecraft.world.level.block.BasePressurePlateBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.ButtonBlock
import net.minecraft.world.level.block.DoorBlock
import net.minecraft.world.level.block.DropExperienceBlock
import net.minecraft.world.level.block.FenceGateBlock
import net.minecraft.world.level.block.FireBlock
import net.minecraft.world.level.block.SignBlock
import net.minecraft.world.level.block.SupportType
import net.minecraft.world.level.block.TrapDoorBlock
import net.minecraft.world.level.block.sounds.BlockSoundSet
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.BlockSetType
import net.minecraft.world.level.block.state.properties.WoodType
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.shapes.CollisionContext
import java.util.*

class Blocks : Extractor.Extractor {

    companion object {
        private const val AIR               : Int = 1 shl 0
        private const val BURNABLE          : Int = 1 shl 1
        private const val TOOL_REQUIRED     : Int = 1 shl 2
        private const val SIDED_TRANSPARENCY: Int = 1 shl 3
        private const val REPLACEABLE       : Int = 1 shl 4
        private const val IS_LIQUID         : Int = 1 shl 5
        private const val IS_SOLID          : Int = 1 shl 6
        private const val IS_FULL_CUBE      : Int = 1 shl 7
        private const val IS_SOLID_BLOCK    : Int = 1 shl 8
        private const val HAS_RANDOM_TICKS  : Int = 1 shl 9
        private const val IS_SOLID_RENDER   : Int = 1 shl 10
        private const val CAN_OCCLUDE       : Int = 1 shl 11
        private const val HAS_ANALOG_OUTPUT_SIGNAL: Int = 1 shl 12
        private const val USE_SHAPE_FOR_LIGHT_OCCLUSION: Int = 1 shl 13

        private const val DOWN_SIDE_SOLID   : Int = 1 shl 0
        private const val UP_SIDE_SOLID     : Int = 1 shl 1
        private const val NORTH_SIDE_SOLID  : Int = 1 shl 2
        private const val SOUTH_SIDE_SOLID  : Int = 1 shl 3
        private const val WEST_SIDE_SOLID   : Int = 1 shl 4
        private const val EAST_SIDE_SOLID   : Int = 1 shl 5
        private const val DOWN_CENTER_SOLID : Int = 1 shl 6
        private const val UP_CENTER_SOLID   : Int = 1 shl 7
    }

    override fun fileName(): String = "blocks.json"

    // Some block classes keep their BlockSetType or WoodType in a private field.
    private fun <T> readPrivateField(block: Block, declaringClass: Class<*>, name: String): T {
        val field = declaringClass.getDeclaredField(name)
        field.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        return field.get(block) as T
    }

    // The type comes from the block constructor, not from the block name.
    private fun addBlockTypes(block: Block, blockJson: JsonObject) {
        when (block) {
            is DoorBlock -> blockJson.addProperty("block_set_type", BlockSetTypes.nameOf(block.type()))
            is TrapDoorBlock -> blockJson.addProperty(
                "block_set_type",
                BlockSetTypes.nameOf(readPrivateField<BlockSetType>(block, TrapDoorBlock::class.java, "type"))
            )
            is ButtonBlock -> blockJson.addProperty(
                "block_set_type",
                BlockSetTypes.nameOf(readPrivateField<BlockSetType>(block, ButtonBlock::class.java, "type"))
            )
            is BasePressurePlateBlock -> blockJson.addProperty(
                "block_set_type",
                BlockSetTypes.nameOf(readPrivateField<BlockSetType>(block, BasePressurePlateBlock::class.java, "type"))
            )
            is FenceGateBlock -> blockJson.addProperty(
                "wood_type",
                readPrivateField<WoodType>(block, FenceGateBlock::class.java, "type").name()
            )
            is SignBlock -> blockJson.addProperty("wood_type", block.type().name())
        }
    }

    private fun getFlammableData(): Map<Block, Pair<Int, Int>> {
        val flammableData = mutableMapOf<Block, Pair<Int, Int>>()
        val fireBlock = Blocks.FIRE as FireBlock
        for (block in BuiltInRegistries.BLOCK) {
            val defaultState = block.defaultBlockState()
            val spreadChance = fireBlock.getIgniteOdds(defaultState)
            val burnChance = fireBlock.getBurnOdds(defaultState)
            if (spreadChance > 0 || burnChance > 0) {
                flammableData[block] = Pair(spreadChance, burnChance)
            }
        }
        return flammableData
    }

    private fun getShapeOffsetData(block: Block): JsonObject? {
        val state = block.defaultBlockState()
        if (!state.hasOffsetFunction()) {
            return null
        }

        val maxHorizontal = block.maxHorizontalOffset
        val maxVertical = block.maxVerticalOffset
        val originOffset = state.getOffset(BlockPos.ZERO)
        val offsetType = when (originOffset.y) {
            0.0 -> "xz"
            -maxVertical.toDouble() -> "xyz"
            else -> error("Unknown shape offset function for $block")
        }

        return JsonObject().apply {
            addProperty("type", offsetType)
            addProperty("max_horizontal", maxHorizontal)
            addProperty("max_vertical", maxVertical)
        }
    }

    private fun classifySpawnFloorPredicate(block: Block): String? {
        val states = block.stateDefinition.getPossibleStates()
        var differsFromDefault = false
        var never = true
        var always = true
        var ocelotOrParrot = true
        var polarBear = true
        var fireImmune = true

        for (state in states) {
            val defaultAllowed = isDefaultSpawnFloor(state)
            for (entity in BuiltInRegistries.ENTITY_TYPE) {
                val actual = state.isValidSpawn(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, entity)
                if (actual != defaultAllowed) {
                    differsFromDefault = true
                }
                if (actual) never = false else always = false
                val ocelotOrParrotExpected =
                    entity === EntityTypes.OCELOT || entity === EntityTypes.PARROT
                if (actual != ocelotOrParrotExpected) {
                    ocelotOrParrot = false
                }
                if (actual != (entity === EntityTypes.POLAR_BEAR)) {
                    polarBear = false
                }
                if (actual != entity.fireImmune()) {
                    fireImmune = false
                }
            }
        }

        if (!differsFromDefault) {
            return null
        }

        return when {
            never -> "never"
            always -> "always"
            ocelotOrParrot -> "ocelot_or_parrot"
            polarBear -> "polar_bear"
            fireImmune -> "fire_immune"
            else -> error(
                "Unrecognized spawn floor predicate for ${BuiltInRegistries.BLOCK.getKey(block)}"
            )
        }
    }

    private fun isDefaultSpawnFloor(state: BlockState): Boolean {
        return state.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP)
            && state.lightEmission < 14
    }

    // Predicates that need a level (closed shulker box) match the default here and are
    // left to the server.
    private fun classifySuffocationPredicate(block: Block): String? {
        var differsFromDefault = false
        var never = true
        var always = true

        for (state in block.stateDefinition.getPossibleStates()) {
            val actual = state.isSuffocating(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)
            if (actual != isDefaultSuffocating(state)) {
                differsFromDefault = true
            }
            if (actual) never = false else always = false
        }

        if (!differsFromDefault) {
            return null
        }

        return when {
            never -> "never"
            always -> "always"
            else -> error(
                "Unrecognized suffocation predicate for ${BuiltInRegistries.BLOCK.getKey(block)}"
            )
        }
    }

    private fun isDefaultSuffocating(state: BlockState): Boolean {
        return state.`is`(BlockTags.CAUSES_SUFFOCATION)
            && state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)
    }

    override fun extract(server: MinecraftServer): JsonElement {
        val topLevelJson = JsonObject()
        val blocksJson = JsonArray()
        val shapes: LinkedHashMap<AABB, Int> = LinkedHashMap()
        val soundTypes: LinkedHashMap<ResourceKey<BlockSoundSet>, Int> = LinkedHashMap()
        val flammableData = getFlammableData()

        for (block in BuiltInRegistries.BLOCK) {
            val blockJson = JsonObject()
            val blockId = BuiltInRegistries.BLOCK.getKey(block)
            val defaultState = block.defaultBlockState()
            val hardness = defaultState.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)

            blockJson.addProperty("id", BuiltInRegistries.BLOCK.getId(block))
            blockJson.addProperty("name", blockId.path)
            blockJson.addProperty("translation_key", block.descriptionId)
            blockJson.addProperty("slipperiness", block.friction)
            blockJson.addProperty("velocity_multiplier", block.speedFactor)
            blockJson.addProperty("jump_velocity_multiplier", block.jumpFactor)
            blockJson.addProperty("bounce_restitution", block.bounceRestitution)
            blockJson.addProperty("fall_distance_reduction", block.fallDistanceReduction)
            blockJson.addProperty("hardness", hardness)
            blockJson.addProperty("blast_resistance", block.explosionResistance)
            blockJson.addProperty("map_color", block.defaultMapColor().id)
            blockJson.addProperty("item_id", BuiltInRegistries.ITEM.getId(block.asItem()))
            block.lootTable.orElse(null)?.let { key ->
                blockJson.addProperty("loot_table", key.identifier().toString())
            }

            addBlockTypes(block, blockJson)

            getShapeOffsetData(block)?.let {
                blockJson.add("shape_offset", it)
            }

            flammableData[block]?.let { (spreadChance, burnChance) ->
                val flammableJson = JsonObject()
                flammableJson.addProperty("spread_chance", spreadChance)
                flammableJson.addProperty("burn_chance", burnChance)
                blockJson.add("flammable", flammableJson)
            }

            if (block is DropExperienceBlock) {
                val xpRangeField = DropExperienceBlock::class.java.getDeclaredField("xpRange")
                xpRangeField.isAccessible = true
                val xpRange = xpRangeField.get(block) as net.minecraft.util.valueproviders.IntProvider
                val min = xpRange.minInclusive()
                val max = xpRange.maxInclusive()
                val provider: JsonElement = if (min == max) {
                    JsonPrimitive(min)
                } else {
                    JsonObject().apply {
                        addProperty("type", "minecraft:uniform")
                        addProperty("min_inclusive", min)
                        addProperty("max_inclusive", max)
                    }
                }
                val xpJson = JsonObject()
                xpJson.add("experience", provider)
                blockJson.add("experience", xpJson)
            }

            classifySpawnFloorPredicate(block)?.let { predicate ->
                blockJson.addProperty("spawn_floor_predicate", predicate)
            }

            classifySuffocationPredicate(block)?.let { predicate ->
                blockJson.addProperty("suffocation_predicate", predicate)
            }

            val propsJson = JsonArray()
            for (prop in block.stateDefinition.properties) {
                propsJson.add(prop.hashCode())
            }
            blockJson.add("properties", propsJson)
            blockJson.addProperty("default_state_id", Block.getId(defaultState))

            val blockFlags = blockFlagsOf(defaultState)
            val instrument = defaultState.instrument().serializedName
            val pistonBehavior = defaultState.pistonPushReaction.name
            val blockSoundType = defaultState.sounds
                .map { soundTypes.getOrPut(it) { soundTypes.size } }
                .orElse(null)
            val blockEntityType = blockEntityTypeOf(defaultState)

            blockJson.addProperty("block_flags", blockFlags and 0xFFFF)
            blockJson.addProperty("instrument", instrument)
            blockJson.addProperty("piston_behavior", pistonBehavior)
            if (blockSoundType != null) {
                blockJson.addProperty("sound_type", blockSoundType)
            }
            if (blockEntityType != null) {
                blockJson.addProperty("block_entity_type", blockEntityType)
            }

            val statesJson = JsonArray()
            for (state in block.stateDefinition.getPossibleStates()) {
                check(blockFlagsOf(state) == blockFlags) { "block_flags varies across states of $blockId" }
                check(state.instrument().serializedName == instrument) { "instrument varies across states of $blockId" }
                check(state.pistonPushReaction.name == pistonBehavior) { "piston_behavior varies across states of $blockId" }
                check(state.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) == hardness) {
                    "hardness varies across states of $blockId"
                }
                check(blockEntityTypeOf(state) == blockEntityType) {
                    "block_entity_type varies across states of $blockId"
                }

                val stateJson = JsonObject()
                var stateFlags = 0
                var sideFlags = 0
                var faceOcclusionFlags = 0

                // ?, not sure if this is right
                if (state.propagatesSkylightDown()) stateFlags = stateFlags or SIDED_TRANSPARENCY
                if (!state.fluidState.isEmpty) stateFlags = stateFlags or IS_LIQUID
                if (state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) stateFlags = stateFlags or IS_FULL_CUBE
                if (state.isRedstoneConductor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) stateFlags = stateFlags or IS_SOLID_BLOCK
                if (state.isRandomlyTicking) stateFlags = stateFlags or HAS_RANDOM_TICKS
                if (state.isSolidRender) stateFlags = stateFlags or IS_SOLID_RENDER
                if (state.useShapeForLightOcclusion()) stateFlags = stateFlags or USE_SHAPE_FOR_LIGHT_OCCLUSION

                Direction.entries.forEach { dir ->
                    if (state.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, dir)) {
                        sideFlags = when(dir) {
                            Direction.DOWN -> sideFlags or DOWN_SIDE_SOLID
                            Direction.UP -> sideFlags or UP_SIDE_SOLID
                            Direction.NORTH -> sideFlags or NORTH_SIDE_SOLID
                            Direction.SOUTH -> sideFlags or SOUTH_SIDE_SOLID
                            Direction.WEST -> sideFlags or WEST_SIDE_SOLID
                            Direction.EAST -> sideFlags or EAST_SIDE_SOLID
                        }
                    }
                }

                Direction.entries.forEach { dir ->
                    if (Block.isShapeFullBlock(state.getFaceOcclusionShape(dir))) {
                        faceOcclusionFlags = faceOcclusionFlags or (1 shl dir.ordinal)
                    }
                }

                if (state.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.DOWN, SupportType.CENTER)) sideFlags = sideFlags or DOWN_CENTER_SOLID
                if (state.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP, SupportType.CENTER)) sideFlags = sideFlags or UP_CENTER_SOLID

                stateJson.addProperty("id", Block.getId(state))
                stateJson.addProperty("state_flags", stateFlags and 0xFFFF)
                stateJson.addProperty("side_flags", sideFlags and 0xFF)
                stateJson.addProperty("face_occlusion_flags", faceOcclusionFlags)
                stateJson.addProperty("luminance", state.lightEmission)
                stateJson.addProperty("opacity", state.lightDampening)

                val stateSoundType = state.sounds
                    .map { soundTypes.getOrPut(it) { soundTypes.size } }
                    .orElse(null)
                check(!(stateSoundType == null && blockSoundType != null)) {
                    "state of $blockId has no sound_type while default state has $blockSoundType"
                }
                if (stateSoundType != null && stateSoundType != blockSoundType) {
                    stateJson.addProperty("sound_type", stateSoundType)
                }

                val collisionShapes = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).toAabbs()
                val collisionIdxs = JsonArray()
                for (box in collisionShapes) {
                    collisionIdxs.add(shapes.getOrPut(box) { shapes.size })
                }
                stateJson.add("collision_shapes", collisionIdxs)

                val outlineShapes = state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).toAabbs()
                val outlineIdxs = JsonArray()
                for (box in outlineShapes) {
                    outlineIdxs.add(shapes.getOrPut(box) { shapes.size })
                }
                stateJson.add("outline_shapes", outlineIdxs)

                val supportShapes = state.getBlockSupportShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).toAabbs()
                val supportIdxs = JsonArray()
                for (box in supportShapes) {
                    supportIdxs.add(shapes.getOrPut(box) { shapes.size })
                }
                stateJson.add("support_shapes", supportIdxs)

                val occlusionShapes = state.getOcclusionShape().toAabbs()
                val occlusionIdxs = JsonArray()
                for (box in occlusionShapes) {
                    occlusionIdxs.add(shapes.getOrPut(box) { shapes.size })
                }
                stateJson.add("occlusion_shapes", occlusionIdxs)

                val interactionShapes = state.getInteractionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).toAabbs()
                val interactionIdxs = JsonArray()
                for (box in interactionShapes) {
                    interactionIdxs.add(shapes.getOrPut(box) { shapes.size })
                }
                stateJson.add("interaction_shapes", interactionIdxs)

                val visualShapes = state.getVisualShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, CollisionContext.empty()).toAabbs()
                val visualIdxs = JsonArray()
                for (box in visualShapes) {
                    visualIdxs.add(shapes.getOrPut(box) { shapes.size })
                }
                stateJson.add("visual_shapes", visualIdxs)

                statesJson.add(stateJson)
            }
            blockJson.add("states", statesJson)
            blocksJson.add(blockJson)
        }

        val blockEntitiesJson = JsonArray()
        BuiltInRegistries.BLOCK_ENTITY_TYPE.forEach { be ->
            blockEntitiesJson.add(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be)!!.path)
        }

        val shapesJson = JsonArray()
        for (shape in shapes.keys) {
            val shapeJson = JsonObject()
            shapeJson.add("min", JsonArray().apply { add(shape.minX); add(shape.minY); add(shape.minZ) })
            shapeJson.add("max", JsonArray().apply { add(shape.maxX); add(shape.maxY); add(shape.maxZ) })
            shapesJson.add(shapeJson)
        }

        val soundTypesJson = JsonArray()
        val soundSets = server.registryAccess().lookupOrThrow(Registries.BLOCK_SOUND_SET)
        for (key in soundTypes.keys) {
            val soundType = soundSets.getValueOrThrow(key)
            val soundTypeJson = JsonObject()
            soundTypeJson.addProperty("name", key.identifier().toString())
            soundTypeJson.addProperty("volume", soundType.volume())
            soundTypeJson.addProperty("pitch", soundType.pitch())
            soundType.breakSound().ifPresent { soundTypeJson.addProperty("break_sound", it.value().location().path) }
            soundType.stepSound().ifPresent { soundTypeJson.addProperty("step_sound", it.value().location().path) }
            soundType.placeSound().ifPresent { soundTypeJson.addProperty("place_sound", it.value().location().path) }
            soundType.hitSound().ifPresent { soundTypeJson.addProperty("hit_sound", it.value().location().path) }
            soundType.fallSound().ifPresent { soundTypeJson.addProperty("fall_sound", it.value().location().path) }
            soundTypesJson.add(soundTypeJson)
        }

        topLevelJson.add("block_entity_types", blockEntitiesJson)
        topLevelJson.add("shapes", shapesJson)
        topLevelJson.add("sound_types", soundTypesJson)
        topLevelJson.add("blocks", blocksJson)

        return topLevelJson
    }

    private fun blockFlagsOf(state: BlockState): Int {
        var flags = 0
        if (state.isAir) flags = flags or AIR
        if (state.ignitedByLava()) flags = flags or BURNABLE
        if (state.requiresCorrectToolForDrops()) flags = flags or TOOL_REQUIRED
        if (state.canBeReplaced()) flags = flags or REPLACEABLE
        if (state.isSolid) flags = flags or IS_SOLID
        if (state.canOcclude()) flags = flags or CAN_OCCLUDE
        if (state.hasAnalogOutputSignal()) flags = flags or HAS_ANALOG_OUTPUT_SIGNAL
        return flags
    }

    private fun blockEntityTypeOf(state: BlockState): Int? {
        for (beType in BuiltInRegistries.BLOCK_ENTITY_TYPE) {
            if (beType.isValid(state)) {
                return BuiltInRegistries.BLOCK_ENTITY_TYPE.getId(beType)
            }
        }
        return null
    }

    private fun soundName(sound: SoundEvent): String =
        BuiltInRegistries.SOUND_EVENT.getKey(sound)?.path ?: error("Unregistered block sound ${sound.location()}")

    private fun <K, V> MutableMap<K, V>.getOrPut(key: K, defaultValue: () -> V): V {
        return this[key] ?: defaultValue().also { this[key] = it }
    }
}
