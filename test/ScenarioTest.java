import com.zanpro.packdefaults.PackDefaultsPreLaunch;
import com.zanpro.packdefaults.TextFileEdits;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Plain-Java scenario tests for ZanPro's Pack Defaults. No Minecraft needed: the real
 * PackDefaultsPreLaunch and TextFileEdits run against stand-ins for Fabric Loader and SLF4J
 * (see test/stubs). The key-binding mixin is not covered here; it needs the game.
 *
 * Run from the project folder (see test/README.md).
 */
public final class ScenarioTest {
    private static final String HEALTHBARS = """
            # Health Bars client config
            gui_rendering = true
            show_on_self = false

            [gui]
            # same name as the top-level key: must not change
            gui_rendering = true

            [level]
            behind_walls = true # draw bars through blocks
            max_distance = 32

            [level.bar_colors]
            # same name as [level] behind_walls: must not change
            behind_walls = true
            """;

    private static int passed;
    private static int failed;

    public static void main(String[] args) throws Exception {
        freshInstance();
        existingConfigsChanged();
        playerChoicesKept();
        secondLaunchDoesNothing();
        upgradeFrom100();
        missingKeysAndTables();
        windowsLineEndings();
        modsNotInstalled();
        topLevelHelperStillWorks();

        System.out.println();
        System.out.println(failed == 0 ? "ALL " + passed + " CHECKS PASSED" : failed + " CHECK(S) FAILED, " + passed + " passed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void freshInstance() throws IOException {
        Path game = scenario("Fresh instance: no options.txt, no Health Bars config yet");
        launch(game, "autofish", "healthbars");
        String toml = read(game.resolve("config/healthbars-client.toml"));
        check(toml.contains("gui_rendering = false"), "Health Bars config created with gui_rendering = false");
        check(toml.contains("[level]\nbehind_walls = false") || toml.contains("[level]\r\nbehind_walls = false"), "behind_walls = false added under [level]");
        check(!Files.exists(game.resolve("options.txt")), "options.txt not created (the key default comes from the mixin)");
        String applied = read(game.resolve("config/zanpros_pack_defaults.properties"));
        check(applied.contains("autofish_open_gui_key=true"), "autofish key recorded as applied");
        check(applied.contains("healthbars_gui_rendering_off=true"), "gui_rendering recorded as applied");
        check(applied.contains("healthbars_behind_walls_off=true"), "behind_walls recorded as applied");
    }

    private static void existingConfigsChanged() throws IOException {
        Path game = scenario("Existing configs with the old defaults");
        write(game.resolve("options.txt"), "version:4000\nkey_key.jump:key.keyboard.space\nkey_key.autofish.open_gui:key.keyboard.v\nkey_key.other.mod:key.keyboard.v\n");
        write(game.resolve("config/healthbars-client.toml"), HEALTHBARS);
        launch(game, "autofish", "healthbars");

        String options = read(game.resolve("options.txt"));
        check(options.contains("key_key.autofish.open_gui:key.keyboard.grave.accent"), "autofish key V -> `");
        check(options.contains("key_key.other.mod:key.keyboard.v"), "another mod's V key untouched");
        check(options.contains("key_key.jump:key.keyboard.space"), "other options untouched");

        String toml = read(game.resolve("config/healthbars-client.toml"));
        check(toml.startsWith("# Health Bars client config\ngui_rendering = false\n"), "top-level gui_rendering -> false");
        check(section(toml, "[gui]").contains("gui_rendering = true"), "[gui] gui_rendering untouched");
        check(section(toml, "[level]").contains("behind_walls = false # draw bars through blocks"), "[level] behind_walls -> false, comment kept");
        check(section(toml, "[level.bar_colors]").contains("behind_walls = true"), "[level.bar_colors] behind_walls untouched");
        check(toml.contains("max_distance = 32") && toml.contains("show_on_self = false"), "other settings untouched");
        check(toml.equals(HEALTHBARS
                .replace("gui_rendering = true\nshow_on_self", "gui_rendering = false\nshow_on_self")
                .replace("behind_walls = true # draw", "behind_walls = false # draw")), "nothing else in the file changed");
    }

    private static void playerChoicesKept() throws IOException {
        Path game = scenario("Player already changed the settings before this mod ran");
        write(game.resolve("options.txt"), "key_key.autofish.open_gui:key.keyboard.g\n");
        String custom = HEALTHBARS.replace("gui_rendering = true\nshow_on_self", "gui_rendering = false\nshow_on_self")
                .replace("behind_walls = true # draw", "behind_walls = false # draw");
        write(game.resolve("config/healthbars-client.toml"), custom);
        launch(game, "autofish", "healthbars");
        check(read(game.resolve("options.txt")).contains("key.keyboard.g"), "custom autofish key G left alone");
        check(read(game.resolve("config/healthbars-client.toml")).equals(custom), "Health Bars config left exactly as the player had it");
    }

    private static void secondLaunchDoesNothing() throws IOException {
        Path game = scenario("Player turns the settings back on: they stay on after a restart");
        write(game.resolve("config/healthbars-client.toml"), HEALTHBARS);
        launch(game, "autofish", "healthbars");
        // The player turns both back on in Health Bars' settings.
        Path tomlFile = game.resolve("config/healthbars-client.toml");
        write(tomlFile, read(tomlFile).replace("gui_rendering = false", "gui_rendering = true").replace("behind_walls = false", "behind_walls = true"));
        String before = read(tomlFile);
        launch(game, "autofish", "healthbars");
        check(read(tomlFile).equals(before), "second launch changes nothing");
    }

    private static void upgradeFrom100() throws IOException {
        Path game = scenario("Upgrade from 1.0.0: gui_rendering already applied, behind_walls new");
        write(game.resolve("config/zanpros_pack_defaults.properties"), "autofish_open_gui_key=true\nhealthbars_gui_rendering_off=true\n");
        // The player had turned GUI rendering back on after 1.0.0 changed it.
        write(game.resolve("config/healthbars-client.toml"), HEALTHBARS);
        launch(game, "autofish", "healthbars");
        String toml = read(game.resolve("config/healthbars-client.toml"));
        check(toml.startsWith("# Health Bars client config\ngui_rendering = true\n"), "gui_rendering not changed again");
        check(section(toml, "[level]").contains("behind_walls = false"), "behind_walls turned off once");
        check(read(game.resolve("config/zanpros_pack_defaults.properties")).contains("healthbars_behind_walls_off=true"), "behind_walls recorded");
    }

    private static void missingKeysAndTables() throws IOException {
        Path game = scenario("Config exists but lacks the keys / the [level] table");
        write(game.resolve("config/healthbars-client.toml"), "show_on_self = false\n\n[gui]\ngui_rendering = true\n");
        launch(game, "healthbars");
        String toml = read(game.resolve("config/healthbars-client.toml"));
        check(toml.startsWith("gui_rendering = false\nshow_on_self = false\n"), "missing top-level key added at the top");
        check(section(toml, "[gui]").contains("gui_rendering = true"), "[gui] still untouched");
        check(toml.endsWith("[level]\nbehind_walls = false\n"), "missing [level] table appended with behind_walls = false");

        Path game2 = scenario("[level] exists but has no behind_walls");
        write(game2.resolve("config/healthbars-client.toml"), "gui_rendering = true\n[level]\nmax_distance = 32\n[level.bar_colors]\nbehind_walls = true\n");
        launch(game2, "healthbars");
        String toml2 = read(game2.resolve("config/healthbars-client.toml"));
        check(toml2.equals("gui_rendering = false\n[level]\nbehind_walls = false\nmax_distance = 32\n[level.bar_colors]\nbehind_walls = true\n"),
                "behind_walls inserted inside [level], not [level.bar_colors]");
    }

    private static void windowsLineEndings() throws IOException {
        Path game = scenario("Windows line endings are kept");
        write(game.resolve("options.txt"), "key_key.autofish.open_gui:key.keyboard.v\r\nkey_key.jump:key.keyboard.space\r\n");
        write(game.resolve("config/healthbars-client.toml"), HEALTHBARS.replace("\n", "\r\n"));
        launch(game, "autofish", "healthbars");
        String options = read(game.resolve("options.txt"));
        String toml = read(game.resolve("config/healthbars-client.toml"));
        check(options.equals("key_key.autofish.open_gui:key.keyboard.grave.accent\r\nkey_key.jump:key.keyboard.space\r\n"), "options.txt keeps CRLF");
        check(!toml.replace("\r\n", "").contains("\n") && toml.contains("behind_walls = false # draw"), "TOML keeps CRLF and is edited");
    }

    private static void modsNotInstalled() throws IOException {
        Path game = scenario("Autofish and Health Bars not installed");
        write(game.resolve("options.txt"), "key_key.autofish.open_gui:key.keyboard.v\n");
        write(game.resolve("config/healthbars-client.toml"), HEALTHBARS);
        launch(game);
        check(read(game.resolve("options.txt")).contains("key.keyboard.v"), "options.txt untouched");
        check(read(game.resolve("config/healthbars-client.toml")).equals(HEALTHBARS), "Health Bars config untouched");
        check(!Files.exists(game.resolve("config/zanpros_pack_defaults.properties")), "nothing recorded, so it applies once they are installed");
    }

    private static void topLevelHelperStillWorks() throws IOException {
        Path game = scenario("TextFileEdits.setTopLevelBoolean (1.0.0 API) still behaves the same");
        Path file = game.resolve("config/x.toml");
        write(file, "a = true\n[t]\na = true\n");
        check(TextFileEdits.setTopLevelBoolean(file, "a", true, false) == TextFileEdits.Result.CHANGED, "returns CHANGED");
        check(read(file).equals("a = false\n[t]\na = true\n"), "only the top-level key changed");
    }

    // ---- helpers ----

    private static Path scenario(String name) throws IOException {
        System.out.println();
        System.out.println("== " + name);
        Path dir = Files.createTempDirectory("packdefaults-test");
        dir.toFile().deleteOnExit();
        return dir;
    }

    private static void launch(Path game, String... mods) {
        FabricLoader loader = new FabricLoader();
        loader.gameDir = game;
        loader.loadedMods.addAll(java.util.List.of(mods));
        FabricLoader.instance = loader;
        new PackDefaultsPreLaunch().onPreLaunch();
    }

    /** The lines of one TOML table, from its header up to the next header. */
    private static String section(String toml, String header) {
        StringBuilder out = new StringBuilder();
        boolean in = false;
        for (String line : toml.split("\r?\n")) {
            if (line.trim().startsWith("[")) {
                in = line.trim().equals(header);
                continue;
            }
            if (in) {
                out.append(line).append('\n');
            }
        }
        return out.toString();
    }

    private static void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }

    private static String read(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8);
    }

    private static void check(boolean ok, String what) {
        if (ok) {
            passed++;
            System.out.println("  PASS " + what);
        } else {
            failed++;
            System.out.println("  FAIL " + what);
        }
    }
}
