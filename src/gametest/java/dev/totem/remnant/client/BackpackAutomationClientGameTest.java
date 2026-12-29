package dev.totem.remnant.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.totem.core.api.v1.client.observer.ObserverRemoteCursor;
import dev.totem.core.api.v1.client.observer.ObserverScreenContext;
import dev.totem.core.api.v1.client.observer.ObserverScreenProviders;
import dev.totem.core.api.v1.client.observer.ObserverScreenSnapshot;
import dev.totem.remnant.client.screen.BackpackScreen;
import dev.totem.remnant.inventory.BackpackMenu;
import dev.totem.remnant.registry.RemnantItemRegistration;
import dev.totem.remnant.upgrade.AutomationFilter.Channel;
import dev.totem.remnant.upgrade.AutomationFilter.Mode;
import dev.totem.remnant.upgrade.BackpackUpgradeData;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** Exercise production controls and a detached read-only view through the registered provider. */
@SuppressWarnings("UnstableApiUsage")
public final class BackpackAutomationClientGameTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        try (var world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            context.getInput().resizeWindow(1280, 720);
            world.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                var bag = new ItemStack(RemnantItemRegistration.BACKPACK_ADVANCED);
                var sample = new ItemStack(Items.RAW_IRON, 7);
                sample.set(DataComponents.CUSTOM_NAME, Component.literal("Private sample name"));
                bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(sample)));
                BackpackUpgradeData.write(bag, List.of(
                        new ItemStack(RemnantItemRegistration.UPGRADE_MATCHING_PICKUP),
                        new ItemStack(RemnantItemRegistration.UPGRADE_COMPACTION),
                        new ItemStack(RemnantItemRegistration.UPGRADE_CRAFTING)), 3);
                player.setItemInHand(InteractionHand.MAIN_HAND, bag);
                player.inventoryMenu.broadcastFullState();
                bag.use(player.level(), player, InteractionHand.MAIN_HAND);
            });
            context.waitForScreen(BackpackScreen.class);
            context.waitFor(c -> ((BackpackScreen)c.gui.screen()).getMenu().isCraftingEnabled());
            var provider = context.computeOnClient(c -> ObserverScreenProviders.discover().get("remnant_backpack"));
            var initial = context.computeOnClient(c -> provider.capture(c.gui.screen(), 1).orElseThrow());
            require(!initial.slots().getFirst().has(DataComponents.CUSTOM_NAME), "Private text in projection");
            click(context, 225, 150);
            context.waitFor(c -> ((BackpackMenu)c.player.containerMenu).automation().filter(Channel.PICKUP).mode() == Mode.ALLOW);
            click(context, 16, 26);
            context.waitFor(c -> c.player.containerMenu.getCarried().getCount() == 7);
            click(context, 192, 171);
            context.waitFor(c -> ((BackpackMenu)c.player.containerMenu).automation().filter(Channel.PICKUP)
                    .samples().getFirst() == Items.RAW_IRON);
            require(context.computeOnClient(c -> c.player.containerMenu.getCarried().getCount() == 7), "Sample was consumed");
            context.getInput().pressMouse(3);
            context.waitFor(c -> ((BackpackMenu)c.player.containerMenu).automation().filter(Channel.PICKUP)
                    .samples().getFirst() == Items.AIR);
            click(context, 192, 171);
            context.waitFor(c -> ((BackpackMenu)c.player.containerMenu).automation().filter(Channel.PICKUP)
                    .samples().getFirst() == Items.RAW_IRON);
            // Ghost slots consume presses before vanilla sees them. Separate the two real slot clicks
            // so vanilla does not combine them into a double-click collection.
            context.waitTicks(8);
            click(context, 16, 26);
            context.waitFor(c -> c.player.containerMenu.getCarried().isEmpty()
                    && c.player.containerMenu.getSlot(0).getItem().getCount() == 7);
            context.takeScreenshot("backpack-pickup-allow-list");
            context.runOnClient(c -> {
                var screen = (BackpackScreen)c.gui.screen();
                int x = (screen.width - 176) / 2 - 51 + 16;
                int y = (screen.height - 168) / 2 + 26;
                screen.mouseClicked(new MouseButtonEvent(x, y, new MouseButtonInfo(
                        InputConstants.MOUSE_BUTTON_RIGHT, InputConstants.MOD_ALT)), false);
                screen.mouseClicked(new MouseButtonEvent(x + 36, y, new MouseButtonInfo(
                        InputConstants.MOUSE_BUTTON_LEFT, InputConstants.MOD_ALT)), false);
            });
            context.waitFor(c -> ((BackpackMenu)c.player.containerMenu).layout().locked(2)
                    && ((BackpackMenu)c.player.containerMenu).layout().rule(0) > 0);
            click(context, 203, 133);
            context.waitFor(c -> ((BackpackScreen)c.gui.screen()).selectedChannel() == Channel.COMPACTION);
            click(context, 255, 133);
            context.waitFor(c -> !((BackpackMenu)c.player.containerMenu).automation().filter(Channel.COMPACTION).enabled());
            context.waitTicks(3);
            context.takeScreenshot("backpack-compaction-paused");
            click(context, 118, 78);
            context.runOnClient(c -> {
                ClientPacketProbe.reset();
                for (int ch : "raw_iron".codePoints().toArray())
                    require(c.gui.screen().charTyped(new CharacterEvent(ch)), "Search did not capture text");
                require(ClientPacketProbe.sends() == 0, "Search sent a packet");
            });
            context.waitTicks(3);
            context.takeScreenshot("backpack-search-and-layout");
            var next = context.computeOnClient(c -> provider.capture(c.gui.screen(), 2).orElseThrow());
            int[] mask = next.data();
            require(mask[mask.length - 4] == 1 && mask[mask.length - 3] == 1
                    && next.metadata().isEmpty() && next.ownerPayload().length == 0
                    && !next.title().getString().contains("raw_iron"), "Search mask or privacy failure");
            context.runOnClient(c -> c.player.closeContainer());
            context.waitForScreen(null);
            var stops = new AtomicInteger();
            var handle = context.computeOnClient(c -> {
                var result = provider.create(new ObserverScreenContext(c.player.getUUID(), "Target", stops::incrementAndGet), initial);
                c.setScreenAndShow(result.screen());
                return result;
            });
            context.waitTicks(3);
            context.runOnClient(c -> {
                var screen = (BackpackScreen)handle.screen();
                var menu = screen.getMenu();
                require(menu.automation().filter(Channel.PICKUP).mode() == Mode.DEFAULT, "Invalid initial state");
                handle.applySnapshot(next);
                handle.applySnapshot(initial);
                for (var invalid : List.of("other", "death", "version")) {
                    handle.applySnapshot(new ObserverScreenSnapshot(invalid.equals("other") ? "other" : initial.familyId(),
                            invalid.equals("death") ? "death" : "", invalid.equals("version") ? 2 : 1, 3,
                            initial.title(), initial.slots(), initial.data(), initial.metadata(), initial.ownerPayload()));
                }
                require(menu.layout().locked(2) && menu.layout().rule(0) > 0
                        && screen.selectedChannel() == Channel.COMPACTION && !menu.automation().filter(Channel.COMPACTION).enabled()
                        && menu.automation().filter(Channel.PICKUP).mode() == Mode.ALLOW, "Stale or foreign update applied");
                handle.applyCursor(new ObserverRemoteCursor(3, 80, 60, 320, 240, new ItemStack(Items.DIAMOND, 3)));
                handle.applyCursor(new ObserverRemoteCursor(2, 0, 0, 320, 240, ItemStack.EMPTY));
                ClientPacketProbe.reset();
                var event = new MouseButtonEvent(screen.width / 2.0 + 116, (screen.height - 168) / 2.0 + 133,
                        new MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0));
                screen.mouseClicked(event, false);
                screen.mouseDragged(event, 2, 3);
                screen.mouseReleased(event);
                screen.mouseScrolled(80, 60, 0, -1);
                screen.keyPressed(new KeyEvent(69, 0, 0, false));
                screen.charTyped(new CharacterEvent('x'));
                require(menu.getCarried().getCount() == 3 && !menu.automation().filter(Channel.COMPACTION).enabled()
                        && ClientPacketProbe.sends() == 0 && stops.get() == 0
                        && provider.capture(screen, 4).isEmpty(), "Read-only projection leaked input or packets");
            });
            context.waitTicks(3);
            context.takeScreenshot("backpack-automation-observer");
            context.runOnClient(c -> {
                ClientPacketProbe.reset();
                handle.screen().keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 0, 0, false));
                require(stops.get() == 1, "Escape did not stop observation");
                handle.screen().onClose();
                c.setScreenAndShow(null);
                require(stops.get() == 1 && ClientPacketProbe.sends() == 0, "Observer did not stop exactly once");
            });
            world.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                var bag = new ItemStack(RemnantItemRegistration.BACKPACK_ADVANCED);
                BackpackUpgradeData.write(bag, List.of(
                        new ItemStack(RemnantItemRegistration.UPGRADE_REFILL),
                        new ItemStack(RemnantItemRegistration.UPGRADE_FEEDING),
                        new ItemStack(RemnantItemRegistration.UPGRADE_CRAFTING)), 3);
                player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.STONE, 4))));
                player.getInventory().setItem(1, new ItemStack(Items.STONE, 63));
                player.setItemInHand(InteractionHand.MAIN_HAND, bag);
                player.inventoryMenu.broadcastFullState();
                bag.use(player.level(), player, InteractionHand.MAIN_HAND);
            });
            context.waitForScreen(BackpackScreen.class);
            context.waitFor(c -> ((BackpackScreen)c.gui.screen()).selectedChannel() == Channel.REFILL);
            // Drive the actual end-of-server-tick listener with the pack still open.
            context.waitFor(c -> c.player.getInventory().getItem(1).getCount() == 64
                    && c.player.containerMenu.getSlot(0).getItem().getCount() == 3);
            click(context, 225, 150);
            context.waitFor(c -> ((BackpackMenu)c.player.containerMenu).automation().filter(Channel.REFILL).mode() == Mode.ALLOW);
            context.getInput().setCursorPos(15, 15);
            context.runOnClient(c -> c.gui.toastManager().clear());
            context.waitTicks(5);
            context.takeScreenshot("backpack-refill-allow-list");
            click(context, 203, 133);
            context.waitFor(c -> ((BackpackScreen)c.gui.screen()).selectedChannel() == Channel.FEEDING);
            click(context, 255, 133);
            context.waitFor(c -> !((BackpackMenu)c.player.containerMenu).automation().filter(Channel.FEEDING).enabled());
            context.getInput().setCursorPos(15, 15);
            context.runOnClient(c -> c.gui.toastManager().clear());
            context.waitTicks(5);
            context.takeScreenshot("backpack-feeding-paused");
            context.runOnClient(c -> {
                var snapshot = provider.capture(c.gui.screen(), 5).orElseThrow();
                var view = provider.create(new ObserverScreenContext(c.player.getUUID(), "Target", () -> {}), snapshot);
                var projected = (BackpackScreen)view.screen();
                require(projected.selectedChannel() == Channel.FEEDING
                        && projected.getMenu().automation().filter(Channel.REFILL).mode() == Mode.ALLOW
                        && !projected.getMenu().automation().filter(Channel.FEEDING).enabled(), "Supply projection mismatch");
                c.player.closeContainer();
            });
        }
    }

    private static void click(ClientGameTestContext context, int x, int y) {
        int[] pos = context.computeOnClient(c -> {
            var screen = c.gui.screen();
            var window = c.getWindow();
            return new int[]{
                (int)Math.round(((screen.width - 176) / 2 - 51 + x) * (double)window.getScreenWidth() / window.getGuiScaledWidth()),
                (int)Math.round(((screen.height - 168) / 2 + y) * (double)window.getScreenHeight() / window.getGuiScaledHeight())};
        });
        context.getInput().setCursorPos(pos[0], pos[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(1);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
