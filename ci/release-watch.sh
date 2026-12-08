#!/usr/bin/env bash
# Called by .github/workflows/release-watch.yml (which lives on main) on a checkout of the 26.4 branch.
#
#   ci/release-watch.sh auto     Does nothing until Minecraft 26.4 is a full release AND Fabric API's own
#                                26.4 branch has switched to it. Then: switches this branch to the release
#                                versions, drops the "+26.4-preN" suffix, builds, runs ci/smoke-test.sh.
#                                The workflow commits and opens an issue only if everything passed.
#   ci/release-watch.sh dry-run  Builds and tests the current versions. Changes nothing.
#
# Writes result=waiting|already-done|ready|dry-run-ok (and detected=yes once 26.4 is found) to $GITHUB_OUTPUT.
set -euo pipefail
MODE=${1:-auto}
TARGET=26.4
cd "$(dirname "$0")/.."

out() { echo "$1=$2" >> "${GITHUB_OUTPUT:-/dev/null}"; echo "[$1] $2"; }
prop() { grep "^$1=" gradle.properties | cut -d= -f2; }
setprop() { sed -i "s|^$1=.*|$1=$2|" gradle.properties; }

if [ "$(prop minecraft_version)" = "$TARGET" ]; then
    echo "This branch is already on the Minecraft $TARGET release."
    out result already-done
    exit 0
fi

if [ "$MODE" = auto ]; then
    if ! manifest=$(curl -fsSL https://piston-meta.mojang.com/mc/game/version_manifest_v2.json); then
        echo "Could not reach Mojang's version list; trying again next time."
        out result waiting
        exit 0
    fi
    released=$(echo "$manifest" | jq -r --arg v "$TARGET" '.versions[] | select(.id == $v and .type == "release") | .id')
    if [ -z "$released" ]; then
        echo "Minecraft $TARGET is not released yet."
        out result waiting
        exit 0
    fi

    # Fabric API publishes pre-release and release builds with the same "+26.4" suffix, so ask its 26.4
    # branch which Minecraft version it currently builds against.
    fapi_props=$(curl -fsSL "https://raw.githubusercontent.com/FabricMC/fabric-api/$TARGET/gradle.properties" || true)
    fapi_mc=$(echo "$fapi_props" | grep '^minecraft_version=' | cut -d= -f2 || true)
    fapi_ver=$(echo "$fapi_props" | grep '^version=' | cut -d= -f2 || true)
    if [ "$fapi_mc" != "$TARGET" ] || [ -z "$fapi_ver" ]; then
        echo "Minecraft $TARGET is out, but Fabric API's $TARGET branch still targets '${fapi_mc:-?}'."
        out result waiting
        exit 0
    fi
    fapi="$fapi_ver+$TARGET"
    if ! curl -fsSIL "https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/$fapi/fabric-api-$fapi.pom" > /dev/null; then
        echo "Fabric API $fapi is not on Fabric's Maven yet."
        out result waiting
        exit 0
    fi
    loader=$(curl -fsSL https://meta.fabricmc.net/v2/versions/loader | jq -r '[.[] | select(.stable)][0].version')

    out detected yes
    old_v=$(prop mod_version)
    new_v=${old_v%%+*}
    echo "Switching to Minecraft $TARGET, Fabric Loader $loader, Fabric API $fapi; version $old_v -> $new_v"
    setprop minecraft_version "$TARGET"
    setprop loader_version "$loader"
    if grep -q '^fabric_version=' gradle.properties; then setprop fabric_version "$fapi"; fi
    setprop mod_version "$new_v"
    for f in README.md MOD_GUIDE.txt; do
        [ -f "$f" ] || continue
        # Plain string replacements: the version number, and the "built against 26.4-pre-3" line.
        OLD="$old_v" NEW="$new_v" python3 - "$f" <<'PY'
import os, sys
p = sys.argv[1]
s = open(p, encoding="utf-8").read()
s = s.replace(os.environ["OLD"], os.environ["NEW"])
s = s.replace("built against **26.4-pre-3**", "built against the **26.4** release")
open(p, "w", encoding="utf-8").write(s)
PY
    done
    {
        echo "minecraft=$TARGET"
        echo "loader=$loader"
        echo "fabric_api=$(prop fabric_version || true)"
        echo "old_version=$old_v"
        echo "new_version=$new_v"
    } >> "${GITHUB_OUTPUT:-/dev/null}"
else
    echo "Dry run: building and testing the current versions ($(prop minecraft_version)). Nothing is changed or pushed."
fi

chmod +x gradlew
./gradlew clean build --no-daemon
bash ci/smoke-test.sh

if [ "$MODE" = auto ]; then out result ready; else out result dry-run-ok; fi
