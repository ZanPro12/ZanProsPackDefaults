package com.zanpro.packdefaults;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class AppliedDefaults {
    private static final String FILE_NAME = "zanpros_pack_defaults.properties";
    private static final String HEADER = "ZanPro's Pack Defaults: one-time changes already made for this player.\nDelete a line (or this file) to apply that change again on the next launch.";
    private final Path file;
    private final Properties properties = new Properties();

    private AppliedDefaults(Path file) {
        this.file = file;
    }

    public static AppliedDefaults load(Path configDir) {
        AppliedDefaults applied = new AppliedDefaults(configDir.resolve("zanpros_pack_defaults.properties"));
        if (Files.isRegularFile(applied.file)) {
            try (Reader reader = Files.newBufferedReader(applied.file, StandardCharsets.UTF_8)) {
                applied.properties.load(reader);
            } catch (IOException e) {
                PackDefaults.LOGGER.warn("Could not read {}; one-time changes may be applied again", applied.file, e);
            }
        }

        return applied;
    }

    public boolean isApplied(String id) {
        return Boolean.parseBoolean(this.properties.getProperty(id));
    }

    public void markApplied(String id) {
        this.properties.setProperty(id, "true");
    }

    public void save() {
        try {
            Files.createDirectories(this.file.getParent());

            try (Writer writer = Files.newBufferedWriter(this.file, StandardCharsets.UTF_8)) {
                this.properties
                    .store(
                        writer,
                        "ZanPro's Pack Defaults: one-time changes already made for this player.\nDelete a line (or this file) to apply that change again on the next launch."
                    );
            }
        } catch (IOException e) {
            PackDefaults.LOGGER.warn("Could not save {}", this.file, e);
        }
    }
}
