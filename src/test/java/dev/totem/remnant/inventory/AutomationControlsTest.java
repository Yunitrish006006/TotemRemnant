package dev.totem.remnant.inventory;

import dev.totem.remnant.upgrade.AutomationFilter;
import dev.totem.remnant.upgrade.AutomationFilter.Channel;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AutomationControlsTest {
    @Test void actionsHaveDistinctIdsAndFitVanillaPackets() {
        var ids = new HashSet<>(Set.of(BackpackMenu.ENDER_ACCESS_BUTTON_ID, BackpackMenu.EQUIP_BUTTON_ID));
        for (Channel channel : Channel.values()) {
            assertTrue(ids.add(AutomationControls.button(channel, AutomationControls.TOGGLE)));
            assertTrue(ids.add(AutomationControls.button(channel, AutomationControls.CYCLE)));
            for (int i = 0; i < AutomationFilter.SIZE; i++) {
                assertTrue(ids.add(AutomationControls.button(channel, AutomationControls.SET + i)));
                assertTrue(ids.add(AutomationControls.button(channel, AutomationControls.CLEAR + i)));
            }
        }
        assertTrue(ids.stream().allMatch(id -> id > 0 && id <= 127));
        for (int slot = 0; slot < BackpackLayout.LIMIT; slot++) {
            assertTrue(ids.add(BackpackLayout.PIN + slot));
            assertTrue(ids.add(BackpackLayout.REMEMBER + slot));
        }
        assertTrue(AutomationControls.DATA_SIZE + 5 + BackpackLayout.LIMIT + 4 <= 128);
    }
}
