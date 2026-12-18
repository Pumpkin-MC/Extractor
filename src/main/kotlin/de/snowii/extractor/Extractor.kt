package de.snowii.extractor

import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import de.snowii.extractor.extractors.*
import de.snowii.extractor.extractors.non_registry.*
import net.minecraft.server.MinecraftServer
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.io.FileWriter
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.system.measureTimeMillis


class Extractor {
    private val modID: String = "pumpkin_extractor"
    private val logger: Logger = LoggerFactory.getLogger(modID)

    fun run(server: MinecraftServer) {
        logger.info("Starting Pumpkin Extractor")

        val extractors = arrayOf(
            Effect(),
            Potion(),
            Sounds(),
            BiomeMixerTest(),
            WorldEvent(),
            ScoreboardDisplaySlot(),
            Particles(),
            ParticleOptions(),
            EntityAttributes(),
            EnvironmentAttributes(),
            ChunkStatus(),
            EntityStatuses(),
            SoundCategory(),
            EntityPose(),
            GameEvent(),
            PositionSourceTypes(),
            GameRules(),
            Packets(),
            Screens(),
            MetaDataType(),
            TrackedData(),
            Entities(),
            Items(),
            DataComponent(),
            Blocks(),
            BlockSetTypes(),
            WoodTypes(),
            MultiNoise(),
            MultiNoise().Sample(),
            Translations(),
            DensityFunctions().Tests(),
            Fluids(),
            Properties(),
            FlowerPotTransformation(),
            InfestedBlocks(),
            SuspiciousEffects(),
            CommandRegistries(),
            PoiTypes(),
            GameVersion(),
            VillagerData(),
            CustomStats(),
            Stats(),
            SlotRanges(),
            MapColors(),
            MapDecorations(),
            DyeColors(),
            EntityVariants(),
            ChunkDumpTests.NoiseDump(
                "no_blend_no_beard_0_0.chunk",
                0,
                0,
                0,
                arrayListOf("Interpolated", "CacheOnce", "FlatCache", "Cache2D")
            ),
            ChunkDumpTests.NoiseDump(
                "no_blend_no_beard_7_4.chunk",
                0,
                7,
                4,
                arrayListOf("Interpolated", "CacheOnce", "FlatCache", "Cache2D")
            ),
            ChunkDumpTests.NoiseDump(
                "no_blend_no_beard_only_cell_cache_0_0.chunk",
                0,
                0,
                0,
                ArrayList()
            ),
            ChunkDumpTests.NoiseDump(
                "no_blend_no_beard_only_cell_cache_flat_cache_0_0.chunk",
                0,
                0,
                0,
                arrayListOf("FlatCache")
            ),
            ChunkDumpTests.NoiseDump(
                "no_blend_no_beard_only_cell_cache_interpolated_0_0.chunk",
                0,
                0,
                0,
                arrayListOf("Interpolated")
            ),
            ChunkDumpTests.NoiseDump(
                "no_blend_no_beard_only_cell_cache_once_cache_0_0.chunk",
                0,
                0,
                0,
                arrayListOf("CacheOnce")
            ),
            ChunkDumpTests.NoiseDump(
                "no_blend_no_beard_-595_544.chunk",
                0,
                -595,
                544,
                arrayListOf("Interpolated", "CacheOnce", "FlatCache", "Cache2D")
            ),
            ChunkDumpTests.NoiseDump(
                "no_blend_no_beard_-119_183.chunk",
                0,
                -119,
                183,
                arrayListOf("Interpolated", "CacheOnce", "FlatCache", "Cache2D")
            ),
            ChunkDumpTests.NoiseDump(
                "no_blend_no_beard_13579_-6_11.chunk",
                13579,
                -6,
                11,
                arrayListOf("Interpolated", "CacheOnce", "FlatCache", "Cache2D")
            ),
            ChunkDumpTests.NoiseDump(
                "no_blend_no_beard_13579_-2_15.chunk",
                13579,
                -2,
                15,
                arrayListOf("Interpolated", "CacheOnce", "FlatCache", "Cache2D")
            ),
            ChunkDumpTests.NoiseDump(
                "no_blend_no_beard_13579_-7_9.chunk",
                13579,
                -7,
                9,
                arrayListOf("Interpolated", "CacheOnce", "FlatCache", "Cache2D")
            ),
            ChunkDumpTests.NoiseDump(
                "nether_no_blend_no_beard_0_0.chunk",
                0,
                0,
                0,
                arrayListOf("Interpolated", "CacheOnce", "FlatCache", "Cache2D"),
                "nether"
            ),
            ChunkDumpTests.NoiseDump(
                "nether_no_blend_no_beard_7_4.chunk",
                0,
                7,
                4,
                arrayListOf("Interpolated", "CacheOnce", "FlatCache", "Cache2D"),
                "nether"
            ),
            ChunkDumpTests.NoiseDump(
                "end_no_blend_no_beard_0_0.chunk",
                0,
                0,
                0,
                arrayListOf("Interpolated", "CacheOnce", "FlatCache", "Cache2D"),
                "end"
            ),
            ChunkDumpTests.NoiseDump(
                "end_no_blend_no_beard_7_4.chunk",
                0,
                7,
                4,
                arrayListOf("Interpolated", "CacheOnce", "FlatCache", "Cache2D"),
                "end"
            ),
            BiomeDumpTests(),
            BiomeDumpTests().MultiNoiseBiomeSourceTest(),
            ChunkDumpTests.SurfaceDump("no_blend_no_beard_surface_0_0.chunk", 0, 0, 0),
            ChunkDumpTests.SurfaceDump("no_blend_no_beard_surface_7_4.chunk", 0, 7, 4),
            ChunkDumpTests.SurfaceDump("no_blend_no_beard_surface_badlands_-595_544.chunk", 0, -595, 544),
            ChunkDumpTests.SurfaceDump("no_blend_no_beard_surface_frozen_ocean_-119_183.chunk", 0, -119, 183),
            ChunkDumpTests.SurfaceDump("no_blend_no_beard_surface_13579_-6_11.chunk", 13579, -6, 11),
            ChunkDumpTests.SurfaceDump("no_blend_no_beard_surface_13579_-2_15.chunk", 13579, -2, 15),
            ChunkDumpTests.SurfaceDump("no_blend_no_beard_surface_13579_-7_9.chunk", 13579, -7, 9),
            ChunkDumpTests.SurfaceDump("nether_surface_no_blend_no_beard_0_0.chunk", 0, 0, 0, "nether"),
            ChunkDumpTests.SurfaceDump("nether_surface_no_blend_no_beard_7_4.chunk", 0, 7, 4, "nether"),
            ChunkDumpTests.SurfaceDump("end_surface_no_blend_no_beard_0_0.chunk", 0, 0, 0, "end"),
            ChunkDumpTests.SurfaceDump("end_surface_no_blend_no_beard_7_4.chunk", 0, 7, 4, "end"),
            ChunkDumpTests.CarverDump("no_blend_no_beard_carvers_0_0.chunk", 0, 0, 0),
            ChunkDumpTests.CarverDump("no_blend_no_beard_carvers_7_4.chunk", 0, 7, 4),
            ChunkDumpTests.CarverDump("nether_carvers_no_blend_no_beard_0_0.chunk", 0, 0, 0, "nether"),
            ChunkDumpTests.CarverDump("nether_carvers_no_blend_no_beard_7_4.chunk", 0, 7, 4, "nether"),
            // Superseded by AreaStructuresDump and ChunkStageParityDump:
            // ChunkDumpTests.GridNoiseDump(),
            // ChunkDumpTests.GridSurfaceDump(),
            // ChunkDumpTests.GridCarverDump(),
            // ChunkDumpTests.GridFeaturesDump(),
            // ChunkDumpTests.GridFeaturesDump(dimension = "nether"),
            // ChunkDumpTests.GridFeaturesDump(dimension = "end"),
            BiomeDumpTests.GridBiomeDump(),
            ChunkStageParityDump(dimension = "overworld"),
            // ChunkStageParityDump(dimension = "nether"),
            // ChunkStageParityDump(dimension = "end"),
            // StructureStarts(),
            // BiomeHashes()
        )

        val outputDirectory: Path
        try {
            outputDirectory = Files.createDirectories(Paths.get("pumpkin_extractor_output"))
        } catch (e: IOException) {
            logger.info("Failed to create output directory.", e)
            return
        }

        val gson = GsonBuilder().disableHtmlEscaping().create()
        val prettyGson = GsonBuilder().disableHtmlEscaping().setPrettyPrinting().create()
        val timeInMillis = measureTimeMillis {
            val testsDirectory = Files.createDirectories(outputDirectory.resolve("tests"))

            for (ext in extractors) {
                try {
                    val filename = ext.fileName()
                    val out = if (ext.isTest()) testsDirectory.resolve(filename) else outputDirectory.resolve(filename)

                    val fileWriter = FileWriter(out.toFile(), StandardCharsets.UTF_8)
                    (if (ext.prettyPrint()) prettyGson else gson).toJson(ext.extract(server), fileWriter)
                    fileWriter.close()
                    logger.info("Wrote " + out.toAbsolutePath())
                } catch (e: java.lang.Exception) {
                    logger.error(("Extractor for \"" + ext.fileName()) + "\" failed.", e)
                }
            }
        }
        logger.info("Done, took ${timeInMillis}ms")
        server.halt(false)
    }

    interface Extractor {
        fun fileName(): String

        @Throws(Exception::class)
        fun extract(server: MinecraftServer): JsonElement

        // Mark extractors that are test/dump outputs so they can be exported into a separate folder
        fun isTest(): Boolean = false

        // Write the output on multiple lines, for files that are read and diffed by hand
        fun prettyPrint(): Boolean = false
    }
}
