package de.snowii.extractor.launch;

import org.spongepowered.asm.launch.MixinBootstrap;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixins;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public final class Launch {
    private static volatile GameClassLoader gameLoader;

    private Launch() {
    }

    static GameClassLoader gameLoader() {
        return gameLoader;
    }

    public static void main(String[] args) throws Exception {
        Path eula = Path.of("eula.txt");
        if (!Files.exists(eula)) {
            Files.writeString(eula, "eula=true\n");
        }

        List<URL> urls = new ArrayList<>();
        Path mcDir = Path.of(System.getProperty("extractor.mc.dir"));
        urls.add(mcDir.resolve("server-widened.jar").toUri().toURL());
        try (Stream<Path> libs = Files.list(mcDir.resolve("libs"))) {
            for (Path lib : libs.filter(p -> p.toString().endsWith(".jar")).sorted().toList()) {
                urls.add(lib.toUri().toURL());
            }
        }
        for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
            urls.add(Path.of(entry).toUri().toURL());
        }

        GameClassLoader loader = new GameClassLoader(urls.toArray(new URL[0]), Launch.class.getClassLoader());
        gameLoader = loader;
        Thread.currentThread().setContextClassLoader(loader);

        MixinBootstrap.init();
        Mixins.addConfiguration("extractor.mixins.json");
        MixinEnvironment.init(MixinEnvironment.Phase.DEFAULT);
        Method gotoPhase = MixinEnvironment.class.getDeclaredMethod("gotoPhase", MixinEnvironment.Phase.class);
        gotoPhase.setAccessible(true);
        gotoPhase.invoke(null, MixinEnvironment.Phase.INIT);
        gotoPhase.invoke(null, MixinEnvironment.Phase.DEFAULT);

        Class<?> main = Class.forName("net.minecraft.server.Main", true, loader);
        try {
            main.getMethod("main", String[].class).invoke(null, (Object) new String[]{"--nogui"});
        } catch (ReflectiveOperationException e) {
            throw new IOException("Failed to start the server", e);
        }
    }
}
