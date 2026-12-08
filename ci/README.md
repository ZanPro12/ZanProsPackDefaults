# ci/

Automatic checks and the 26.4 release watcher. Nothing here ends up in the mod jar.

- `smoke-test.sh`: runs after `gradlew build` on every push to this branch:
  starts a real dedicated server with every mixin forced to apply, checks client mixins
  in Fabric's client loader, checks the anvil `40` constants (where used) and runs the
  project's own tests. Run it yourself with `bash ci/smoke-test.sh` (Git Bash on Windows).
- `release-watch.sh`: used by the "Watch for Minecraft 26.4" workflow on `main`. Every 3 hours
  it checks whether Minecraft 26.4 and Fabric API for it are released. When they are, it
  switches this branch to them, drops the `+26.4-preN` suffix, builds, runs the smoke test,
  commits, and opens an issue. It never publishes anything.
- The `.java` files are small test-only helpers compiled by `smoke-test.sh`.
