package org.kylepitcock.legacyconnector.v1_7_10.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import legacyconnector.v1_7_10.net.minecraft.client.settings.GameSettings;
import legacyconnector.v1_7_10.net.minecraft.client.settings.KeyBinding;
import org.junit.jupiter.api.Test;

class GameSettingsKeyBindingTest {
    @Test
    void vanillaCommandBindingIsInitializedWithoutRegisteringANewControl() {
        GameSettings settings = new GameSettings();
        assertNotNull(settings.keyBindCommand);
        assertEquals("key.command", settings.keyBindCommand.getKeyDescription());
        assertFalse(KeyBinding.mcc$registered().contains(settings.keyBindCommand));
    }
}
