package dev.totem.remnant.client.screen;

import dev.totem.core.api.v1.client.observer.ObserverRemoteCursor;
import dev.totem.core.api.v1.client.observer.ObserverScreenContext;
import dev.totem.core.api.v1.client.observer.ObserverScreenHandle;
import dev.totem.core.api.v1.client.observer.ObserverScreenProvider;
import dev.totem.core.api.v1.client.observer.ObserverScreenSnapshot;
import dev.totem.remnant.inventory.BackpackMenu;
import dev.totem.remnant.registry.RemnantDataComponents;
import dev.totem.remnant.inventory.BackpackLayout;
import dev.totem.remnant.inventory.AutomationControls;
import dev.totem.remnant.upgrade.AutomationFilter.Channel;
import net.minecraft.network.chat.Component;
import net.minecraft.core.component.DataComponents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.Set;
import java.util.Optional;
import java.util.Map;

/** Remnant-owned factory for the production backpack Screen. */
public final class RemnantBackpackObserverScreenProvider implements ObserverScreenProvider {
    // Keep the protocol-1 rows/upgrade prefix for existing Observer installations.
    private static final int VIEW_VERSION = 3;
    private static final int HEADER = 5;
    // Versions 1 and 2 had two channels of eleven integers each.
    private static final int LEGACY_LAYOUT = HEADER + 22;
    private static final int LEGACY_SIZE = LEGACY_LAYOUT + BackpackLayout.LIMIT + 4;
    private static final int LAYOUT = HEADER + AutomationControls.DATA_SIZE;
    private static final int MATCHES = LAYOUT + BackpackLayout.LIMIT;
    private static final int SIZE = MATCHES + 4;

    private static void clientThread() {
        if (!Minecraft.getInstance().isSameThread()) throw new IllegalStateException("Backpack Observer requires client thread");
    }

    private boolean valid(ObserverScreenSnapshot snapshot) {
        if (!supports(snapshot)) return false;
        int[] data = snapshot.data();
        if (data.length != 2) {
            if (data.length == LEGACY_LAYOUT && data[2] == 1) {
                // Existing senders have no search or layout fields.
            } else if (data.length == SIZE && data[2] == VIEW_VERSION
                    || data.length == LEGACY_SIZE && data[2] == 2) {
                int matches = data.length - 4;
                if (data[matches] != 0 && data[matches] != 1) return false;
                for (int i = matches - BackpackLayout.LIMIT; i < matches; i++)
                    if (data[i] < BackpackLayout.LOCKED || data[i] >= net.minecraft.core.registries.BuiltInRegistries.ITEM.size())
                        return false;
            } else return false;
            if (data[3] < 0 || data[3] >= (data[2] < VIEW_VERSION ? 2 : Channel.values().length) || data[4] < 0
                    || data[4] > Math.max(0, data[0] - 6)) return false;
        }
        boolean death = snapshot.variant().equals("death");
        return data[0] >= 1 && data[0] <= 12 && (death ? data[1] == 0 : data[1] >= 1 && data[1] <= 4)
                && snapshot.slots().size() == data[0] * 9 + 36 + (death ? 0 : data[1] + 10);
    }

    private static ItemStack displayStack(ItemStack source) {
        if (source.isEmpty()) return ItemStack.EMPTY;
        // Omit private text, book contents, nested inventory data and custom NBT.
        var result = new ItemStack(source.getItem(), source.getCount());
        if (source.has(DataComponents.DYED_COLOR)) result.set(DataComponents.DYED_COLOR, source.get(DataComponents.DYED_COLOR));
        if (source.isDamaged()) result.setDamageValue(source.getDamageValue());
        if (source.hasFoil()) result.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        if (source.getItem() instanceof dev.totem.remnant.item.TieredBackpackItem tiered) {
            if (source.has(RemnantDataComponents.ACCENT))
                result.set(RemnantDataComponents.ACCENT, source.get(RemnantDataComponents.ACCENT));
            int count = tiered.tier().upgradeSlots();
            dev.totem.remnant.upgrade.BackpackUpgradeData.write(result,
                    dev.totem.remnant.upgrade.BackpackUpgradeData.read(source, count), count);
        }
        return result;
    }

    @Override public String familyId() { return "remnant_backpack"; }
    @Override public int protocolVersion() { return 1; }
    @Override public Set<String> variants() { return Set.of("", "death"); }

