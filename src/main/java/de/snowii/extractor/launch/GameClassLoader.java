package de.snowii.extractor.launch;

import org.spongepowered.asm.mixin.transformer.IMixinTransformer;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;

public final class GameClassLoader extends URLClassLoader {
    private static final String[] SHARED_PREFIXES = {
            "java.", "javax.", "jdk.", "sun.", "org.w3c.", "org.xml.",
            "org.spongepowered.", "org.objectweb.asm.", "de.snowii.extractor.launch."
    };

    static {
        ClassLoader.registerAsParallelCapable();
    }

    private volatile IMixinTransformer transformer;

    public GameClassLoader(URL[] urls, ClassLoader parent) {
        super(urls, parent);
    }

    public void setTransformer(IMixinTransformer transformer) {
        this.transformer = transformer;
    }

    public boolean isLoaded(String name) {
        return findLoadedClass(name) != null;
    }

    public byte[] getRawClassBytes(String name) throws IOException {
        try (InputStream in = getResourceAsStream(name.replace('.', '/') + ".class")) {
            return in == null ? null : in.readAllBytes();
        }
    }

    private static boolean isShared(String name) {
        for (String prefix : SHARED_PREFIXES) {
            if (name.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        synchronized (getClassLoadingLock(name)) {
            Class<?> loaded = findLoadedClass(name);
            if (loaded == null) {
                if (isShared(name)) {
                    loaded = getParent().loadClass(name);
                } else {
                    try {
                        loaded = findClass(name);
                    } catch (ClassNotFoundException e) {
                        loaded = getParent().loadClass(name);
                    }
                }
            }
            if (resolve) {
                resolveClass(loaded);
            }
            return loaded;
        }
    }

    @Override
    protected Class<?> findClass(String name) throws ClassNotFoundException {
        URL url = findResource(name.replace('.', '/') + ".class");
        if (url == null) {
            throw new ClassNotFoundException(name);
        }
        byte[] bytes;
        try (InputStream in = url.openStream()) {
            bytes = in.readAllBytes();
        } catch (IOException e) {
            throw new ClassNotFoundException(name, e);
        }
        IMixinTransformer current = transformer;
        if (current != null) {
            bytes = current.transformClassBytes(name, name, bytes);
        }
        return defineClass(name, bytes, 0, bytes.length);
    }
}
