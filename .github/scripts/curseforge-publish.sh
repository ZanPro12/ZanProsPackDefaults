#!/usr/bin/env bash
# Uploads this mod's built jar to CurseForge. Called by .github/workflows/publish.yml after the build.
#
# Environment:
#   CF_TOKEN       the CURSEFORGE_TOKEN repo secret (an upload token from authors.curseforge.com)
#   CF_PROJECT_ID  numeric Project ID from the mod's CurseForge page ("About Project")
#   CF_SLUG        the project's address on curseforge.com (only used for links in the output)
#   RELEASE_TYPE   release | beta | alpha
#   CHANGELOG      Markdown changelog text
#   DRY_RUN        true = check everything and show what would be uploaded, but don't upload
set -euo pipefail
API=https://minecraft.curseforge.com/api
W=build/publish
mkdir -p "$W"

fail() { echo "::error::$*"; echo; echo "PUBLISH FAILED: $*"; exit 1; }
prop() { grep "^$1=" gradle.properties | cut -d= -f2; }

MC=$(prop minecraft_version)
VERSION=$(prop mod_version)
MODJSON=src/main/resources/fabric.mod.json
NAME=$(jq -r '.name' "$MODJSON")
ENVIRONMENT=$(jq -r '.environment // "*"' "$MODJSON")
NEEDS_FABRIC_API=$(jq -r 'if (.depends // {}) | has("fabric-api") then "yes" else "no" end' "$MODJSON")
JAR=$(ls build/libs/*.jar 2>/dev/null | grep -v -- '-sources\.jar$' | head -1 || true)
[ -n "$JAR" ] || fail "No jar in build/libs."

echo "Mod:          $NAME $VERSION"
echo "Minecraft:    $MC"
echo "Jar:          $JAR"
echo "Release type: $RELEASE_TYPE"
echo "Project:      https://www.curseforge.com/minecraft/mc-mods/${CF_SLUG:-?} (ID ${CF_PROJECT_ID:-not set})"

# Never label a pre-release/RC build as a full release.
if [ "$RELEASE_TYPE" = release ]; then
    case "$VERSION$MC" in
        *+*|*-pre*|*-rc*|*snapshot*) fail "$VERSION for Minecraft $MC is a pre-release build. Publish it as beta or alpha, or wait for the release build." ;;
    esac
fi

[ -n "${CF_TOKEN:-}" ] || fail "The CURSEFORGE_TOKEN secret is missing from this repo (Settings > Secrets and variables > Actions)."

code=$(curl -sS -o "$W/versions.json" -w '%{http_code}' -H "X-Api-Token: $CF_TOKEN" "$API/game/versions")
[ "$code" = 200 ] || fail "CurseForge rejected the token (HTTP $code). Make a new upload token on authors.curseforge.com and update the CURSEFORGE_TOKEN secret."
code=$(curl -sS -o "$W/types.json" -w '%{http_code}' -H "X-Api-Token: $CF_TOKEN" "$API/game/version-types")
[ "$code" = 200 ] || fail "Could not read CurseForge's version types (HTTP $code)."
echo "Token:        accepted by CurseForge"

# id of a CurseForge "game version" by exact name, within version types whose slug starts with $2
version_id() {
    jq -r --arg name "$1" --arg type "$2" --slurpfile types "$W/types.json" '
        ($types[0] | map(select(.slug | startswith($type)) | .id)) as $ok
        | [ .[] | select(.name == $name and (.gameVersionTypeID as $t | $ok | index($t))) ][0].id // empty' "$W/versions.json"
}

MC_ID=$(version_id "$MC" minecraft)
[ -n "$MC_ID" ] || fail "CurseForge doesn't list Minecraft $MC as a game version yet. Try again later."
FABRIC_ID=$(version_id Fabric modloader)
[ -n "$FABRIC_ID" ] || fail "Could not find the Fabric loader tag on CurseForge."
IDS=("$MC_ID" "$FABRIC_ID")
TAGS="Minecraft $MC, Fabric"
JAVA_ID=$(version_id "Java 25" java)
if [ -n "$JAVA_ID" ]; then IDS+=("$JAVA_ID"); TAGS="$TAGS, Java 25"; fi
CLIENT_ID=$(version_id Client environment)
SERVER_ID=$(version_id Server environment)
if [ -n "$CLIENT_ID" ]; then IDS+=("$CLIENT_ID"); TAGS="$TAGS, Client"; fi
if [ "$ENVIRONMENT" != client ] && [ -n "$SERVER_ID" ]; then IDS+=("$SERVER_ID"); TAGS="$TAGS, Server"; fi
echo "Tags:         $TAGS"

RELATIONS='null'
if [ "$NEEDS_FABRIC_API" = yes ]; then
    RELATIONS='{"projects":[{"slug":"fabric-api","type":"requiredDependency"}]}'
    echo "Requires:     Fabric API"
fi

jq -n \
    --arg changelog "$CHANGELOG" \
    --arg name "$NAME $VERSION" \
    --arg type "$RELEASE_TYPE" \
    --argjson ids "$(printf '%s\n' "${IDS[@]}" | jq -s 'map(tonumber)')" \
    --argjson relations "$RELATIONS" \
    '{changelog: $changelog, changelogType: "markdown", displayName: $name, gameVersions: $ids, releaseType: $type}
     + (if $relations == null then {} else {relations: $relations} end)' > "$W/metadata.json"
echo "Metadata:"; cat "$W/metadata.json"

if [ "${DRY_RUN:-true}" = true ]; then
    echo
    echo "DRY RUN OK: everything checks out. Nothing was uploaded. Run again with 'Dry run' unticked to publish."
    exit 0
fi

[[ "${CF_PROJECT_ID:-}" =~ ^[0-9]+$ ]] || fail "CURSEFORGE_PROJECT_ID in .github/workflows/publish.yml is not set to the numeric Project ID."

code=$(curl -sS -o "$W/response.json" -w '%{http_code}' \
    -H "X-Api-Token: $CF_TOKEN" \
    --form-string "metadata=$(cat "$W/metadata.json")" \
    -F "file=@$JAR" \
    "$API/projects/$CF_PROJECT_ID/upload-file")
if [ "$code" != 200 ]; then
    cat "$W/response.json"; echo
    fail "CurseForge refused the upload (HTTP $code)."
fi
FILE_ID=$(jq -r '.id' "$W/response.json")
echo
echo "PUBLISHED: $NAME $VERSION is uploaded to CurseForge project $CF_PROJECT_ID (file id $FILE_ID)."
echo "It appears at https://www.curseforge.com/minecraft/mc-mods/${CF_SLUG:-?}/files once CurseForge has processed it (usually a few minutes)."
