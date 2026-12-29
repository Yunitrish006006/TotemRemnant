package dev.totem.remnant.gametest;

import dev.totem.remnant.inventory.BackpackLayout;
import dev.totem.remnant.inventory.BackpackMenu;
import dev.totem.remnant.upgrade.AutomationFilter;
import dev.totem.remnant.upgrade.AutomationFilter.Channel;
import dev.totem.remnant.upgrade.AutomationFilter.Mode;
import dev.totem.remnant.upgrade.BackpackSupply;
import dev.totem.remnant.upgrade.BackpackUpgradeData;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.GameType;

import java.util.List;

import static dev.totem.remnant.registry.RemnantItemRegistration.*;

public final class BackpackSupplyGameTest {
    // makeMockServerPlayerInLevel always returns CREATIVE from gameMode(), even after setGameMode.
    private static void connected(GameTestHelper helper, java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> test) {
        var level = helper.getLevel();
        var server = level.getServer();
        var profile = new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "SupplyTest");
        var player = new net.minecraft.server.level.ServerPlayer(server, level, profile,
                net.minecraft.server.level.ClientInformation.createDefault());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        var channel = new io.netty.channel.embedded.EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player,
                net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false));
        try {
            player.setGameMode(GameType.SURVIVAL);
            helper.assertTrue(!player.isCreative(), "Expected survival player");
            test.accept(player);
        } finally {
            player.closeContainer();
            server.getPlayerList().remove(player);
            channel.finishAndReleaseAll();
        }
        helper.succeed();
    }

    private static ItemStack pack(ItemStack... items) {
        var pack = new ItemStack(BACKPACK_STANDARD);
        BackpackUpgradeData.write(pack, List.of(new ItemStack(UPGRADE_REFILL), new ItemStack(UPGRADE_FEEDING)), 2);
        pack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(items)));
        return pack;
    }

    private static void rule(ItemStack pack, Channel channel, boolean enabled, Mode mode, Item item) {
        new AutomationFilter(enabled, mode, List.of(item, Items.AIR, Items.AIR, Items.AIR, Items.AIR)).write(pack, channel);
    }

    @GameTest(maxTicks = 30)
    public void refillMovesOnlyMatchingUnpinnedItemsAndRefreshesOpenBag(GameTestHelper helper) {
        connected(helper, player -> {
            var named = new ItemStack(Items.STONE, 3);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("Reserve"));
            var bag = pack(named, new ItemStack(Items.STONE, 4), new ItemStack(Items.STONE, 7), new ItemStack(Items.DIRT, 4));
            player.setItemInHand(InteractionHand.MAIN_HAND, bag);
            player.getInventory().setItem(1, new ItemStack(Items.STONE, 62));
            player.getInventory().setItem(2, new ItemStack(Items.DIRT, 61));
            player.getInventory().setItem(3, ItemStack.EMPTY);
            rule(bag, Channel.REFILL, true, Mode.ALLOW, Items.STONE);
            bag.use(player.level(), player, InteractionHand.MAIN_HAND);
            var menu = (BackpackMenu) player.containerMenu;
            helper.assertTrue(menu.clickMenuButton(player, BackpackLayout.PIN + 1), "Unable to pin");
            BackpackSupply.supply(player);
            helper.assertTrue(player.getInventory().getItem(1).getCount() == 64
                    && player.getInventory().getItem(2).getCount() == 61
                    && player.getInventory().getItem(3).isEmpty(), "Unexpected hotbar contents");
            helper.assertTrue(menu.storage().contentsCurrent() && ItemStack.matches(menu.getSlot(0).getItem(), named)
                    && menu.getSlot(1).getItem().getCount() == 4 && menu.getSlot(2).getItem().getCount() == 5
                    && menu.getSlot(3).getItem().getCount() == 4, "Refill lost, copied or moved protected items");
            rule(bag, Channel.REFILL, false, Mode.DEFAULT, Items.AIR);
            BackpackSupply.supply(player);
            helper.assertTrue(player.getInventory().getItem(2).getCount() == 61, "Paused refill ran");
        });
    }

    @GameTest(maxTicks = 30)
    public void feedingIsBoundedAcrossBagsAndRespectsFoodIdentity(GameTestHelper helper) {
        connected(helper, player -> {
            var reserved = new ItemStack(Items.BREAD, 2);
            reserved.set(DataComponents.CUSTOM_NAME, Component.literal("Reserve"));
            var first = pack(reserved, new ItemStack(Items.ROTTEN_FLESH), new ItemStack(Items.APPLE, 4), new ItemStack(Items.BREAD, 3));
            var second = pack(new ItemStack(Items.COOKED_BEEF, 2));
            rule(first, Channel.FEEDING, true, Mode.DENY, Items.APPLE);
            player.getInventory().setItem(1, first);
            player.setItemSlot(EquipmentSlot.CHEST, second);
            player.getFoodData().setFoodLevel(19);
            BackpackSupply.supply(player);
            helper.assertTrue(player.getFoodData().getFoodLevel() == 19, "Ate while full");
            player.getFoodData().setFoodLevel(4);
            BackpackSupply.supply(player);
            var contents = first.get(DataComponents.CONTAINER).itemCopies().toList();
            helper.assertTrue(player.getFoodData().getFoodLevel() == 9 && ItemStack.matches(contents.get(0), reserved)
                    && contents.get(1).is(Items.ROTTEN_FLESH) && contents.get(2).getCount() == 4
                    && contents.get(3).getCount() == 2 && second.get(DataComponents.CONTAINER).itemCopies()
                    .findFirst().orElseThrow().getCount() == 2, "Expected exactly one unmodified bread");
            rule(first, Channel.FEEDING, false, Mode.DEFAULT, Items.AIR);
            BackpackSupply.supply(player);
            helper.assertTrue(player.getFoodData().getFoodLevel() == 17 && second.get(DataComponents.CONTAINER)
                    .itemCopies().findFirst().orElseThrow().getCount() == 1, "Worn bag or pause incorrect");
        });
    }

    @GameTest(maxTicks = 30)
    public void noCreativeOrRecoveryRowChanges(GameTestHelper helper) {
        connected(helper, player -> {
            var bag = pack(new ItemStack(Items.STONE, 10));
            player.getInventory().setItem(1, new ItemStack(Items.STONE, 1));
            player.getInventory().setItem(2, bag);
            player.setGameMode(GameType.CREATIVE);
            BackpackSupply.supply(player);
            helper.assertTrue(player.isCreative() && player.getInventory().getItem(1).getCount() == 1, "Creative refill");
            player.setGameMode(GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD));
            player.startUsingItem(InteractionHand.MAIN_HAND);
            BackpackSupply.supply(player);
            helper.assertTrue(player.isUsingItem() && player.getInventory().getItem(1).getCount() == 1, "Refilled during use");
            player.stopUsingItem();
            var rows = new java.util.ArrayList<ItemStack>(java.util.Collections.nCopies(18, ItemStack.EMPTY));
            rows.set(0, new ItemStack(Items.STONE, 10));
            rows.add(new ItemStack(Items.BREAD));
            bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(rows));
            var before = bag.copy();
            BackpackSupply.supply(player);
            helper.assertTrue(ItemStack.matches(before, bag), "Recovery row was rewritten");
        });
    }
}
