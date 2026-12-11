# Unfinished: Mekanism chemical bridge + upstream merge — 2026-12-11

## Upstream merge

Upstream master had advanced from the fork point (ee71ebb) to 4bff84b (147 files, mostly 1.7.10/1.12.2 work,
mod_version 0.5.6). Merged into `fix/legacy-key-and-datapack-sync` with no conflicts: the only overlapping files were
`mc-calls.tsv` (upstream appended PlainBlocks rows; the pathfinding rows are untouched) and the 1.7.10 `GameSettings`
(upstream added phantom-field accessors; `keyBindCommand` is still only on this branch). No upstream fix duplicates
this branch's work (keyBindCommand, datapack-sync list API, pathfinding bridges, whole-vertex bridge), so nothing was
dropped in upstream's favour. Gate equivalent green on the merged tree before the bridge below was added.

## Symptom

With the native Mekanism 10.7.19 suite installed, ShinColle Kai 1.3.0 dies at mod construction:
`NoSuchFieldError: MekanismAPI.SLURRY_REGISTRY_NAME` in its Mekanism integration's static initializer. The integration
is guarded by `ModList.isLoaded("mekanism")` and written against the 1.20.1 (10.4) API; 10.7 merged the four chemical
types (gas, infusion, pigment, slurry) into one `Chemical` registry and type, deleting the old classes and fields.
Soft-link deliberately never touches third-party APIs, so nothing stood in.

## Bridge (library tables, like Curios/GeckoLib)

- `libraries.tsv`: `mekanism` row, so a 1.20.1 Mekanism jar is skipped when the native build is installed and
  translated as the fallback otherwise (which switches the lib rows below off via the fallback package roots).
- `lib-classes.tsv`: Gas/InfuseType/Pigment/Slurry and their builders rename to `Chemical`/`ChemicalBuilder`.
  Folding four classes into one means a mod with overloads differing only by chemical type would collide; none known.
- `lib-calls.tsv`: `SlurryBuilder.dirty()`/`clean()` (owner already renamed) become `dirtySlurry()`/`cleanSlurry()`.
  `ore(TagKey)`/`tint(int)`/`builder()` link as they are. The infuse/pigment builder factories only set a texture, so
  reading them as `builder()` is a cosmetic degradation.
- `lib-fields.tsv`: the four `*_REGISTRY_NAME` fields are answered by `MekanismCompat.registryName(oldName)`, which
  reads `CHEMICAL_REGISTRY_NAME` reflectively on 10.7 and the old field itself on the 1.20.1 build. A helper (not a
  plain rename) because the owner `mekanism/api/MekanismAPI` sits above the fallback package roots, so the row stays
  on in fallback mode and must still answer correctly there.

## Verified

- Regression test `MekanismBridge1201Test` (rows, field rewrite, factory rename, fallback behaviour, jar skipping).
- `checkLegacyMod` on the real `shincolle-kai-1.20.1-1.3.0.jar`: 0 unresolved, verify 0 findings; the translated
  `MekanismIntegration` creates a `DeferredRegister<Chemical>` from the helper and registers
  `new Chemical(ChemicalBuilder.dirtySlurry().ore(...).tint(...))`.
- Gate equivalent (`compileJava --rerun`, `generateShimIndex`, `check`): see commit message.

## Not verified / not bridged

- **No real client run yet**: Mekanism coexistence, chemical registration in game, and the ship-model fix from
  `unfinished-2026-12-11-vertex-bridge.md` all await the same retest.
- Recipe JSON in the old chemical format (`gasInput`, `slurryInput`, `chemicalType: "slurry"`, ...) is not converted;
  Mekanism 10.7 will skip those recipes with parse errors. The polymetal processing chain therefore does not work yet
  even though the chemicals register.
- `EMPTY_GAS`/`EMPTY_SLURRY`/etc., chemical stacks (`GasStack`...), handlers, and builder attribute methods that became
  data maps (fuel, coolant, radioactivity) are not bridged; a mod using them still fails at that reference.
