# Scenario tests

Plain-Java tests for the one-time config edits (options.txt and Health Bars' TOML).
They run the real `PackDefaultsPreLaunch` and `TextFileEdits` against small stand-ins
for Fabric Loader and SLF4J in `test/stubs`, so no Minecraft is needed. The key-binding
mixin is not covered here; it needs the game.

GitHub Actions runs them on every push. To run them yourself from the project folder:

**Windows (PowerShell):**

```powershell
javac -d build\scenario-test (Get-ChildItem -Recurse test\stubs -Filter *.java).FullName src\main\java\com\zanpro\packdefaults\AppliedDefaults.java src\main\java\com\zanpro\packdefaults\PackDefaults.java src\main\java\com\zanpro\packdefaults\PackDefaultsPreLaunch.java src\main\java\com\zanpro\packdefaults\TextFileEdits.java test\ScenarioTest.java
java -cp build\scenario-test ScenarioTest
```

**Linux/macOS:**

```bash
javac -d build/scenario-test $(find test/stubs -name '*.java') src/main/java/com/zanpro/packdefaults/{AppliedDefaults,PackDefaults,PackDefaultsPreLaunch,TextFileEdits}.java test/ScenarioTest.java
java -cp build/scenario-test ScenarioTest
```

The last line should be `ALL 32 CHECKS PASSED`.
