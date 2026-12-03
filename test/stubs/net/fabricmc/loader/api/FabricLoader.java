package net.fabricmc.loader.api;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

/** Test stand-in for Fabric Loader: only what PackDefaultsPreLaunch uses. */
public class FabricLoader {
    public static FabricLoader instance = new FabricLoader();

    public Path gameDir;
    public final Set<String> loadedMods = new HashSet<>();

    public static FabricLoader getInstance() {
        return instance;
    }

    public Path getGameDir() {
        return this.gameDir;
    }

    public Path getConfigDir() {
        return this.gameDir.resolve("config");
    }

    public boolean isModLoaded(String id) {
        return this.loadedMods.contains(id);
    }
}
