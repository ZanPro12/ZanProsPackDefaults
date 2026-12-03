package com.zanpro.packdefaults;

import java.io.IOException;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

public class PackDefaultsPreLaunch implements PreLaunchEntrypoint {
    public void onPreLaunch() {
        FabricLoader loader = FabricLoader.getInstance();
        Path configDir = loader.getConfigDir();
        AppliedDefaults applied = AppliedDefaults.load(configDir);
        boolean changed = false;

        for (PackDefaults.KeyDefault keyDefault : PackDefaults.KEY_DEFAULTS) {
            if (!applied.isApplied(keyDefault.id()) && loader.isModLoaded(keyDefault.modId())) {
                Path optionsTxt = loader.getGameDir().resolve("options.txt");

                try {
                    TextFileEdits.Result result = TextFileEdits.migrateOptionsKey(
                        optionsTxt, keyDefault.keyMapping(), keyDefault.oldDefault(), keyDefault.newDefault()
                    );
                    PackDefaults.LOGGER
                        .info(
                            "{} in options.txt: {}",
                            keyDefault.keyMapping(),
                            result == TextFileEdits.Result.CHANGED
                                ? "changed from " + keyDefault.oldDefault() + " to " + keyDefault.newDefault()
                                : describe(result)
                        );
                    applied.markApplied(keyDefault.id());
                    changed = true;
                } catch (IOException e) {
                    PackDefaults.LOGGER.warn("Could not update {} in {}", new Object[]{keyDefault.keyMapping(), optionsTxt, e});
                }
            }
        }

        for (PackDefaults.TomlBooleanDefault tomlDefault : PackDefaults.TOML_DEFAULTS) {
            if (!applied.isApplied(tomlDefault.id()) && loader.isModLoaded(tomlDefault.modId())) {
                Path tomlFile = configDir.resolve(tomlDefault.fileName());

                try {
                    TextFileEdits.Result result = TextFileEdits.setBoolean(tomlFile, tomlDefault.section(), tomlDefault.key(), tomlDefault.from(), tomlDefault.to());
                    PackDefaults.LOGGER
                        .info(
                            "{} in {}: {}",
                            new Object[]{
                                tomlDefault.describeKey(),
                                tomlDefault.fileName(),
                                result != TextFileEdits.Result.LEFT_ALONE
                                        && result != TextFileEdits.Result.NO_FILE
                                        && result != TextFileEdits.Result.NOT_PRESENT
                                    ? describe(result) + ", now " + tomlDefault.to()
                                    : describe(result)
                            }
                        );
                    applied.markApplied(tomlDefault.id());
                    changed = true;
                } catch (IOException e) {
                    PackDefaults.LOGGER.warn("Could not update {} in {}", new Object[]{tomlDefault.describeKey(), tomlFile, e});
                }
            }
        }

        if (changed) {
            applied.save();
        }
    }

    private static String describe(TextFileEdits.Result result) {
        return switch (result) {
            case CHANGED -> "changed";
            case CREATED -> "file created with this setting";
            case ADDED -> "setting added";
            case LEFT_ALONE -> "already set to something else, left alone";
            case NO_FILE -> "doesn't exist yet, the new default applies";
            case NOT_PRESENT -> "not saved yet, the new default applies";
        };
    }
}
