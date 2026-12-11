package org.kylepitcock.legacyconnector.v1_7_10.gui;

import static org.junit.jupiter.api.Assertions.assertSame;

import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.inventory.Container;
import legacyconnector.v1_7_10.net.minecraft.inventory.InventoryBasic;
import legacyconnector.v1_7_10.net.minecraft.inventory.Slot;
import org.junit.jupiter.api.Test;

/**
 * Containers that rebuild their slot list at run time (AccessChest+ refreshes on scroll/filter, replacing every
 * Slot object with one pointing at a different repository index) must be followed by the modern menu slot:
 * capturing the Slot at menu creation left the GUI displaying the stale slots, so scrolling never changed the
 * contents shown.
 */
class LegacySlotRefreshTest {

    private static final class TestContainer extends Container {
        @Override
        public boolean canInteractWith(EntityPlayer player) {
            return true;
        }
    }

    @Test
    void menuSlotFollowsContainerSlotReplacement() {
        TestContainer container = new TestContainer();
        InventoryBasic inventory = new InventoryBasic("test", false, 27);
        Slot first = new Slot(inventory, 0, 0, 0);
        container.inventorySlots.add(first);
        LegacySlot menuSlot = new LegacySlot(container, 0, first);
        assertSame(first, menuSlot.legacy());

        // refreshSlot(): clear and re-add, the new slot pointing at another inventory index
        container.inventorySlots.clear();
        Slot refreshed = new Slot(inventory, 12, 0, 0);
        container.inventorySlots.add(refreshed);

        assertSame(refreshed, menuSlot.legacy(), "the menu slot must resolve the container's current slot");
    }
}
