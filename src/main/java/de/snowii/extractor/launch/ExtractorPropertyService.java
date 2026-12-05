package de.snowii.extractor.launch;

import org.spongepowered.asm.service.IGlobalPropertyService;
import org.spongepowered.asm.service.IPropertyKey;

import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

public final class ExtractorPropertyService implements IGlobalPropertyService {
    private record Key(String name) implements IPropertyKey {
    }

    private static final Map<String, Object> PROPERTIES = new ConcurrentHashMap<>();

    @Override
    public IPropertyKey resolveKey(String name) {
        return new Key(name);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T getProperty(IPropertyKey key) {
        return (T) PROPERTIES.get(((Key) key).name());
    }

    @Override
    public void setProperty(IPropertyKey key, Object value) {
        PROPERTIES.put(((Key) key).name(), value);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T getProperty(IPropertyKey key, T defaultValue) {
        return (T) PROPERTIES.getOrDefault(((Key) key).name(), defaultValue);
    }

    @Override
    public String getPropertyString(IPropertyKey key, String defaultValue) {
        Object value = PROPERTIES.get(((Key) key).name());
        return value == null ? defaultValue : value.toString();
    }
}