    @Override public Optional<ObserverScreenSnapshot> capture(Screen candidate, long sequence) {
        clientThread();
        if (!(candidate instanceof BackpackScreen screen) || screen.totem$isObserverReadOnly()) return Optional.empty();
        BackpackMenu menu = screen.getMenu();
        int[] data = new int[SIZE];
        data[0] = menu.getRowCount();
        data[1] = menu.upgradeSlotCount();
        data[2] = VIEW_VERSION;
        data[3] = screen.selectedChannel().ordinal();
        data[4] = screen.firstVisibleRow();
        for (int i = 0; i < AutomationControls.DATA_SIZE; i++) data[i + HEADER] = menu.automation().get(i);
        for (int i = 0; i < BackpackLayout.LIMIT; i++) data[LAYOUT + i] = menu.layout().rule(i);
        System.arraycopy(screen.searchMatches(), 0, data, MATCHES, 4);
        String title = menu.isDeathBackpack() ? "container.totem.death_backpack" : "container.totem.backpack." +
                switch (data[1]) {
                    case 2 -> "standard";
                    case 3 -> "advanced";
                    case 4 -> "netherite";
                    default -> "basic";
                };
        return Optional.of(new ObserverScreenSnapshot(familyId(), menu.isDeathBackpack() ? "death" : "", protocolVersion(), sequence,
                Component.translatable(title), menu.getItems().stream().map(RemnantBackpackObserverScreenProvider::displayStack).toList(),
                data, Map.of(), new byte[0]));
    }

    @Override public ObserverScreenHandle create(ObserverScreenContext context, ObserverScreenSnapshot snapshot) {
        clientThread();
        if (!valid(snapshot)) throw new IllegalArgumentException("Incompatible Remnant Observer snapshot");
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) throw new IllegalStateException("Observer player is unavailable");
        int[] data = snapshot.data();
        int rows = data[0];
        int upgradeSlots = data[1];
        Inventory detachedInventory = new Inventory(minecraft.player, new EntityEquipment());
        BackpackMenu menu = snapshot.variant().equals("death")
                ? BackpackMenu.deathClientSide(-1, detachedInventory, rows)
                : BackpackMenu.clientSide(-1, detachedInventory, rows, upgradeSlots);
        BackpackScreen screen = new BackpackScreen(menu, detachedInventory, snapshot.title(),
                true, context.stopObserving());
        return new Handle(screen, menu, snapshot);
    }

    private final class Handle implements ObserverScreenHandle {
        private final BackpackScreen screen;
        private final BackpackMenu menu;
        private long sequence = -1;
        private long cursorSequence = -1;
        private Handle(BackpackScreen screen, BackpackMenu menu, ObserverScreenSnapshot initial) {
            this.screen = screen; this.menu = menu; applySnapshot(initial);
        }
        @Override public Screen screen() { clientThread(); return screen; }
        @Override public void applySnapshot(ObserverScreenSnapshot snapshot) {
            clientThread();
            if (!valid(snapshot) || snapshot.data()[0] != menu.getRowCount() || snapshot.data()[1] != menu.upgradeSlotCount()
                    || !snapshot.variant().equals(menu.isDeathBackpack() ? "death" : "")
                    || snapshot.sequence() <= sequence) return;
            var items = new ArrayList<ItemStack>(menu.slots.size());
            var remoteSlots = snapshot.slots();
            for (int i = 0; i < menu.slots.size(); i++)
                items.add(i < remoteSlots.size() ? remoteSlots.get(i).copy() : ItemStack.EMPTY);
            menu.initializeContents((int)Math.min(Integer.MAX_VALUE, snapshot.sequence()), items, menu.getCarried());
            int[] data = snapshot.data();
            boolean hasLayout = data.length == SIZE || data.length == LEGACY_SIZE;
            int layout = hasLayout ? data.length - 4 - BackpackLayout.LIMIT : data.length;
            for (int i = 0; i < AutomationControls.DATA_SIZE; i++)
                menu.automation().set(i, HEADER + i < layout ? data[HEADER + i] : 0);
            for (int i = 0; i < BackpackLayout.LIMIT; i++)
                menu.layout().setRule(i, hasLayout ? data[layout + i] : 0);
            screen.applyMatches(hasLayout ? java.util.Arrays.copyOfRange(data, data.length - 4, data.length) : new int[4]);
            screen.applyObserverView(data.length == 2 ? Channel.PICKUP : Channel.values()[data[3]],
                    data.length == 2 ? 0 : data[4]);
            sequence = snapshot.sequence();
        }
        @Override public void applyCursor(ObserverRemoteCursor cursor) {
            clientThread();
            if (cursor.sequence() <= cursorSequence) return;
            cursorSequence = cursor.sequence();
            menu.setCarried(cursor.carriedStack());
            screen.setRemoteCursor(cursor);
        }
    }
}
