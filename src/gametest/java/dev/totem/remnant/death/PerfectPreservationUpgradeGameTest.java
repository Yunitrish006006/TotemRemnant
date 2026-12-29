package dev.totem.remnant.death;

import dev.totem.remnant.inventory.BackpackMenu;
import dev.totem.remnant.inventory.BackpackUpgradeInventory;
import dev.totem.remnant.item.BackpackItemHelper;
import dev.totem.remnant.registry.RemnantItemRegistration;
import dev.totem.remnant.upgrade.BackpackUpgradeData;
import dev.totem.remnant.upgrade.BackpackUpgradeType;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.List;

/** Regression coverage for the one-slot combined dropped-backpack protection module. */
public final class PerfectPreservationUpgradeGameTest {
    @GameTest(maxTicks = 20)
    public void fourProtectionModulesCraftIntoPerfectPreservation(GameTestHelper helper) {
        CraftingInput input = CraftingInput.of(2, 2, List.of(
                new ItemStack(RemnantItemRegistration.UPGRADE_BLAST_PROTECTION),
                new ItemStack(RemnantItemRegistration.UPGRADE_FIRE_PROTECTION),
                new ItemStack(RemnantItemRegistration.UPGRADE_DESPAWN_PROTECTION),
                new ItemStack(RemnantItemRegistration.UPGRADE_VOID_PROTECTION)
        ));
        ItemStack result = helper.getLevel().recipeAccess()
                .getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(holder -> holder.value().assemble(input))
                .orElse(ItemStack.EMPTY);
        require(helper, result.is(RemnantItemRegistration.UPGRADE_PERFECT_PRESERVATION),
                "Four protection modules did not craft the Perfect Preservation module");
        helper.succeed();
    }

    @GameTest(maxTicks = 20)
    public void perfectPreservationProvidesAllDroppedBackpackProtections(GameTestHelper helper) {
        ItemStack backpack = new ItemStack(RemnantItemRegistration.BACKPACK_BASIC);
        BackpackUpgradeData.write(backpack,
                List.of(new ItemStack(RemnantItemRegistration.UPGRADE_PERFECT_PRESERVATION)), 1);

        require(helper, BackpackUpgradeData.has(backpack, BackpackUpgradeType.BLAST_PROTECTION),
                "Perfect Preservation did not provide blast protection");
        require(helper, BackpackUpgradeData.has(backpack, BackpackUpgradeType.FIRE_PROTECTION),
                "Perfect Preservation did not provide fire protection");
        require(helper, BackpackUpgradeData.has(backpack, BackpackUpgradeType.DESPAWN_PROTECTION),
                "Perfect Preservation did not provide despawn protection");
        require(helper, BackpackUpgradeData.has(backpack, BackpackUpgradeType.VOID_PROTECTION),
                "Perfect Preservation did not provide void protection");
        require(helper, BackpackItemHelper.shouldProtectDroppedBackpackFromDamage(
                        backpack, helper.getLevel().damageSources().explosion(null, null)),
                "Perfect Preservation did not reject explosion damage");
        require(helper, BackpackItemHelper.shouldProtectDroppedBackpackFromDamage(
                        backpack, helper.getLevel().damageSources().lava()),
                "Perfect Preservation did not reject fire/lava damage");
        require(helper, BackpackItemHelper.shouldPreventDroppedBackpackDespawn(backpack),
                "Perfect Preservation did not prevent natural despawn");
        require(helper, BackpackItemHelper.shouldProtectDroppedBackpackFromDamage(
                        backpack, helper.getLevel().damageSources().fellOutOfWorld()),
                "Perfect Preservation did not reject void damage");

        ItemEntity entity = new ItemEntity(helper.getLevel(), 0.5,
                helper.getLevel().getMinY() - 65.0, 0.5, backpack);
        require(helper, BackpackItemHelper.shouldApplyBackpackVoidMomentum(entity),
                "Perfect Preservation did not activate void rescue");
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(maxTicks = 20)
    public void rejectOverlappingProtectionWithoutDeletingLegacyModules(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        try {
            var netherite = new ItemStack(RemnantItemRegistration.BACKPACK_NETHERITE);
            var fire = new ItemStack(RemnantItemRegistration.UPGRADE_FIRE_PROTECTION);
            var perfect = new ItemStack(RemnantItemRegistration.UPGRADE_PERFECT_PRESERVATION);
            var capacity = new ItemStack(RemnantItemRegistration.UPGRADE_CAPACITY);
            BackpackUpgradeData.write(netherite, List.of(fire, perfect), 4);
            player.setItemInHand(InteractionHand.MAIN_HAND, netherite);
            var upgrades = new BackpackUpgradeInventory(player, InteractionHand.MAIN_HAND, 4);
            require(helper, ItemStack.matches(upgrades.removeItem(0, 1), fire)
                    && ItemStack.matches(upgrades.removeItem(1, 1), perfect), "Legacy overlaps could not be recovered");
            require(helper, !upgrades.canPlaceItem(0, fire), "Netherite accepted redundant fire protection");
            require(helper, upgrades.canPlaceItem(0, perfect), "Netherite lost the remaining protections");
            upgrades.setItem(0, capacity);
            require(helper, upgrades.canPlaceItem(1, capacity), "Capacity stacking was rejected");

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RemnantItemRegistration.BACKPACK_STANDARD));
            upgrades = new BackpackUpgradeInventory(player, InteractionHand.MAIN_HAND, 2);
            for (var item : List.of(RemnantItemRegistration.UPGRADE_FIRE_PROTECTION,
                    RemnantItemRegistration.UPGRADE_BLAST_PROTECTION, RemnantItemRegistration.UPGRADE_CACTUS_PROTECTION,
                    RemnantItemRegistration.UPGRADE_DESPAWN_PROTECTION, RemnantItemRegistration.UPGRADE_VOID_PROTECTION)) {
                var single = new ItemStack(item);
                require(helper, upgrades.canPlaceItem(0, single), "Standalone protection was rejected");
                upgrades.setItem(0, single);
                require(helper, !upgrades.canPlaceItem(1, perfect), "Perfect protection duplicated a single module");
                upgrades.setItem(0, perfect);
                require(helper, !upgrades.canPlaceItem(1, single), "Single module duplicated perfect protection");
                upgrades.removeItem(0, 1);
            }
            var bag = player.getMainHandItem();
            bag.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            var menu = (BackpackMenu) player.containerMenu;
            int start = menu.upgradeSlotStart();
            menu.setCarried(fire.copy());
            menu.clicked(start, 0, ContainerInput.PICKUP, player);
            require(helper, menu.getCarried().isEmpty() && ItemStack.matches(menu.getSlot(start).getItem(), fire),
                    "The first upgrade socket rejected a valid module");
            menu.setCarried(perfect.copy());
            menu.clicked(start + 1, 0, ContainerInput.PICKUP, player);
            require(helper, ItemStack.matches(menu.getCarried(), perfect) && !menu.getSlot(start + 1).hasItem(),
                    "The second socket accepted a conflicting module");
            menu.clicked(start, 0, ContainerInput.PICKUP, player);
            require(helper, ItemStack.matches(menu.getCarried(), fire)
                    && BackpackUpgradeData.has(bag, BackpackUpgradeType.PERFECT_PRESERVATION),
                    "The existing module could not be swapped in place");
            player.closeContainer();
            helper.succeed();
        } finally {
            player.discard();
        }
    }

    private static void require(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            helper.fail(message);
        }
    }
}
