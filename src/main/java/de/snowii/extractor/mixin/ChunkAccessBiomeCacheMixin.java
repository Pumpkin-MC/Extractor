package de.snowii.extractor.mixin;

import de.snowii.extractor.BiomeCacheReset;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ProtoChunk.class)
public abstract class ChunkAccessBiomeCacheMixin {

    @Inject(method = "fillNoiseBiomesFromNoise", at = @At("HEAD"))
    private void resetBiomeCacheForChunk(PalettedContainerFactory containerFactory, NoiseBiomeResolver biomeResolver, CallbackInfo ci) {
        if (biomeResolver instanceof MultiNoiseBiomeSource) {
            BiomeCacheReset.markNeeded();
        }
    }
}
