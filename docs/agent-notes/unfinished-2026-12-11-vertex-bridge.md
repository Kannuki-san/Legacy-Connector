# Unfinished: invisible ship models (whole-vertex capture) — 2026-12-11

## Symptom

ShinColle Kai 1.20.1-1.3.0 on the `fix/legacy-key-and-datapack-sync` build: ship entities spawn, move and
fight, their shadows render, but the models are completely invisible. No render errors in `latest.log`;
the census reports every entity with a renderer.

## Cause (confirmed offline)

1.3.0 bakes each ship model once into a `CompiledPartTree`. The bake feeds `ModelPart.Cube.compile` a
`QuadCaptureConsumer` that implements only the 1.20.1 whole-vertex
`vertex(x, y, z, r, g, b, a, u, v, overlay, light, nx, ny, nz)` — the call 1.20.1's `Cube.compile` makes —
and stubs every chained method (`vertex(DDD)`, `color`, `uv`, `overlayCoords`, `uv2`, `normal`,
`endVertex`) as a no-op.

1.21.1's `Cube.compile` calls the packed-colour whole-vertex
`addVertex(x, y, z, colour, u, v, overlay, light, nx, ny, nz)`. `VertexConsumerBridge1201` bridged only
the chained abstract methods, so the interface default decomposed the packed call into the chained
bridges, which landed in the mod's no-op stubs. The bake captured zero quads, silently: empty model,
vanilla shadow, no error anywhere. The offline link check cannot see this — every reference resolves.

## Fix

`VertexConsumerBridge1201` now also synthesizes the packed whole-vertex `addVertex` on any consumer
that declares the legacy whole-vertex `vertex`, forwarding with the colour unpacked to floats
(`ClientCompat.colorR/G/B/A`). The chained bridges are unchanged, so chained-only consumers keep the
decomposition path. Generic: any capture-style consumer of this shape benefits, no mod-specific code.
Regression test: `VertexConsumerBridge1201Test` (5 cases).

## Verified

- New regression test passes.
- `checkLegacyMod` on the real `shincolle-kai-1.20.1-1.3.0.jar`: 0 unresolved, verify 0 findings, the
  only soft links remain the two unrelated ones (`NbtIo.parseCompressed`,
  `ItemStack.appendEnchantmentNames`). With `-PkeepDir`, the translated `QuadCaptureConsumer` now
  carries the packed `addVertex` bridge (method count 12599 → 12600).
- Gate equivalent (`compileJava --rerun`, `generateShimIndex`, `check`): see commit message.

## Not verified

- **No real client run.** The model becoming visible is inferred from the bytecode contract, not seen.
  Retest: replace the jar, spawn a legacy ship (e.g. Shimakaze), confirm the model renders. A loader
  change re-translates by itself (cache key holds the loader content hash); deleting the instance's
  `.legacyconnector/cache` is harmless if in doubt.
- Kashima and Yukikaze are data-defined ships on the GeckoLib path (`GenericShipRenderer`), a different
  renderer from the legacy `ShipEntityRenderer` this fix addresses. Whether they were visible before is
  unconfirmed; if they are still invisible after this fix, the GeckoLib path has a second break to find.
