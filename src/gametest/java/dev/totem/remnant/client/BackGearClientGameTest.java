package dev.totem.remnant.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.totem.core.api.v1.client.observer.*;
import dev.totem.remnant.client.screen.BackpackSidebarLayout;
import dev.totem.remnant.inventory.BackGear;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

import java.util.concurrent.atomic.AtomicInteger;

import static dev.totem.remnant.registry.RemnantItemRegistration.BACKPACK_STANDARD;

@SuppressWarnings("UnstableApiUsage")
public final class BackGearClientGameTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        try (var world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                player.setGameMode(GameType.SURVIVAL);
                player.getInventory().clearContent();
                player.getInventory().setItem(10, new ItemStack(Items.ELYTRA));
                player.getInventory().setItem(11, new ItemStack(Items.DIAMOND_CHESTPLATE));
                player.inventoryMenu.broadcastFullState();
            });
            context.waitFor(c -> !c.player.isCreative() && c.player.getInventory().getItem(10).is(Items.ELYTRA));
            context.runOnClient(c -> c.setScreenAndShow(new InventoryScreen(c.player)));
            context.waitForScreen(InventoryScreen.class);
            var provider = context.computeOnClient(c -> ObserverScreenProviders.discover().get("remnant_sidebar"));
            var initial = context.computeOnClient(c -> provider.capture(c.gui.screen(), 1).orElseThrow());
            picture(context, "gear-empty");
            click(context, 52, 92);
            click(context, 16, 34);
            click(context, 34, 92);
            click(context, 85, 34);
            world.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                var pack = new ItemStack(BACKPACK_STANDARD);
                pack.set(DataComponents.CUSTOM_NAME, Component.literal("Trail Pack"));
                player.getInventory().setItem(9, pack);
                player.inventoryMenu.broadcastFullState();
            });
            context.waitFor(c -> c.player.getInventory().getItem(9).is(BACKPACK_STANDARD));
            click(context, 16, 92);
            click(context, 85, 16);
            picture(context, "gear-equipped");
            context.waitTicks(6);
            world.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                if (!player.getItemBySlot(BackGear.PACK).is(BACKPACK_STANDARD)
                        || !player.getItemBySlot(BackGear.WINGS).is(Items.ELYTRA)
                        || !player.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE))
                    throw new AssertionError("Server equipment did not match the clicked slots " + player.getItemBySlot(BackGear.PACK) + " " + player.getItemBySlot(BackGear.WINGS) + " " + player.getItemBySlot(EquipmentSlot.CHEST) + " cursor " + player.inventoryMenu.getCarried());
            });
            var next = context.computeOnClient(c -> provider.capture(c.gui.screen(), 2).orElseThrow());
            if (next.slots().stream().anyMatch(s -> s.has(DataComponents.CUSTOM_NAME)))
                throw new AssertionError("Private name captured");
            var stops = new AtomicInteger();
            context.runOnClient(c -> {
                var handle = provider.create(new ObserverScreenContext(c.player.getUUID(), "Target", stops::incrementAndGet), initial);
                c.setScreenAndShow(handle.screen());
                var screen = (InventoryScreen)handle.screen();
                var menu = screen.getMenu();
                if (menu.getSlot(BackGear.PACK_SLOT).hasItem()) throw new AssertionError("Leaked viewer gear");
                handle.applySnapshot(next);
                handle.applySnapshot(initial);
                handle.applySnapshot(new ObserverScreenSnapshot(initial.familyId(), "crafting", 1, 3,
                        initial.title(), initial.slots(), initial.data(), initial.metadata(), initial.ownerPayload()));
                handle.applyCursor(new ObserverRemoteCursor(2, 80, 60, 320, 240, new ItemStack(Items.DIAMOND, 3)));
                handle.applyCursor(new ObserverRemoteCursor(1, 0, 0, 320, 240, ItemStack.EMPTY));
                var layout = (BackpackSidebarLayout)screen;
                var event = new MouseButtonEvent(layout.remnant$left()+85, layout.remnant$top()+16, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
                ClientPacketProbe.reset();
                screen.mouseClicked(event,false);
                screen.mouseDragged(event,2,3);
                screen.mouseReleased(event);
                screen.mouseScrolled(80,60,0,-1);
                screen.keyPressed(new KeyEvent(69,0,0,false));
                screen.charTyped(new CharacterEvent('x'));
                if (!menu.getSlot(BackGear.PACK_SLOT).getItem().is(BACKPACK_STANDARD)
                        || !menu.getSlot(BackGear.WINGS_SLOT).getItem().is(Items.ELYTRA)
                        || !menu.getSlot(6).getItem().is(Items.DIAMOND_CHESTPLATE)
                        || menu.getCarried().getCount()!=3 || ClientPacketProbe.sends()!=0
                        || provider.capture(screen,4).isPresent() || stops.get()!=0)
                    throw new AssertionError("Observer gear, input or cursor invalid");
            });
            picture(context, "gear-observer");
            context.runOnClient(c -> {
                ClientPacketProbe.reset();
                c.gui.screen().keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE,0,0,false));
                c.gui.screen().onClose();
                c.setScreenAndShow(null);
                if (stops.get()!=1 || ClientPacketProbe.sends()!=0) throw new AssertionError("Observer close");
                c.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                c.gui.hud.toggle();
            });
            context.waitTicks(15);
            context.takeScreenshot("gear-worn");
            context.runOnClient(c -> {
                c.options.setCameraType(CameraType.FIRST_PERSON);
                c.gui.hud.toggle();
            });
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().setGameMode(GameType.CREATIVE));
            context.waitFor(c -> c.player.isCreative());
            context.runOnClient(c -> c.setScreenAndShow(new CreativeModeInventoryScreen(c.player, c.level.enabledFeatures(), false)));
            context.waitForScreen(CreativeModeInventoryScreen.class);
            click(context, 179, 148);
            picture(context, "gear-creative");
            var creative = context.computeOnClient(c -> ObserverScreenProviders.discover().get("remnant_gear"));
            var equipped = context.computeOnClient(c -> creative.capture(c.gui.screen(), 2).orElseThrow());
            click(context, 142, 18);
            click(context, 17, 62);
            context.waitTicks(5);
            world.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                if (!player.getItemBySlot(BackGear.PACK).isEmpty() || !player.getInventory().getItem(9).is(BACKPACK_STANDARD))
                    throw new AssertionError("Creative gear removal not synced");
            });
            var removed = context.computeOnClient(c -> creative.capture(c.gui.screen(), 1).orElseThrow());
            click(context, 17, 62);
            click(context, 142, 18);
            context.waitTicks(5);
            world.getServer().runOnServer(server -> {
                if (!server.getPlayerList().getPlayers().getFirst().getItemBySlot(BackGear.PACK).is(BACKPACK_STANDARD))
                    throw new AssertionError("Creative gear placement not synced");
            });
            click(context, 14, -14);
            context.runOnClient(c -> {
                if (creative.capture(c.gui.screen(), 3).isPresent()) throw new AssertionError("Captured creative catalog");
            });
            context.setScreen(() -> null);
            context.waitTicks(4);
            context.runOnClient(c -> {
                var local = c.player.containerMenu;
                ClientPacketProbe.reset();
                var view = creative.create(new ObserverScreenContext(c.player.getUUID(), "Target", stops::incrementAndGet), removed);
                c.setScreenAndShow(view.screen());
                var screen = (CreativeModeInventoryScreen)view.screen();
                var menu = screen.getMenu();
                if (!screen.isInventoryOpen() || menu.getSlot(BackGear.PACK_SLOT - InventoryMenu.ARMOR_SLOT_START).hasItem()
                        || !c.player.getItemBySlot(BackGear.PACK).is(BACKPACK_STANDARD))
                    throw new AssertionError("Creative viewer shared local inventory");
                view.applySnapshot(equipped);
                view.applySnapshot(removed);
                view.applyCursor(new ObserverRemoteCursor(2, 70, 55, 320, 240, new ItemStack(Items.APPLE, 6)));
                view.applyCursor(new ObserverRemoteCursor(1, 0, 0, 320, 240, ItemStack.EMPTY));
                var layout = (BackpackSidebarLayout)screen;
                var event = new MouseButtonEvent(layout.remnant$left()+142, layout.remnant$top()+18,
                        new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
                screen.mouseClicked(event, false);
                screen.mouseDragged(event, 2, 3);
                screen.mouseReleased(event);
                screen.mouseScrolled(80,60,0,-1);
                screen.keyPressed(new KeyEvent(69,0,0,false));
                screen.charTyped(new CharacterEvent('x'));
                if (!menu.getSlot(BackGear.PACK_SLOT - InventoryMenu.ARMOR_SLOT_START).getItem().is(BACKPACK_STANDARD)
                        || !menu.getSlot(BackGear.WINGS_SLOT - InventoryMenu.ARMOR_SLOT_START).getItem().is(Items.ELYTRA)
                        || menu.getCarried().getCount()!=6 || local != c.player.containerMenu
                        || ClientPacketProbe.sends()!=0 || creative.capture(screen,4).isPresent())
                    throw new AssertionError("Creative projection mismatch " + menu.getSlot(41).getItem() + " " + menu.getSlot(42).getItem() + " " + menu.getCarried() + ", packets " + ClientPacketProbe.sends() + ", changed local " + (local != c.player.containerMenu));
            });
            picture(context, "gear-creative-observer");
            context.runOnClient(c -> {
                ClientPacketProbe.reset();
                c.gui.screen().keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE,0,0,false));
                c.gui.screen().onClose();
                c.setScreenAndShow(null);
                if (stops.get()!=2 || ClientPacketProbe.sends()!=0) throw new AssertionError("Creative observer close");
            });
        }
    }

    private static void picture(ClientGameTestContext context, String name) {
        context.getInput().setCursorPos(15,15);
        context.runOnClient(c -> c.gui.toastManager().clear());
        context.waitTicks(6);
        context.takeScreenshot(name);
    }

    private static void click(ClientGameTestContext context, int x, int y) {
        int[] pos = context.computeOnClient(c -> {
            var layout = (BackpackSidebarLayout)c.gui.screen();
            var window = c.getWindow();
            return new int[]{
                (int)Math.round((layout.remnant$left()+x) * (double)window.getScreenWidth() / window.getGuiScaledWidth()),
                (int)Math.round((layout.remnant$top()+y) * (double)window.getScreenHeight() / window.getGuiScaledHeight())};
        });
        context.getInput().setCursorPos(pos[0], pos[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(4);
    }
}
