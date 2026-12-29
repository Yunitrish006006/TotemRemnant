package dev.totem.remnant.client.screen;

import dev.totem.core.api.v1.client.observer.*;
import dev.totem.remnant.inventory.BackGear;
import net.minecraft.client.ClientRecipeBook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.*;
import net.minecraft.client.multiplayer.chat.ChatAbilities;
import net.minecraft.client.player.ItemActivation;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import com.mojang.authlib.GameProfile;
import net.minecraft.network.chat.Component;
import net.minecraft.stats.StatsCounter;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

import static dev.totem.remnant.client.screen.RemnantBackpackObserverScreenProvider.displayStack;

/** Only the inventory tab has Remnant slots. The catalog and search text are never captured. */
public final class CreativeGearObserver implements ObserverScreenProvider, Predicate<Screen> {
    // Mojang omits the crafting result and grid from the creative inventory tab.
    private static final int FIRST = net.minecraft.world.inventory.InventoryMenu.ARMOR_SLOT_START;
    private static final int COUNT = BackGear.WINGS_SLOT + 1 - FIRST;
    private static Minecraft client() {
        var client = Minecraft.getInstance();
        if (!client.isSameThread()) throw new IllegalStateException("Creative gear requires client thread");
        return client;
    }

    @Override public String familyId() { return "remnant_gear"; }
    @Override public int protocolVersion() { return 1; }
    @Override public Set<String> variants() { return Set.of("creative_inventory"); }
    @Override public boolean test(Screen screen) {
        return screen instanceof CreativeModeInventoryScreen creative && screen.getClass() == CreativeModeInventoryScreen.class
                && creative.isInventoryOpen() && creative.getMenu().slots.size() >= COUNT;
    }

    @Override public Optional<ObserverScreenSnapshot> capture(Screen screen, long sequence) {
        client();
        if (!test(screen)) return Optional.empty();
        var menu = ((CreativeModeInventoryScreen)screen).getMenu();
        var slots = menu.slots.stream().limit(COUNT).map(slot -> displayStack(slot.getItem())).toList();
        return Optional.of(new ObserverScreenSnapshot(familyId(), "creative_inventory", 1, sequence,
                Component.translatable("container.inventory"), slots, new int[0], Map.of(), new byte[0]));
    }

    private boolean valid(ObserverScreenSnapshot snapshot) {
        return supports(snapshot) && snapshot.slots().size() == COUNT && snapshot.data().length == 0
                && snapshot.metadata().isEmpty() && snapshot.ownerPayload().length == 0;
    }

    @Override public ObserverScreenHandle create(ObserverScreenContext context, ObserverScreenSnapshot initial) {
        var mc = client();
        if (!valid(initial) || mc.player == null) throw new IllegalArgumentException("Invalid creative gear state");
        // The native ItemPickerMenu constructor sets its owner's containerMenu. Give it a detached owner.
        var owner = new LocalPlayer(mc, mc.level, mc.player.connection, new StatsCounter(), new ClientRecipeBook(),
                Input.EMPTY, false, ChatAbilities.NO_RESTRICTIONS, new ItemActivation());
        var target = new RemotePlayer(mc.level, new GameProfile(context.targetId(), context.targetName()));
        target.setId(-1 - (context.targetId().hashCode() & 0x7ffffffe));
        owner.getAbilities().instabuild = true;
        var view = new View(owner, target, context.stopObserving());
        var handle = new ObserverScreenHandle() {
            private long sequence = -1, cursorSequence = -1;
            @Override public Screen screen() { client(); return view; }
            @Override public void applySnapshot(ObserverScreenSnapshot next) {
                client();
                if (view.stopped || !valid(next) || next.sequence() <= sequence) return;
                var slots = next.slots();
                for (int i = 0; i < COUNT; i++) target.inventoryMenu.getSlot(FIRST + i).set(displayStack(slots.get(i)));
                sequence = next.sequence();
            }
            @Override public void applyCursor(ObserverRemoteCursor next) {
                client();
                if (view.stopped || next.sequence() <= cursorSequence) return;
                view.cursor = next;
                view.getMenu().setCarried(displayStack(next.carriedStack()));
                cursorSequence = next.sequence();
            }
        };
        handle.applySnapshot(initial);
        return handle;
    }

    public static final class View extends CreativeModeInventoryScreen implements ObserverReadOnlyScreen {
        public final LocalPlayer owner;
        public final RemotePlayer target;
        public final CreativeModeTab tab;
        private final Runnable stop;
        private boolean stopped;
        private View(LocalPlayer owner, RemotePlayer target, Runnable stop) {
            super(owner, owner.connection.enabledFeatures(), false);
            this.owner = owner;
            this.target = target;
            this.stop = stop;
            this.tab = CreativeModeTabs.tabs().stream().filter(t -> t.getType() == CreativeModeTab.Type.INVENTORY)
                    .findFirst().orElseThrow();
        }
        @Override public boolean totem$isObserverReadOnly() { return true; }
        dev.totem.core.api.v1.client.observer.ObserverRemoteCursor cursor;
        @Override public void extractCarriedItem(GuiGraphicsExtractor graphics) {
            if (cursor != null && !menu.getCarried().isEmpty()) {
                int x = (int) cursor.screenX(0, width) - 8;
                int y = (int) cursor.screenY(0, height) - 8;
                graphics.item(menu.getCarried(), x, y);
                graphics.itemDecorations(font, menu.getCarried(), x, y);
            }
        }
        @Override public void extractRenderState(GuiGraphicsExtractor graphics) {
            super.extractRenderState(graphics);
            if (cursor != null) {
                int x = (int) cursor.screenX(0, width);
                int y = (int) cursor.screenY(0, height);
                graphics.fill(x - 3, y, x + 4, y + 1, 0xFFFFFFFF);
                graphics.fill(x, y - 3, x + 1, y + 4, 0xFFFFFFFF);
            }
        }
        @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubled) { return true; }
        @Override public boolean mouseReleased(MouseButtonEvent e) { return true; }
        @Override public boolean mouseDragged(MouseButtonEvent e, double x, double y) { return true; }
        @Override public boolean mouseScrolled(double x, double y, double dx, double dy) { return true; }
        @Override public boolean keyPressed(KeyEvent e) { if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) onClose(); return true; }
        @Override public boolean keyReleased(KeyEvent e) { return true; }
        @Override public boolean charTyped(CharacterEvent e) { return true; }
        @Override public boolean preeditUpdated(PreeditEvent e) { return true; }
        @Override protected void slotClicked(net.minecraft.client.gui.components.inventory.SlotWidget slot, int index, int button, ContainerInput input) { }
        @Override protected void handleSlotStateChanged(int a, int b, boolean c) { }
        @Override public void containerTick() { }
        @Override public void removed() { }
        @Override public void onClose() { if (!stopped) { stopped = true; stop.run(); } }
    }
}
