# ZanPro's Pack Defaults

Client-only Fabric mod for ZanPro's modpack, **Minecraft Java 26.3**. Version **1.0.0**. Does not need Fabric API.

- XPlus Autofish's "Open GUI" key (`key.autofish.open_gui`) defaults to `` ` `` (grave accent) instead of V.
- Health Bars' GUI rendering (`gui_rendering` in `config/healthbars-client.toml`) starts turned off.

Each change is made once and recorded in `config/zanpros_pack_defaults.properties`, so players can change the settings back and they stay changed. Delete a line from that file to apply that change again on the next launch.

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
