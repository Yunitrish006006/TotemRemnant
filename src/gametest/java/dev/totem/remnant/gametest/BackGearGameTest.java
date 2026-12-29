package dev.totem.remnant.gametest;

import dev.totem.remnant.inventory.BackGear;
import dev.totem.remnant.inventory.BackpackPanelMenuAccess;
import dev.totem.remnant.death.DeathBackpackCaptureService;
import dev.totem.remnant.death.SoulboundDeathItemRetention;
import dev.totem.remnant.upgrade.BackpackUpgradeData;
import dev.totem.remnant.upgrade.BackpackUpgradeType;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static dev.totem.remnant.registry.RemnantItemRegistration.*;

public final class BackGearGameTest {
    @GameTest(maxTicks = 40)
    public void threeIndependentSlotsAndMigration(GameTestHelper h) {
        BackpackSupplyGameTest.connected(h, player -> {
            player.getInventory().clearContent();
            var menu = player.inventoryMenu;
            var pack = PlacedBackpackGameTest.sample();
            var expected = pack.copy();
            player.setItemSlot(EquipmentSlot.CHEST, pack);
            BackGear.migrate(player);
            h.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
                    && ItemStack.matches(menu.getSlot(BackGear.PACK_SLOT).getItem(), expected), "Old pack not migrated");
            var second = new ItemStack(BACKPACK_BASIC);
            player.setItemSlot(EquipmentSlot.CHEST, second);
            BackGear.migrate(player);
            h.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST) == second
                    && player.getItemBySlot(BackGear.PACK) == pack, "Migration overwrote occupied gear");
            var chest = new ItemStack(Items.DIAMOND_CHESTPLATE);
            player.setItemSlot(EquipmentSlot.CHEST, chest);
            var wings = new ItemStack(Items.ELYTRA);
            wings.setDamageValue(9);
            h.assertTrue(player.canEquipWithDispenser(wings) && player.getEquipmentSlotForItem(wings) == BackGear.WINGS,
                    "Dispenser tested the chest slot");
            player.getInventory().setItem(9, wings);
            menu.clicked(9, 0, ContainerInput.QUICK_MOVE, player);
            h.assertTrue(menu.getSlot(9).getItem().isEmpty() && menu.getSlot(BackGear.WINGS_SLOT).getItem().is(Items.ELYTRA)
                    && player.getItemBySlot(BackGear.WINGS).getDamageValue() == 9, "Shift equip dropped wings");
            h.assertTrue(!menu.getSlot(6).mayPlace(pack) && !menu.getSlot(6).mayPlace(new ItemStack(Items.ELYTRA))
                    && !menu.getSlot(BackGear.PACK_SLOT).mayPlace(new ItemStack(Items.ELYTRA))
                    && !menu.getSlot(BackGear.WINGS_SLOT).mayPlace(pack), "Wrong gear accepted");
            h.assertTrue(!player.canEquipWithDispenser(new ItemStack(Items.ELYTRA)), "Dispenser can overwrite wings");
            player.getInventory().setItem(9, new ItemStack(Items.ELYTRA));
            menu.clicked(9, 0, ContainerInput.QUICK_MOVE, player);
            h.assertTrue(menu.getSlot(36).getItem().is(Items.ELYTRA) && menu.getSlot(9).getItem().isEmpty(),
                    "Second pair did not move to hotbar");
            var access = (BackpackPanelMenuAccess)menu;
            access.totem$selectBackpackSlot(Inventory.SLOT_BODY_ARMOR);
            h.assertTrue(access.totem$getBackpackPanel().getItem(0).getCount() == 8, "Equipped panel missing");
            menu.clicked(BackGear.PACK_SLOT, 0, ContainerInput.QUICK_MOVE, player);
            h.assertTrue(ItemStack.matches(menu.getSlot(9).getItem(), expected) && player.getItemBySlot(BackGear.PACK).isEmpty(),
                    "Shift removal failed");
            menu.clicked(9, 0, ContainerInput.QUICK_MOVE, player);
            h.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST) == chest && ItemStack.matches(player.getItemBySlot(BackGear.PACK), expected),
                    "Armor or pack changed");
            menu.setCarried(new ItemStack(BACKPACK_BASIC));
            menu.clicked(BackGear.PACK_SLOT, 0, ContainerInput.PICKUP, player);
            h.assertTrue(menu.getSlot(BackGear.PACK_SLOT).getItem().is(BACKPACK_BASIC)
                    && ItemStack.matches(menu.getCarried(), expected), "Pack swap consumed or nested a stack");
            menu.clicked(BackGear.WINGS_SLOT, 0, ContainerInput.PICKUP, player);
            h.assertTrue(menu.getSlot(BackGear.WINGS_SLOT).getItem().is(Items.ELYTRA)
                    && ItemStack.matches(menu.getCarried(), expected), "Pack stole equipped wings");
            menu.clicked(9, 0, ContainerInput.PICKUP, player);
            h.assertTrue(menu.getCarried().isEmpty() && ItemStack.matches(menu.getSlot(9).getItem(), expected), "Returning pack");
        });
    }

    @GameTest(maxTicks = 60)
    public void glideAndWearUseOnlyTheWings(GameTestHelper h) {
        BackpackSupplyGameTest.connected(h, player -> {
            player.setPos(Vec3.atCenterOf(h.absolutePos(new BlockPos(2, 80, 2))));
            var chest = new ItemStack(Items.IRON_CHESTPLATE);
            player.setItemSlot(EquipmentSlot.CHEST, chest);
            player.setItemSlot(BackGear.PACK, PlacedBackpackGameTest.sample());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ELYTRA));
            player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            var wings = player.getItemBySlot(BackGear.WINGS);
            h.assertTrue(wings.is(Items.ELYTRA) && player.getMainHandItem().isEmpty()
                    && player.getItemBySlot(EquipmentSlot.CHEST) == chest, "Right click displaced armor");
            player.setOnGround(true);
            h.assertTrue(!player.tryToStartFallFlying(), "Flight allowed on ground");
            player.setOnGround(false);
            h.assertTrue(player.tryToStartFallFlying(), "Wings did not allow gliding");
            for (int tick = 0; tick < 21; tick++) player.doTick();
            h.assertTrue(wings.getDamageValue() == 1 && chest.getDamageValue() == 0, "Wrong durability target " + wings.getDamageValue());
            player.stopFallFlying();
            wings.setDamageValue(wings.getMaxDamage() - 1);
            h.assertTrue(!player.tryToStartFallFlying(), "Broken wings worked");
            player.setItemSlot(BackGear.WINGS, ItemStack.EMPTY);
            h.assertTrue(!player.tryToStartFallFlying(), "Flight without wings");
        });
    }

    @GameTest(maxTicks = 40)
    public void soulboundReturnsToDedicatedSlot(GameTestHelper h) {
        BackpackSupplyGameTest.connected(h, player -> {
            player.setPos(Vec3.atCenterOf(h.absolutePos(new BlockPos(2, 2, 2))));
            var pack = PlacedBackpackGameTest.sample();
            BackpackUpgradeData.write(pack, List.of(new ItemStack(UPGRADE_CAPACITY), new ItemStack(UPGRADE_SOULBOUND_CHARGE)), 2);
            player.setItemSlot(BackGear.PACK, pack);
            player.setItemSlot(BackGear.WINGS, new ItemStack(Items.ELYTRA));
            h.assertTrue(DeathBackpackCaptureService.captureBeforeVanillaDrop(player, h.getLevel())
                    && player.getItemBySlot(BackGear.PACK).isEmpty() && player.getItemBySlot(BackGear.WINGS).isEmpty(),
                    "Death gear was not captured");
            h.assertTrue(SoulboundDeathItemRetention.restoreAfterRespawn(player)
                    && ItemStack.matches(player.getItemBySlot(BackGear.PACK), PlacedBackpackGameTest.sample())
                    && !BackpackUpgradeData.has(player.getItemBySlot(BackGear.PACK), BackpackUpgradeType.SOULBOUND_CHARGE)
                    && player.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "Soulbound gear did not return exactly once");
        });
    }
}
