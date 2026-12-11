package org.kylepitcock.legacyconnector.v1_7_10.client;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;

/**
 * 1.7.10's {@code handleKeyboardInput} ran for key releases too; a GUI polling {@code isShiftKeyDown} there
 * (AccessChest+ swaps its sort/eject buttons for store buttons while Shift is held) stayed in its Shift form
 * until reopened because the container screen never forwarded releases, unlike the 1.12.2 container screen
 * and the non-container hosted screens.
 */
class LegacyContainerScreenKeyReleaseTest {

    @Test
    void containerScreenForwardsKeyReleases() throws Exception {
        assertNotNull(LegacyContainerScreen.class.getDeclaredMethod("keyReleased", int.class, int.class, int.class));
    }
}
