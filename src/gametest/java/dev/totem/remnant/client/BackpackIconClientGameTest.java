package dev.totem.remnant.client;

import dev.totem.remnant.item.TieredBackpackItem;
import dev.totem.remnant.upgrade.BackpackUpgradeData;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import static dev.totem.remnant.registry.RemnantItemRegistration.*;

@SuppressWarnings("UnstableApiUsage")
public final class BackpackIconClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (var world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                var inventory = player.getInventory();
                int slot = 9;
                for (Item tier : List.of(BACKPACK_BASIC, BACKPACK_STANDARD, BACKPACK_ADVANCED, BACKPACK_NETHERITE)) {
                    inventory.setItem(slot, new ItemStack(tier));
                    ItemStack dyed = new ItemStack(tier);
                    dyed.set(DataComponents.DYED_COLOR, new DyedItemColor(0x4444dd));
                    inventory.setItem(slot++ + 5, dyed);
                }
                inventory.setItem(13, new ItemStack(DEATH_BACKPACK));
                slot = 18;
                for (Item module : List.of(UPGRADE_CRAFTING, UPGRADE_COMPACTION, UPGRADE_MATCHING_PICKUP,
                        UPGRADE_CAPACITY, UPGRADE_SOULBOUND_CHARGE, UPGRADE_ENDER_ACCESS, UPGRADE_BLAST_PROTECTION,
                        UPGRADE_FIRE_PROTECTION, UPGRADE_DESPAWN_PROTECTION, UPGRADE_VOID_PROTECTION,
                        UPGRADE_PERFECT_PRESERVATION)) {
                    inventory.setItem(slot++, bag(BACKPACK_BASIC, module));
                }
                inventory.setItem(1, bag(BACKPACK_BASIC, UPGRADE_REFILL));
                inventory.setItem(2, bag(BACKPACK_BASIC, UPGRADE_FEEDING));
                inventory.setItem(3, new ItemStack(UPGRADE_REFILL));
                inventory.setItem(4, new ItemStack(UPGRADE_FEEDING));
                inventory.setItem(29, bag(BACKPACK_ADVANCED, UPGRADE_CAPACITY, UPGRADE_CRAFTING, UPGRADE_CAPACITY));
                inventory.setItem(30, bag(BACKPACK_STANDARD, UPGRADE_CRAFTING, UPGRADE_CAPACITY));
                inventory.setItem(31, bag(BACKPACK_ADVANCED, UPGRADE_CRAFTING, UPGRADE_CAPACITY, UPGRADE_ENDER_ACCESS));
                inventory.setItem(32, bag(BACKPACK_NETHERITE, UPGRADE_CRAFTING, UPGRADE_CAPACITY,
                        UPGRADE_ENDER_ACCESS, UPGRADE_SOULBOUND_CHARGE));
                inventory.setItem(33, bag(BACKPACK_NETHERITE, UPGRADE_CAPACITY, UPGRADE_CAPACITY,
                        UPGRADE_CAPACITY, UPGRADE_CAPACITY));
                inventory.setItem(34, bag(BACKPACK_NETHERITE, UPGRADE_CAPACITY, UPGRADE_CAPACITY));
                inventory.setItem(35, bag(BACKPACK_NETHERITE, UPGRADE_CAPACITY, UPGRADE_CAPACITY, UPGRADE_CAPACITY));
                player.inventoryMenu.broadcastFullState();
            });
            context.waitFor(client -> client.player.getInventory().getItem(33).is(BACKPACK_NETHERITE));
            context.runOnClient(client -> {
                var identities = new HashSet<>();
                for (int slot = 9; slot <= 35; slot++) {
                    if (!identities.add(identity(client, client.player.getInventory().getItem(slot)))) {
                        throw new AssertionError("Duplicate backpack model at inventory slot " + slot);
                    }
                }
                for (int slot = 1; slot <= 4; slot++) {
                    if (!identities.add(identity(client, client.player.getInventory().getItem(slot))))
                        throw new AssertionError("Duplicate supply icon in slot " + slot);
                }
                var mixed = identity(client, client.player.getInventory().getItem(29));
                if (!mixed.equals(identity(client, bag(BACKPACK_ADVANCED,
                        UPGRADE_CAPACITY, UPGRADE_CAPACITY, UPGRADE_CRAFTING)))
                        || mixed.equals(identity(client, bag(BACKPACK_ADVANCED,
                        UPGRADE_CRAFTING, UPGRADE_CAPACITY, UPGRADE_CAPACITY)))) {
                    throw new AssertionError("Capacity count must appear at the first capacity socket");
                }
                var bag = bag(BACKPACK_STANDARD, UPGRADE_CAPACITY, UPGRADE_CAPACITY);
                Object two = identity(client, bag);
                BackpackUpgradeData.consume(bag, dev.totem.remnant.upgrade.BackpackUpgradeType.CAPACITY);
                Object one = identity(client, bag);
                if (two.equals(one) || !one.equals(identity(client, bag(BACKPACK_STANDARD, UPGRADE_CAPACITY)))) {
                    throw new AssertionError("Removing a module must collapse the remaining badge to the center");
                }
                client.setScreenAndShow(new InventoryScreen(client.player));
            });
            context.waitForScreen(InventoryScreen.class);
            context.getInput().setCursorPos(15, 15);
            context.runOnClient(c -> c.gui.toastManager().clear());
            context.waitTicks(10);
            context.takeScreenshot("backpack-icons");
            context.setScreen(() -> null);
            world.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                ItemStack pack = new ItemStack(BACKPACK_ADVANCED);
                pack.set(DataComponents.DYED_COLOR, new DyedItemColor(0x4a2c2a));
                pack.set(dev.totem.remnant.registry.RemnantDataComponents.ACCENT, new DyedItemColor(0x237370));
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, pack);
                player.inventoryMenu.broadcastFullState();
            });
            context.waitFor(c -> c.player.getMainHandItem().has(dev.totem.remnant.registry.RemnantDataComponents.ACCENT));
            context.runOnClient(c -> {
                var pack = c.player.getMainHandItem();
                var plain = pack.copy();
                plain.remove(dev.totem.remnant.registry.RemnantDataComponents.ACCENT);
                if (identity(c, pack).equals(identity(c, plain))) throw new AssertionError("Pocket did not change appearance");
                var rendered = new TrackingItemStackRenderState();
                c.getItemModelResolver().updateForLiving(rendered, pack, ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, c.player);
                if (rendered.getModelIdentity().equals(identity(c, pack))) throw new AssertionError("Missing handheld model");
            });
            context.waitTicks(25);
            context.takeScreenshot("backpack-held-model");
            world.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                var pack = player.getMainHandItem();
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.BODY, pack);
                player.inventoryMenu.broadcastFullState();
            });
            context.waitFor(c -> c.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.BODY).is(BACKPACK_ADVANCED));
            var originalCamera = context.computeOnClient(c -> c.options.getCameraType());
            try {
                context.runOnClient(c -> {
                    c.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                    c.gui.hud.toggle();
                });
                context.waitTicks(25);
                context.takeScreenshot("backpack-worn-model");
                context.runOnClient(c -> {
                    c.options.setCameraType(originalCamera);
                    c.player.setYRot(0);
                    c.player.setXRot(23);
                });
                context.waitTicks(8);
                world.getServer().runOnServer(server -> {
                    var player = server.getPlayerList().getPlayers().getFirst();
                    var packSlot = net.minecraft.world.entity.EquipmentSlot.BODY;
                    var pack = player.getItemBySlot(packSlot);
                    player.setItemSlot(packSlot, ItemStack.EMPTY);
                    dev.totem.remnant.gametest.PlacedBackpackGameTest.place(player, player.blockPosition().south(3), pack);
                    player.inventoryMenu.broadcastFullState();
                });
                context.waitFor(c -> c.level.getBlockEntity(c.player.blockPosition().south(3))
                        instanceof dev.totem.remnant.block.PlacedBackpack pack
                        && pack.stack().has(dev.totem.remnant.registry.RemnantDataComponents.ACCENT));
                context.waitTicks(15);
                context.takeScreenshot("backpack-placed-model");
            } finally {
                context.runOnClient(c -> {
                    c.gui.hud.toggle();
                    c.options.setCameraType(originalCamera);
                });
            }
        }
    }

    private static Object identity(Minecraft client, ItemStack stack) {
        var state = new TrackingItemStackRenderState();
        client.getItemModelResolver().updateForLiving(state, stack, ItemDisplayContext.GUI, client.player);
        return state.getModelIdentity();
    }

    private static ItemStack bag(Item item, Item... modules) {
        ItemStack stack = new ItemStack(item);
        BackpackUpgradeData.write(stack, Arrays.stream(modules).map(ItemStack::new).toList(),
                ((TieredBackpackItem) item).tier().upgradeSlots());
        return stack;
    }
}
