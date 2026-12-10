# Unfinished — 2026-12-10 (1.20.1 pathfinding rework bridges)

## Done in this change (branch fix/legacy-key-and-datapack-sync)

The 1.20.1 → 1.21.1 pathfinding rework replaced `NodeEvaluator`'s `level` field with a
`PathfindingContext`; three members a 1.20.1 evaluator subclass can use had no bridge and fell to
soft-link stand-ins (field reads returned null). Reproduced by a real crash: a translated 1.20.1
mod's amphibious evaluator NPE'd in its `getFloorLevel` on the null region while pathfinding to a
combat target (server tick crash, `legacyconnector-report.txt` listed all three as soft links).

Bridged generically in the 1.20.1 layer (`mc-calls.tsv` + migrate helpers, no mod-specific code):

- `NodeEvaluator.level` reads (`$get$level`) → `BridgeHelpers.evaluatorLevel`: returns the region of
  the evaluator's prepared `PathfindingContext`; without one, rebuilds the region a navigation
  prepares around the mob (±16); null only when the evaluator has no mob either.
- `WalkNodeEvaluator.getBlockPathTypeRaw(BlockGetter, BlockPos)` → `Round5Compat.blockPathTypeRaw`:
  delegates to 1.21.1's `getPathTypeFromState`, the renamed successor with the same body
  (verified against the decompiled 1.21.1 source).
- `WalkNodeEvaluator.getCachedBlockType(Mob, int, int, int)` → `Round4Compat.cachedBlockPathType`:
  the mob-aware path type through a fresh `PathfindingContext`, uncached (1.21.1's cache is keyed
  differently and unreachable with the old signature; same result, no memo).

Verified: `Mc1201MigrationTest` gained `pathfindingReworkMembersAreRedirected` (synthetic
amphibious-evaluator subclass; fields=1, calls=2 redirected with the exact helper descriptors);
`Mc1201TablesAuditTest` passes; full gate equivalent (compileJava --rerun, generateShimIndex,
check) run locally. NOT verified in a real client: the in-game retest (spawn the ships, let them
pathfind to a combat target) is still Kannuki's, and the translation cache of an existing instance
must be deleted for the new rules to apply.

## Still open

- In-game retest of the crash above with the fixed jar (Actions artifact of `build-branch.yml`).
- Same report, unrelated soft links left alone: `NbtIo.parseCompressed(File, StreamTagVisitor)`
  and `ItemStack.appendEnchantmentNames(List, ListTag)` — not yet observed to fail at runtime.
- The invisible ship-girl models from the same session are a separate, still-uninvestigated
  problem (no render errors in the log; renderer census complete). First test remains the native
  NeoForge 1.21.1 GeckoLib build in the mods folder.
