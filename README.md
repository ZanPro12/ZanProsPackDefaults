# ZanPro's Pack Defaults

Client-only Fabric mod for ZanPro's modpack, **Minecraft Java 26.4** (this branch is built against **26.4-pre-3**). Version **1.2.0+26.4-pre3**. Does not need Fabric API.

The `main` branch has the 26.3 source recovered from the 1.0.0 jar.

- XPlus Autofish's "Open GUI" key (`key.autofish.open_gui`) defaults to `` ` `` (grave accent) instead of V.
- Health Bars' GUI rendering (top-level `gui_rendering` in `config/healthbars-client.toml`) starts turned off.
- Health Bars' Behind Walls (`behind_walls` in the `[level]` table of the same file) starts turned off. Settings with the same name in other tables, such as `[gui]` or `[level.bar_colors]`, are never touched.

Each change is made once and recorded in `config/zanpros_pack_defaults.properties`, so players can change the settings back and they stay changed. Delete a line from that file to apply that change again on the next launch.

## Changes

- **1.2.0+26.4-pre3**: port to Minecraft 26.4. Re-adds the Behind Walls change from 1.1.0 (whose source was lost), with [scenario tests](test/README.md). Players upgrading from 1.0.0 get only the Behind Walls change; GUI rendering isn't changed again.
- **1.0.0**: autofish key and GUI rendering.

## About this source

The original source files were lost. This source was recovered by decompiling the released `ZanProsPackDefaults-1.0.0.jar`. It was checked by building it again and decompiling the new jar: the result matches the original class for class. Code comments couldn't be recovered.

## Building

Needs **JDK 25**. The Gradle wrapper is included.

```powershell
.\gradlew.bat clean build
```

The jar ends up in `build/libs/`. GitHub Actions builds every push and uploads the jar as an artifact (Actions tab → latest run → Artifacts).

If Gradle picks the wrong JDK on Windows, put this line in `%USERPROFILE%\.gradle\gradle.properties` (not in the project):

```
org.gradle.java.home=C:/Program Files/Java/jdk-25.0.3
```

## License

MIT
