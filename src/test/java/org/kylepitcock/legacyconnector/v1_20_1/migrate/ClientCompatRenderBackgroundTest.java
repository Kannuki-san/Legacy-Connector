package org.kylepitcock.legacyconnector.v1_20_1.migrate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

/**
 * A 1.20.1 screen asks for its background at the top of {@code render}, draws its panel and text, then calls
 * {@code super.render} for the widgets. The background must be drawn at the explicit call: deferring it to
 * {@code super.render} (the gate in {@code Mc1201Migration.addScreenBackgroundGate} honouring a recorded request
 * there) blurred the panel and text and left only the widgets sharp.
 */
class ClientCompatRenderBackgroundTest {

    @Test
    void backgroundIsDrawnAtTheExplicitCallAndNoRequestIsLeftForSuperRender() {
        List<Boolean> requestedDuringDraw = new ArrayList<>();
        Screen screen = new Screen(Component.empty()) {
            @Override
            public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
                // stands in for the synthesized gate: it draws only while a request is recorded, consuming it
                requestedDuringDraw.add(ClientCompat.backgroundRequested(this));
            }
        };

        ClientCompat.renderBackground(screen, null);

        assertEquals(List.of(true), requestedDuringDraw, "the background draws immediately, while the request stands");
        assertFalse(ClientCompat.backgroundRequested(screen),
                "no request remains for super.render to blur the content drawn since");
    }
}
