# GUI shift release and settings-screen blur (2026-12-11)

Reported from a real client (NeoForge 21.1.268, branch build 0.5.6-snapshot) after the Mekanism bridge retest passed.

## AccessChest+ (1.7.10) buttons stuck in their Shift form

Symptom: in the AccessChest+ GUI, pressing Shift swaps the sort/eject buttons for the store-inventory/store-equipment
buttons, and releasing Shift did not swap them back until the GUI was reopened.

Cause: `GuiAccessChest.handleKeyboardInput` calls `updateButtonsDisplay(isShiftKeyDown())`; 1.7.10 ran
`handleKeyboardInput` for releases too, but `LegacyContainerScreen` (1.7.10) never forwarded `keyReleased` to the
legacy GUI. The 1.12.2 container screen and both non-container hosted screens already did.

Fix: `LegacyContainerScreen.keyReleased` forwards to `legacy.mcc$keyReleased` when `customKeys`, mirroring
`LegacyContainerScreen1122`. Regression guard: `LegacyContainerScreenKeyReleaseTest` (declared-method check only;
the behaviour itself needs a client).

## ShinColle Kai ship settings screen blurred

Symptom: the ship AI settings screen (設定 button) rendered its panel, text and checkboxes blurred; only the
音声/close widgets were sharp.

Cause: the common 1.20.1 pattern — `renderBackground(graphics)` first, panel/text next, `super.render` last for
the widgets. `ClientCompat.renderBackground` only recorded a request, and the synthesized gate
(`Mc1201Migration.addScreenBackgroundGate`) honoured it when `super.render` called the 1.21.1
`renderBackground(graphics, x, y, partialTick)`, whose blur covers everything drawn so far: the panel and text,
but not the widgets drawn after it.

Fix: `ClientCompat.renderBackground` records the request and immediately calls
`screen.renderBackground(graphics, 0, 0, 0.0F)`, so the gate draws the blur under the content the mod draws next
and finds no request left at `super.render` time. A screen without the gate (container screen) draws its
background directly at the call; the recorded request is cleared either way. Regression test:
`ClientCompatRenderBackgroundTest`.

## Still open

AccessChest+ shift-click from the chest side does not move items to the player inventory, while player-to-chest
works. Not yet diagnosed: the mod's server container implements `transferStackInSlot` (chest side merges into the
player slots via the verbatim `mergeItemStack` shim; player side uses its own `customMergeItemStack` writing
straight into the repository), the client container's `transferStackInSlot` returns null, and slot indices align
at scroll 0 (96 chest + 36 player on both sides). Needs a client log from a shift-click attempt, or a local
reproduction, before guessing. Test jar kept outside the repo (never commit test mods).

## Verification

Gate equivalent and targeted tests run locally; neither fix has been run in a real client yet — the reporter's
retest is the confirmation.
