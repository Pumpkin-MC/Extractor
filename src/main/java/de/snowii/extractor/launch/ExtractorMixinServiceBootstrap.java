package de.snowii.extractor.launch;

import org.spongepowered.asm.service.IMixinServiceBootstrap;

public final class ExtractorMixinServiceBootstrap implements IMixinServiceBootstrap {
    @Override
    public String getName() {
        return "Extractor";
    }

    @Override
    public String getServiceClassName() {
        return ExtractorMixinService.class.getName();
    }

    @Override
    public void bootstrap() {
    }
}
