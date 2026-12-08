#!/usr/bin/env bash
# Runtime checks for this mod. Run from the project folder AFTER ./gradlew build.
#
#  1. Starts a real dedicated server with the mod and a helper that forces every mixin to apply.
#     It must reach "Done" with no mixin, recipe, loot table or tag errors.
#  2. Starts Fabric's client class loader (no window) and applies every client mixin.
#     Pack Defaults also checks that the Autofish key defaults to the grave key.
#  3. Mods with the anvil mixin: checks that AnvilMenu#createResult still has the three int 40
#     constants in the expected order (stack guard, rename cap, Too Expensive limit), so
#     ordinal = 2 still changes the right one.
#  4. Runs the project's own tests: Vertical Stairs' block checks, Pack Defaults' scenario tests.
#
# Exits non-zero with "SMOKE TEST FAILED: ..." on the first problem.
set -uo pipefail
cd "$(dirname "$0")/.."
ROOT=$PWD
BIN=${JAVA_HOME:+$JAVA_HOME/bin/}
W=$ROOT/build/smoke
rm -rf "$W"; mkdir -p "$W"

fail() { echo; echo "SMOKE TEST FAILED: $*"; exit 1; }
step() { echo; echo "=== $*"; }

JAR=$(ls build/libs/*.jar 2>/dev/null | grep -v -- '-sources\.jar$' | head -1)
[ -n "$JAR" ] || fail "no jar in build/libs; run ./gradlew build first"
JAR=$ROOT/$JAR

./gradlew -q --no-daemon -I ci/printcp.gradle printRuntimeCp 2>/dev/null | grep '^CP=' | sed 's/^CP=//' > "$W/cp.txt"
[ -s "$W/cp.txt" ] || fail "could not read the runtime classpath from Gradle"
# Libraries only (Minecraft, Loader, Fabric API, ...): the mod itself is added as its built jar.
LIBCP=$(tr ':' '\n' < "$W/cp.txt" | grep -v "^$ROOT/build/" | paste -sd: -)
MCJAR=$(tr ':' '\n' < "$W/cp.txt" | grep -E 'minecraft-merged[^/]*\.jar$' | head -1)

# ---------------------------------------------------------------- 1. server
step "Server: real dedicated server with every mixin forced to apply"
mkdir -p "$W/audit"
"${BIN}javac" --release 25 -nowarn -cp "$LIBCP" -d "$W/audit" ci/MixinAudit.java || fail "could not compile the mixin audit helper"
cp ci/mixin-audit.fabric.mod.json "$W/audit/fabric.mod.json"
(cd "$W/audit" && "${BIN}jar" cf "$W/mixin-audit.jar" fabric.mod.json zanprotest) || fail "could not package the mixin audit helper"

mkdir -p run/mods
rm -f run/mods/mixin-audit.jar
cp "$W/mixin-audit.jar" run/mods/
echo "eula=true" > run/eula.txt
printf 'online-mode=false\nspawn-protection=0\nmax-tick-time=-1\nsync-chunk-writes=false\n' > run/server.properties
LOG=$W/server.log
( for _ in $(seq 1 900); do
      grep -qE 'Done \(|Failed to start|Exception in thread' "$LOG" 2>/dev/null && break
      sleep 1
  done
  sleep 3; echo stop ) | timeout 1200 ./gradlew runServer --no-daemon --args nogui > "$LOG" 2>&1
rm -f run/mods/mixin-audit.jar

BAD='InvalidInjection|InjectionError|MixinApplyError|Mixin apply .* failed|Critical injection failure|Failed to start the minecraft server|Couldn.t (parse|load) |Failed to (load|parse)|Error loading|Parsing error|Unknown (registry|recipe|loot)'
if grep -qE "$BAD" "$LOG"; then
    grep -E "$BAD" "$LOG" | grep -vE '^\s+at ' | head -20
    fail "server log has mixin or data errors (full log: build/smoke/server.log)"
fi
grep -q 'AUDIT COMPLETE' "$LOG" || { tail -40 "$LOG"; fail "the mixin audit did not finish"; }
grep -q 'Done (' "$LOG" || { tail -40 "$LOG"; fail "the server did not finish starting"; }
echo "OK: server started, every mixin applied, data loaded"
if grep -qE '/ERROR\]' "$LOG"; then
    echo "Note: other ERROR lines in the server log (not treated as failures):"
    grep -E '/ERROR\]' "$LOG" | head -10
fi

# ---------------------------------------------------------------- 2. client
step "Client: Fabric client loader, every client mixin applied"
mkdir -p "$W/client" "$W/clientrun"
CLIENT_CLASS=ClientChecks
CLIENT_SRC="ci/ClientLaunch.java ci/ClientChecks.java"
if grep -rq 'package com.zanpro.packdefaults' src/main/java; then
    CLIENT_CLASS=ClientKeyChecks
    CLIENT_SRC="$CLIENT_SRC ci/ClientKeyChecks.java"
fi
"${BIN}javac" --release 25 -nowarn -cp "$LIBCP" -d "$W/client" $CLIENT_SRC || fail "could not compile the client checks"
(cd "$W/clientrun" && timeout 600 "${BIN}java" -Dfabric.development=true -cp "$LIBCP:$JAR:$W/client" ClientLaunch $CLIENT_CLASS) > "$W/client.log" 2>&1
grep -q 'CHECK client mixin audit complete' "$W/client.log" || { grep -E 'Exception|Error|failed' "$W/client.log" | grep -vE '^\s+at ' | head -20; fail "client mixins did not all apply (log: build/smoke/client.log)"; }
echo "OK: client mixins applied"
if [ "$CLIENT_CLASS" = ClientKeyChecks ]; then
    grep 'CHECK autofish' "$W/client.log"
    grep -q 'CHECK KEYS PASS' "$W/client.log" || fail "Autofish key default is wrong"
    echo "OK: Autofish key defaults to the grave key, other keys unchanged"
fi

# ---------------------------------------------------------------- 3. anvil constants
if grep -rq 'class AnvilMenuMixin' src/main/java; then
    step "Anvil: the three int 40 constants in AnvilMenu#createResult"
    [ -n "$MCJAR" ] || fail "Minecraft jar not found on the classpath"
    "${BIN}javap" -c -p -cp "$MCJAR" net.minecraft.world.inventory.AnvilMenu 2>/dev/null \
        | awk '/ createResult\(\);/{p=1} p&&/^$/{p=0} p' > "$W/anvil.txt"
    mapfile -t FORTY < <(grep -n 'bipush *40$' "$W/anvil.txt" | cut -d: -f1)
    [ "${#FORTY[@]}" -eq 3 ] || fail "createResult has ${#FORTY[@]} int 40 constants, expected 3 - re-check the ordinals by hand"
    win() { sed -n "$(( $1 + $2 )),$(( $1 + $3 ))p" "$W/anvil.txt"; }
    win "${FORTY[0]}" -5 -1 | grep -q 'ItemStack.getCount' || fail "ordinal 0 is no longer the stack-size guard"
    win "${FORTY[1]}" 1 5 | grep -q 'bipush *39$' || fail "ordinal 1 is no longer the rename cap (cost = 39)"
    win "${FORTY[2]}" 1 6 | grep -q 'hasInfiniteMaterials' || fail "ordinal 2 is no longer the Too Expensive limit"
    "${BIN}javap" -c -p -cp "$MCJAR" net.minecraft.client.gui.screens.inventory.AnvilScreen 2>/dev/null \
        | awk '/ extractLabels\(/{p=1} p&&/^$/{p=0} p' > "$W/anvilscreen.txt"
    [ "$(grep -c 'bipush *40$' "$W/anvilscreen.txt")" -eq 1 ] || fail "AnvilScreen#extractLabels no longer has exactly one int 40"
    echo "OK: ordinal 0 = stack guard, 1 = rename cap, 2 = Too Expensive limit; extractLabels has one 40"
fi

# ---------------------------------------------------------------- 4. project tests
if [ -f tests/BlockBehaviorChecks.java ]; then
    step "Vertical stairs/slabs block behavior checks"
    mkdir -p "$W/vsstests" "$W/vssrun"
    "${BIN}javac" --release 25 -nowarn -cp "$(cat "$W/cp.txt")" -d "$W/vsstests" tests/BlockBehaviorChecks.java tests/LaunchChecks.java || fail "could not compile tests/"
    (cd "$W/vssrun" && timeout 900 "${BIN}java" -Dfabric.development=true -cp "$LIBCP:$JAR:$W/vsstests" LaunchChecks) > "$W/vss.log" 2>&1
    grep -q 'PASS:' "$W/vss.log" || { grep -E 'Exception|Error|FAIL|expected' "$W/vss.log" | grep -vE '^\s+at ' | head -20; fail "block behavior checks failed (log: build/smoke/vss.log)"; }
    grep -o 'PASS:.*' "$W/vss.log"
fi

if [ -f test/ScenarioTest.java ]; then
    step "Pack Defaults scenario tests"
    mkdir -p "$W/scenario"
    "${BIN}javac" -nowarn -d "$W/scenario" $(find test/stubs -name '*.java') \
        src/main/java/com/zanpro/packdefaults/{AppliedDefaults,PackDefaults,PackDefaultsPreLaunch,TextFileEdits}.java test/ScenarioTest.java || fail "could not compile the scenario tests"
    "${BIN}java" -cp "$W/scenario" ScenarioTest > "$W/scenario.log" 2>&1 || { grep -E 'FAIL' "$W/scenario.log"; fail "scenario tests failed"; }
    tail -1 "$W/scenario.log"
fi

echo
echo "ALL SMOKE TESTS PASSED"
