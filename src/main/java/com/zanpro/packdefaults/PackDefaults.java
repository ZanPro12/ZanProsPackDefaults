package com.zanpro.packdefaults;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PackDefaults {
    public static final String MOD_ID = "zanpros_pack_defaults";
    public static final Logger LOGGER = LoggerFactory.getLogger("ZanPro's Pack Defaults");
    public static final List<PackDefaults.KeyDefault> KEY_DEFAULTS = List.of(
        new PackDefaults.KeyDefault("autofish_open_gui_key", "autofish", "key.autofish.open_gui", "key.keyboard.v", "key.keyboard.grave.accent")
    );
    public static final List<PackDefaults.TomlBooleanDefault> TOML_DEFAULTS = List.of(
        new PackDefaults.TomlBooleanDefault("healthbars_gui_rendering_off", "healthbars", "healthbars-client.toml", null, "gui_rendering", true, false),
        new PackDefaults.TomlBooleanDefault("healthbars_behind_walls_off", "healthbars", "healthbars-client.toml", "level", "behind_walls", true, false)
    );

    private PackDefaults() {
    }

    public static String newDefaultKeyFor(String keyMappingName) {
        for (PackDefaults.KeyDefault keyDefault : KEY_DEFAULTS) {
            if (keyDefault.keyMapping().equals(keyMappingName)) {
                return keyDefault.newDefault();
            }
        }

        return null;
    }

    public record KeyDefault(String id, String modId, String keyMapping, String oldDefault, String newDefault) {
    }

    /** A one-time boolean change in a TOML config file. {@code section} is the table name, or null for top-level keys. */
    public record TomlBooleanDefault(String id, String modId, String fileName, String section, String key, boolean from, boolean to) {
        public String describeKey() {
            return this.section == null ? this.key : "[" + this.section + "] " + this.key;
        }
    }
}
