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

## Recipe JSON (added after the client retest)

Real client retest passed 2026-12-11 (after removing an unrelated AIOT Botania / Botania Revived clash):
the game loads with the Mekanism suite, ship models are visible, and a GeckoLib-path ship works. That left the
recipe data: 10.7 also unified the recipe JSON, so a legacy mod's `mekanism:*` recipes were skipped with parse
errors. `loader/resource/compat/MekanismRecipes1201` (dispatched by `LibraryRecipes1201`, the data-side
counterpart of the library class bridges) now converts them, with shapes taken from the real 10.4.16 and
10.7.19 jars' recipe data: snake-case fields, `gasInput`/`slurryInput` folded to `chemical_input`,
`{amount, gas|slurry|pigment|infuse_type}` to `{amount, chemical}`, the sized item-ingredient wrapper flattened
to the ingredient with a `count` (arrays become `neoforge:compound`), outputs as `{id, count|amount}`,
`gas_conversion`/`infusion_conversion` merged into `chemical_conversion`, and `per_tick_usage` set from the
10.4 semantics (true: compressing/dissolution/injecting/purifying; false: metallurgic infusing/
nucleosynthesizing/painting). `mekanism:mek_data` stays on the generic shaped path. Verified by three
`DataConverter1201Test` cases and `checkLegacyMod` on the real ShinColle Kai jar (`mekanism_recipe=10`, the
polymetal chain converted to the same shapes as 10.7's own iron processing). Not yet run in a real client:
whether the polymetal chain actually processes in game is the retest.

## Not verified / not bridged

- `EMPTY_GAS`/`EMPTY_SLURRY`/etc., chemical stacks (`GasStack`...), handlers, and builder attribute methods that became
  data maps (fuel, coolant, radioactivity) are not bridged; a mod using them still fails at that reference.
