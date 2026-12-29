package dev.totem.remnant.gametest;

import dev.totem.remnant.block.PlacedBackpack;
import dev.totem.remnant.inventory.BackpackMenu;
import dev.totem.remnant.registry.RemnantDataComponents;
import dev.totem.remnant.registry.RemnantItemRegistration;
import dev.totem.remnant.upgrade.BackpackUpgradeData;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

@SuppressWarnings("removal")
public final class PlacedBackpackGameTest {
    static ItemStack sample() {
        var bag = new ItemStack(RemnantItemRegistration.BACKPACK_STANDARD);
        bag.set(RemnantDataComponents.ACCENT, new DyedItemColor(0x237370));
        bag.set(DataComponents.DYED_COLOR, new DyedItemColor(0x543128));
        bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND, 8))));
        BackpackUpgradeData.write(bag, List.of(new ItemStack(RemnantItemRegistration.UPGRADE_CAPACITY)), 2);
        return bag;
    }

    public static void place(ServerPlayer player, BlockPos pos, ItemStack pack) {
        player.level().setBlockAndUpdate(pos.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, pack);
        player.setShiftKeyDown(true);
        try {
            var hit = new BlockHitResult(Vec3.atBottomCenterOf(pos), Direction.UP, pos.below(), false);
            player.gameMode.useItemOn(player, player.level(), pack, InteractionHand.MAIN_HAND, hit);
        } finally {
            player.setShiftKeyDown(false);
        }
        if (!player.getMainHandItem().isEmpty() || !(player.level().getBlockEntity(pos) instanceof PlacedBackpack)) {
            throw new AssertionError("Backpack was not transferred into world at " + pos);
        }
    }

    @GameTest(maxTicks = 30)
    public void placedInventoryExclusiveAndPersistent(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        var other = helper.makeMockServerPlayerInLevel();
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 1, 2));
        player.setPos(Vec3.atBottomCenterOf(pos.north(2)));
        other.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        other.setPos(Vec3.atBottomCenterOf(pos.south(2)));
        place(player, pos, sample());
        var pack = (PlacedBackpack) level.getBlockEntity(pos);
        var state = level.getBlockState(pos);
        var appearance = new PlacedBackpack(pos, state);
        appearance.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), pack.getUpdateTag(level.registryAccess())));
        var expected = new ItemStack(RemnantItemRegistration.BACKPACK_STANDARD);
        expected.copyFrom(RemnantDataComponents.ACCENT, pack.stack());
        expected.copyFrom(DataComponents.DYED_COLOR, pack.stack());
        helper.assertTrue(ItemStack.matches(expected, appearance.stack()), "Visual packet leaked contents or lost dye");
        helper.assertTrue(pack.interact(player, false), "Open failed");
        var menu = (BackpackMenu) player.containerMenu;
        helper.assertTrue(menu.storage().getContainerSize() == 27, "Capacity module ignored");
        helper.assertTrue(!pack.interact(other, false) && !pack.interact(other, true), "Concurrent access");
        menu.clicked(0, 0, ContainerInput.PICKUP, player);
        menu.clicked(22, 0, ContainerInput.PICKUP, player);
        player.closeContainer();
        helper.assertTrue(pack.interact(player, false) && !menu.stillValid(player), "Reopening revived a stale menu");
        player.closeContainer();
        var copy = (PlacedBackpack) BlockEntity.loadStatic(pos, state,
                pack.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        helper.assertTrue(ItemStack.matches(pack.stack(), copy.stack()) && copy.stack().get(DataComponents.CONTAINER)
                .itemCopies().skip(22).findFirst().orElseThrow().getCount() == 8, "Save/load or menu write lost contents");
        helper.assertTrue(pack.interact(other, true), "Pickup rejected");
        helper.assertTrue(ItemStack.matches(copy.stack(), other.getMainHandItem()), "Retrieved stack mismatch");
        helper.assertTrue(level.getBlockEntity(pos) == null, "Pickup left block");
        helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1)).isEmpty(), "Pickup also dropped bag");
        helper.succeed();
    }

    @GameTest(maxTicks = 30)
    public void creativePlacementTransfersOwnership(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        var pos = helper.absolutePos(new BlockPos(2, 1, 2));
        player.setPos(Vec3.atBottomCenterOf(pos.north(2)));
        place(player, pos, sample());
        var pack = (PlacedBackpack) helper.getLevel().getBlockEntity(pos);
        helper.assertTrue(pack.interact(player, true) && ItemStack.matches(sample(), player.getMainHandItem()),
                "Creative must transfer the original stack once");
        helper.succeed();
    }

    @GameTest(maxTicks = 30)
    public void breakingInvalidatesMenuAndDropsOnce(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        var pos = helper.absolutePos(new BlockPos(2, 1, 2));
        player.setPos(Vec3.atBottomCenterOf(pos.north(2)));
        place(player, pos, sample());
        var level = helper.getLevel();
        var pack = (PlacedBackpack) level.getBlockEntity(pos);
        helper.assertTrue(pack.interact(player, false), "Open failed");
        var menu = (BackpackMenu) player.containerMenu;
        level.destroyBlock(pos, true);
        menu.clicked(0, 0, ContainerInput.PICKUP, player);
        helper.assertTrue(!menu.stillValid(player) && menu.getCarried().isEmpty()
                && menu.quickMoveStack(player, 0).isEmpty(), "Removed block still writable");
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1));
        helper.assertTrue(drops.size() == 1 && ItemStack.matches(sample(), drops.getFirst().getItem()), "Expected exactly one intact bag");
        helper.succeed();
    }
}
