# Compatibility follow-up (2026-12-10)

Branch: fix/legacy-key-and-datapack-sync, based on ee71ebb.

- 1.7.10: a legacy GUI reads GameSettings.field_74323_J and calls KeyBinding.getKeyCode on the result. The field was absent from the handwritten shim. It now wraps the native command key mapping, following the existing chat mapping. A regression test checks initialization and that the wrapper does not register another control.
- 1.20.1: OnDatapackSyncEvent.getPlayers(): List is absent in the target event. The loader now rewrites the old call and lambda method reference to a helper preserving the Forge list semantics (joining player only, or all players on a reload). Native event dispatch is unchanged.
- The project gate failed even before changes: Gradle 8.8 download is blocked by this environment's network policy. No real game client/server was run. A temporary offline harness (JDK internal ASM and assertion equivalents, not the Gradle test suite) passed all 19 CallRewrites1201Test cases, including the three added cases. The mod-specific policy checker passed. Run the full gate and actual client tests on a configured development machine.
- Retest: open the legacy chest GUI and exercise chat/command key handling; then join a world and reload data packs with a Forge mod using the old getPlayers API, checking recipient selection and successful sync. No compatibility rating was changed.
