package dev.totem.remnant.death;

import dev.totem.remnant.item.BackpackItemHelper;
import dev.totem.remnant.inventory.AutomationControls;
import dev.totem.remnant.inventory.BackpackMenu;
import dev.totem.remnant.inventory.BackpackActions;
import dev.totem.remnant.inventory.BackpackLayout;
import dev.totem.remnant.upgrade.AutomationFilter.Channel;
import dev.totem.remnant.upgrade.BackpackMatchingPickup;
import dev.totem.remnant.registry.RemnantItemRegistration;
import dev.totem.remnant.upgrade.BackpackUpgradeData;
import dev.totem.remnant.upgrade.BackpackUpgradeType;
import dev.totem.remnant.upgrade.BackpackCapacity;
import dev.totem.remnant.upgrade.BackpackCompaction;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import dev.totem.remnant.inventory.DeathBackpackInventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/** Covers persistence and all server-authoritative first-wave backpack modules. */
public final class BackpackUpgradeGameTest {
    @GameTest(maxTicks = 20)
    public void backpackRecipesRejectBundlesThatStillContainItems(GameTestHelper helper) {
        ItemStack emptyBundle = new ItemStack(Items.BUNDLE);
        ItemStack filledBundle = new ItemStack(Items.BUNDLE);
        filledBundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(List.of(
                ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.DIAMOND)))));

        SmithingRecipeInput validSmithing = new SmithingRecipeInput(
                emptyBundle.copy(), emptyBundle.copy(), new ItemStack(Items.LEATHER));
        ItemStack validBackpack = helper.getLevel().recipeAccess()
                .getRecipeFor(RecipeType.SMITHING, validSmithing, helper.getLevel())
                .map(holder -> holder.value().assemble(validSmithing)).orElse(ItemStack.EMPTY);
        require(helper, validBackpack.is(RemnantItemRegistration.BACKPACK_BASIC),
                "Empty Bundles no longer make the Basic Backpack");

        SmithingRecipeInput unsafeSmithing = new SmithingRecipeInput(
                filledBundle.copy(), emptyBundle.copy(), new ItemStack(Items.LEATHER));
        require(helper, helper.getLevel().recipeAccess()
                        .getRecipeFor(RecipeType.SMITHING, unsafeSmithing, helper.getLevel()).isEmpty(),
                "Smithing accepted a Bundle that still contained an item");

        List<ItemStack> capacityGrid = List.of(
                new ItemStack(Items.LEATHER), emptyBundle.copy(), new ItemStack(Items.LEATHER),
                new ItemStack(Items.IRON_INGOT), new ItemStack(Items.CHEST), new ItemStack(Items.IRON_INGOT),
                new ItemStack(Items.LEATHER), filledBundle.copy(), new ItemStack(Items.LEATHER));
        CraftingInput unsafeCapacity = CraftingInput.of(3, 3, capacityGrid);
        boolean matchesCapacity = helper.getLevel().recipeAccess()
                .getRecipeFor(RecipeType.CRAFTING, unsafeCapacity, helper.getLevel())
                .map(holder -> holder.value().assemble(unsafeCapacity)
                        .is(RemnantItemRegistration.UPGRADE_CAPACITY)).orElse(false);
        require(helper, !matchesCapacity,
                "Capacity-module recipe consumed a Bundle that still contained an item");
        helper.succeed();
    }

    @GameTest(maxTicks = 20)
    public void netheriteIsIntrinsicallyFireproofAndModuleProtectsLowerTiers(GameTestHelper helper) {
        BlockPos netheritePos = helper.absolutePos(new BlockPos(1, 1, 1));
        ItemEntity netheriteEntity = new ItemEntity(helper.getLevel(),
                netheritePos.getX() + 0.5, netheritePos.getY(), netheritePos.getZ() + 0.5,
                new ItemStack(RemnantItemRegistration.BACKPACK_NETHERITE));
        require(helper, !netheriteEntity.hurtServer(
                        helper.getLevel(), helper.getLevel().damageSources().lava(), 10.0F),
                "Netherite backpack did not reject real ItemEntity lava damage");
        require(helper, netheriteEntity.isAlive(),
                "Netherite backpack lost its intrinsic fire protection");

        BlockPos basicPos = helper.absolutePos(new BlockPos(2, 1, 1));
        ItemEntity unprotectedBasic = new ItemEntity(helper.getLevel(),
                basicPos.getX() + 0.5, basicPos.getY(), basicPos.getZ() + 0.5,
                new ItemStack(RemnantItemRegistration.BACKPACK_BASIC));
        require(helper, unprotectedBasic.hurtServer(
                        helper.getLevel(), helper.getLevel().damageSources().lava(), 10.0F),
                "Basic backpack without a module rejected lava damage");
        require(helper, !unprotectedBasic.isAlive(),
                "Lava did not destroy the unprotected Basic Backpack");

        ItemStack protectedBackpack = new ItemStack(RemnantItemRegistration.BACKPACK_BASIC);
        install(protectedBackpack, RemnantItemRegistration.UPGRADE_FIRE_PROTECTION);
        ItemEntity protectedBasic = new ItemEntity(helper.getLevel(),
                basicPos.getX() + 0.5, basicPos.getY(), basicPos.getZ() + 0.5,
                protectedBackpack);
        require(helper, !protectedBasic.hurtServer(
                        helper.getLevel(), helper.getLevel().damageSources().lava(), 10.0F),
                "Fire-protection module did not cancel real ItemEntity lava damage");
        require(helper, protectedBasic.isAlive(),
                "Fire-protection module failed to keep the Basic Backpack alive");
        helper.succeed();
    }

    @GameTest(maxTicks = 20)
    public void nonFireDroppedItemProtectionIsModuleDriven(GameTestHelper helper) {
        ItemStack unmodifiedNetherite = new ItemStack(RemnantItemRegistration.BACKPACK_NETHERITE);
        require(helper, unmodifiedNetherite.has(DataComponents.DAMAGE_RESISTANT),
                "Netherite backpack lacks its intrinsic fire-resistant item component");
        require(helper, !BackpackItemHelper.shouldProtectDroppedBackpackFromDamage(
                        unmodifiedNetherite, helper.getLevel().damageSources().cactus()),
                "Netherite backpack still has implicit cactus protection");
        require(helper, !BackpackItemHelper.shouldProtectDroppedBackpackFromDamage(
                        unmodifiedNetherite, helper.getLevel().damageSources().explosion(null, null)),
                "Netherite backpack still has implicit blast protection");
        require(helper, BackpackItemHelper.shouldProtectDroppedBackpackFromDamage(
                        unmodifiedNetherite, helper.getLevel().damageSources().lava()),
                "Netherite backpack lacks intrinsic fire protection");
        require(helper, !BackpackItemHelper.shouldPreventDroppedBackpackDespawn(unmodifiedNetherite),
                "Netherite backpack still has implicit despawn protection");

        ItemStack modularNetherite = new ItemStack(RemnantItemRegistration.BACKPACK_NETHERITE);
        install(modularNetherite,
                RemnantItemRegistration.UPGRADE_BLAST_PROTECTION,
                RemnantItemRegistration.UPGRADE_DESPAWN_PROTECTION,
                RemnantItemRegistration.UPGRADE_CRAFTING,
                RemnantItemRegistration.UPGRADE_COMPACTION);
        require(helper, BackpackItemHelper.shouldProtectDroppedBackpackFromDamage(
                        modularNetherite, helper.getLevel().damageSources().cactus()),
                "Combined impact-protection module did not protect against cactus damage");
        require(helper, BackpackItemHelper.shouldProtectDroppedBackpackFromDamage(
                        modularNetherite, helper.getLevel().damageSources().explosion(null, null)),
                "Combined impact-protection module did not protect against explosion damage");
        require(helper, BackpackItemHelper.shouldPreventDroppedBackpackDespawn(modularNetherite),
                "Despawn-protection module did not protect the dropped backpack");

        ItemStack voidProtected = new ItemStack(RemnantItemRegistration.BACKPACK_BASIC);
        install(voidProtected, RemnantItemRegistration.UPGRADE_VOID_PROTECTION);
        ItemEntity voidProtectedEntity = new ItemEntity(helper.getLevel(), 0.5,
                helper.getLevel().getMinY() - 65.0, 0.5, voidProtected);
        require(helper, BackpackItemHelper.shouldApplyBackpackVoidMomentum(voidProtectedEntity),
                "Void-protection module did not activate below the world's discard boundary");
        BackpackItemHelper.applyBackpackVoidMomentum(voidProtectedEntity);
        require(helper, voidProtectedEntity.getDeltaMovement().y > 0.0,
                "Void-protection module did not propel the backpack upward");
        require(helper, BackpackItemHelper.shouldProtectDroppedBackpackFromDamage(
                        voidProtected, helper.getLevel().damageSources().fellOutOfWorld()),
                "Void-protection module did not reject direct void damage");
        ItemEntity unprotectedVoidEntity = new ItemEntity(helper.getLevel(), 0.5,
                helper.getLevel().getMinY() - 65.0, 0.5,
                new ItemStack(RemnantItemRegistration.BACKPACK_NETHERITE));
        require(helper, !BackpackItemHelper.shouldApplyBackpackVoidMomentum(unprotectedVoidEntity),
                "Netherite backpack gained implicit void protection without a module");

        ItemStack legacyCactusModuleBackpack = new ItemStack(RemnantItemRegistration.BACKPACK_BASIC);
        install(legacyCactusModuleBackpack, RemnantItemRegistration.UPGRADE_CACTUS_PROTECTION);
        require(helper, BackpackItemHelper.shouldProtectDroppedBackpackFromDamage(
                        legacyCactusModuleBackpack, helper.getLevel().damageSources().cactus())
                        && BackpackItemHelper.shouldProtectDroppedBackpackFromDamage(
                        legacyCactusModuleBackpack,
                        helper.getLevel().damageSources().explosion(null, null)),
                "Legacy cactus module did not migrate to the combined protection behavior");

        ItemStack deathBackpack = new ItemStack(RemnantItemRegistration.DEATH_BACKPACK);
        require(helper, BackpackItemHelper.shouldProtectDroppedBackpackFromDamage(
                        deathBackpack, helper.getLevel().damageSources().lava()),
                "Death Backpack lost its system-level damage protection");
        require(helper, BackpackItemHelper.shouldPreventDroppedBackpackDespawn(deathBackpack),
                "Death Backpack lost its system-level despawn protection");
        ItemEntity deathBackpackEntity = new ItemEntity(helper.getLevel(), 0.5,
                helper.getLevel().getMinY() - 65.0, 0.5, deathBackpack);
        require(helper, BackpackItemHelper.shouldApplyBackpackVoidMomentum(deathBackpackEntity),
                "Death Backpack lost its system-level void rescue");
        helper.succeed();
    }

    @GameTest(maxTicks = 20)
    public void modulesRoundTripOnBackpackData(GameTestHelper helper) {
        ItemStack backpack = new ItemStack(RemnantItemRegistration.BACKPACK_NETHERITE);
        install(backpack,
                RemnantItemRegistration.UPGRADE_CRAFTING,
                RemnantItemRegistration.UPGRADE_COMPACTION,
                RemnantItemRegistration.UPGRADE_MATCHING_PICKUP,
                RemnantItemRegistration.UPGRADE_SOULBOUND_CHARGE);

        require(helper, BackpackUpgradeData.has(backpack, BackpackUpgradeType.CRAFTING),
                "Crafting module did not persist");
        require(helper, BackpackUpgradeData.has(backpack, BackpackUpgradeType.COMPACTION),
                "Compaction module did not persist");
        require(helper, BackpackUpgradeData.has(backpack, BackpackUpgradeType.MATCHING_PICKUP),
                "Matching-pickup module did not persist");
        require(helper, BackpackUpgradeData.has(backpack, BackpackUpgradeType.SOULBOUND_CHARGE),
                "Soulbound charge did not persist");
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(maxTicks = 20)
    public void enderAccessIsUniqueAndOpensOnlyThePlayersVanillaInventory(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            ItemStack backpack = new ItemStack(RemnantItemRegistration.BACKPACK_STANDARD);
            install(backpack,
                    RemnantItemRegistration.UPGRADE_CRAFTING,
                    RemnantItemRegistration.UPGRADE_ENDER_ACCESS);
            player.setItemInHand(InteractionHand.MAIN_HAND, backpack);
            player.getEnderChestInventory().setItem(0, new ItemStack(Items.DIAMOND, 3));
            backpack.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);

            require(helper, player.containerMenu instanceof dev.totem.remnant.inventory.BackpackMenu,
                    "Ender-enabled backpack did not open its backpack menu first");
            dev.totem.remnant.inventory.BackpackMenu menu =
                    (dev.totem.remnant.inventory.BackpackMenu) player.containerMenu;
            menu.craftingInputSlots().getFirst().set(new ItemStack(Items.OAK_PLANKS, 3));
            require(helper, menu.clickMenuButton(
                            player, dev.totem.remnant.inventory.BackpackMenu.ENDER_ACCESS_BUTTON_ID),
                    "Installed Ender Access module rejected its server menu action");
            require(helper, player.containerMenu instanceof net.minecraft.world.inventory.ChestMenu enderMenu
                            && enderMenu.getRowCount() == 3
                            && enderMenu.getSlot(0).container == player.getEnderChestInventory()
                            && enderMenu.getSlot(0).getItem().is(Items.DIAMOND)
                            && enderMenu.getSlot(0).getItem().getCount() == 3,
                    "Ender Access did not open the requesting player's own three-row Ender Chest");
            require(helper, countPlayerInventory(player, Items.OAK_PLANKS) == 3,
                    "Opening Ender storage did not return transient crafting items exactly once");

            player.closeContainer();
            ItemStack withoutModule = new ItemStack(RemnantItemRegistration.BACKPACK_BASIC);
            player.setItemInHand(InteractionHand.MAIN_HAND, withoutModule);
            withoutModule.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            dev.totem.remnant.inventory.BackpackMenu forged =
                    (dev.totem.remnant.inventory.BackpackMenu) player.containerMenu;
            require(helper, !forged.clickMenuButton(
                            player, dev.totem.remnant.inventory.BackpackMenu.ENDER_ACCESS_BUTTON_ID)
                            && player.containerMenu == forged,
                    "Forged Ender Access action opened storage without the module");

            player.closeContainer();
            ItemStack uniqueBackpack = new ItemStack(RemnantItemRegistration.BACKPACK_STANDARD);
            player.setItemInHand(InteractionHand.MAIN_HAND, uniqueBackpack);
            dev.totem.remnant.inventory.BackpackUpgradeInventory upgrades =
                    new dev.totem.remnant.inventory.BackpackUpgradeInventory(
                            player, InteractionHand.MAIN_HAND, 2);
            upgrades.setItem(0, new ItemStack(RemnantItemRegistration.UPGRADE_ENDER_ACCESS));
            require(helper, !upgrades.canPlaceItem(
                            1, new ItemStack(RemnantItemRegistration.UPGRADE_ENDER_ACCESS)),
                    "A second unique Ender Access module was accepted");
            helper.succeed();
        } finally {
            player.discard();
        }
    }

    @SuppressWarnings("removal")
    @GameTest(maxTicks = 20)
    public void capacityModuleAddsOneRowAndCannotBeRemovedWhileOccupied(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            ItemStack backpack = new ItemStack(RemnantItemRegistration.BACKPACK_BASIC);
            install(backpack, RemnantItemRegistration.UPGRADE_CAPACITY);
            require(helper, BackpackCapacity.slots(backpack) == 18,
                    "Capacity module did not add exactly one nine-slot row");

            player.setItemInHand(InteractionHand.MAIN_HAND, backpack);
            backpack.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            require(helper, player.containerMenu instanceof dev.totem.remnant.inventory.BackpackMenu,
                    "Capacity backpack did not open the extended backpack menu");
            dev.totem.remnant.inventory.BackpackMenu menu =
                    (dev.totem.remnant.inventory.BackpackMenu) player.containerMenu;
            require(helper, menu.getRowCount() == 2,
                    "Basic backpack with capacity module did not expose two rows");

            menu.slots.get(9).set(new ItemStack(Items.DIAMOND));
            int upgradeSlot = 18 + 36;
            require(helper, !menu.slots.get(upgradeSlot).mayPickup(player),
                    "Capacity module could be removed while its added row contained an item");
            menu.slots.get(9).set(ItemStack.EMPTY);
            require(helper, menu.slots.get(upgradeSlot).mayPickup(player),
                    "Capacity module remained locked after its added row was emptied");
            helper.succeed();
        } finally {
            player.discard();
        }
    }

    @SuppressWarnings("removal")
    @GameTest(maxTicks = 20)
    public void fourCapacityModulesAddFourRowsAndOnlyFinalRowBlocksRemoval(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            ItemStack backpack = new ItemStack(RemnantItemRegistration.BACKPACK_NETHERITE);
            player.setItemInHand(InteractionHand.MAIN_HAND, backpack);
            dev.totem.remnant.inventory.BackpackUpgradeInventory upgrades =
                    new dev.totem.remnant.inventory.BackpackUpgradeInventory(
                            player, InteractionHand.MAIN_HAND, 4);
            for (int index = 0; index < 4; index++) {
                ItemStack capacity = new ItemStack(RemnantItemRegistration.UPGRADE_CAPACITY);
                require(helper, upgrades.canPlaceItem(index, capacity),
                        "Capacity module " + (index + 1) + " was incorrectly rejected");
                upgrades.setItem(index, capacity);
            }
            require(helper, BackpackUpgradeData.count(backpack, BackpackUpgradeType.CAPACITY) == 4,
                    "Four installed capacity modules did not persist");
            require(helper, BackpackCapacity.slots(backpack) == 72,
                    "Four capacity modules did not expand netherite backpack to 72 slots");

            backpack.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            require(helper, player.containerMenu instanceof dev.totem.remnant.inventory.BackpackMenu,
                    "Four-module backpack did not open the extended backpack menu");
            dev.totem.remnant.inventory.BackpackMenu menu =
                    (dev.totem.remnant.inventory.BackpackMenu) player.containerMenu;
            require(helper, menu.getRowCount() == 8,
                    "Four-module netherite backpack did not expose eight rows");

            int upgradeSlot = 72 + 36;
            menu.slots.get(63).set(new ItemStack(Items.DIAMOND));
            require(helper, !menu.slots.get(upgradeSlot).mayPickup(player),
                    "Capacity module could be removed while the disappearing final row was occupied");
            menu.slots.get(63).set(ItemStack.EMPTY);
            menu.slots.get(54).set(new ItemStack(Items.EMERALD));
            require(helper, menu.slots.get(upgradeSlot).mayPickup(player),
                    "An occupied row that remains after removal incorrectly locked the capacity module");

            ItemStack removed = menu.slots.get(upgradeSlot).safeTake(1, 1, player);
            require(helper, removed.is(RemnantItemRegistration.UPGRADE_CAPACITY),
                    "First capacity module could not be removed after its final row was emptied");
            require(helper, !menu.slots.get(upgradeSlot + 1).mayPickup(player),
                    "Second capacity removal ignored items in its newly disappearing row");
            menu.slots.get(54).set(ItemStack.EMPTY);
            require(helper, menu.slots.get(upgradeSlot + 1).mayPickup(player),
                    "Second capacity module stayed locked after its disappearing row was emptied");

            menu.setCarried(new ItemStack(Items.DIAMOND));
            menu.clicked(63, 0, ContainerInput.PICKUP, player);
            require(helper, menu.getCarried().is(Items.DIAMOND) && !menu.slots.get(63).hasItem(),
                    "Removed capacity row still accepted cursor insertion");
            helper.succeed();
        } finally {
            player.discard();
        }
    }

    @SuppressWarnings("removal")
    @GameTest(maxTicks = 20)
    public void backpackStoragePreservesIntentionalSlotPositions(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            ItemStack backpack = new ItemStack(RemnantItemRegistration.BACKPACK_NETHERITE);
            install(backpack, RemnantItemRegistration.UPGRADE_CAPACITY);
            List<ItemStack> contents = new ArrayList<>();
            for (int index = 0; index < 45; index++) contents.add(ItemStack.EMPTY);
            contents.set(10, new ItemStack(Items.EMERALD, 3));
            contents.set(44, new ItemStack(Items.DIAMOND, 2));
            backpack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
            player.setItemInHand(InteractionHand.MAIN_HAND, backpack);

            DeathBackpackInventory firstOpen = new DeathBackpackInventory(
                    player, InteractionHand.MAIN_HAND, BackpackCapacity.slots(backpack));
            require(helper, firstOpen.getItem(10).is(Items.EMERALD)
                            && firstOpen.getItem(44).is(Items.DIAMOND),
                    "Opening the backpack compacted items out of their saved slots");
            firstOpen.setChanged();
            DeathBackpackInventory secondOpen = new DeathBackpackInventory(
                    player, InteractionHand.MAIN_HAND, BackpackCapacity.slots(backpack));
            require(helper, secondOpen.getItem(10).is(Items.EMERALD)
                            && secondOpen.getItem(44).is(Items.DIAMOND),
                    "Saving and reopening the backpack changed item slot positions");
            helper.succeed();
        } finally {
            player.discard();
        }
    }

    @GameTest(maxTicks = 20)
    public void fullBackpackCompactsAfterInputsFreeTheirOwnSlot(GameTestHelper helper) {
        ItemStack backpack = new ItemStack(RemnantItemRegistration.BACKPACK_BASIC);
        install(backpack, RemnantItemRegistration.UPGRADE_COMPACTION);
        List<ItemStack> contents = new ArrayList<>();
        contents.add(new ItemStack(Items.RAW_IRON, 9));
        for (int index = 1; index < 9; index++) contents.add(new ItemStack(Items.COBBLESTONE, 64));
        backpack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));

        require(helper, BackpackCompaction.compactIfEnabled(helper.getLevel(), backpack),
                "Full backpack refused compaction even though consuming inputs frees a slot");
        List<ItemStack> compacted = backpack.getOrDefault(
                DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().toList();
        require(helper, count(compacted, Items.RAW_IRON_BLOCK) == 1
                        && count(compacted, Items.RAW_IRON) == 0,
                "Full-backpack compaction produced an incorrect result");
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(maxTicks = 20)
    public void matchingPickupUsesExistingVariantThenCompactsWithLiveRecipe(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            ItemStack backpack = new ItemStack(RemnantItemRegistration.BACKPACK_ADVANCED);
            install(backpack,
                    RemnantItemRegistration.UPGRADE_MATCHING_PICKUP,
                    RemnantItemRegistration.UPGRADE_COMPACTION);
            backpack.set(DataComponents.CONTAINER,
                    ItemContainerContents.fromItems(List.of(new ItemStack(Items.RAW_IRON, 8))));
            player.getInventory().setItem(0, backpack);

            ItemStack incoming = new ItemStack(Items.RAW_IRON, 10);
            require(helper, player.getInventory().add(incoming),
                    "Vanilla inventory add did not accept the incoming raw iron");
            require(helper, incoming.isEmpty(), "Matching pickup left accepted items outside the backpack");

            List<ItemStack> contents = backpack.getOrDefault(
                    DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().toList();
            require(helper, count(contents, Items.RAW_IRON_BLOCK) == 2,
                    "Live 3x3 raw-iron recipe did not produce two raw-iron blocks");
            require(helper, count(contents, Items.RAW_IRON) == 0,
                    "Compaction left raw iron after two complete recipes");
            helper.succeed();
        } finally {
            player.discard();
        }
    }

    @GameTest(maxTicks = 20)
    public void compactionPreservesNamedAndCustomMetals(GameTestHelper helper) {
        var bag = new ItemStack(RemnantItemRegistration.BACKPACK_ADVANCED);
        install(bag, RemnantItemRegistration.UPGRADE_COMPACTION);
        var named = new ItemStack(Items.IRON_INGOT);
        named.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Souvenir"));
        var marked = new ItemStack(Items.IRON_INGOT, 9);
        marked.set(DataComponents.CUSTOM_MODEL_DATA, new net.minecraft.world.item.component.CustomModelData(
                List.of(1f), List.of(), List.of(), List.of()));
        bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(
                named, marked, new ItemStack(Items.IRON_INGOT, 8))));
        var before = bag.copy();
        require(helper, !BackpackCompaction.compactIfEnabled(helper.getLevel(), bag)
                && ItemStack.matches(bag, before), "Compaction consumed a custom variant");
        bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(
                named, marked, new ItemStack(Items.IRON_INGOT, 9))));
        require(helper, BackpackCompaction.compactIfEnabled(helper.getLevel(), bag),
                "Custom stacks prevented compaction of plain material");
        var after = bag.get(DataComponents.CONTAINER).itemCopies().toList();
        require(helper, ItemStack.matches(after.get(0), named) && ItemStack.matches(after.get(1), marked)
                && count(after, Items.IRON_BLOCK) == 1, "Compaction changed protected slots");
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(maxTicks = 20)
    public void pickupFollowsOnlyActivePlainCompactionRoutes(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            var bag = new ItemStack(RemnantItemRegistration.BACKPACK_STANDARD);
            install(bag, RemnantItemRegistration.UPGRADE_MATCHING_PICKUP, RemnantItemRegistration.UPGRADE_COMPACTION);
            player.getInventory().setItem(0, bag);
            bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.RAW_IRON, 8))));
            player.getInventory().add(new ItemStack(Items.RAW_IRON));
            player.getInventory().add(new ItemStack(Items.RAW_IRON));
            var stored = bag.get(DataComponents.CONTAINER).itemCopies().toList();
            require(helper, count(stored, Items.RAW_IRON_BLOCK) == 1 && count(stored, Items.RAW_IRON) == 1
                    && countPlayerInventory(player, Items.RAW_IRON) == 0, "Pickup stopped after the ninth raw iron");
            bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.IRON_BLOCK))));
            player.getInventory().add(new ItemStack(Items.IRON_NUGGET));
            require(helper, count(bag.get(DataComponents.CONTAINER).itemCopies().toList(), Items.IRON_NUGGET) == 1,
                    "Missing two-step nugget match");
            var named = new ItemStack(Items.IRON_INGOT);
            named.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Souvenir"));
            player.getInventory().add(named.copy());
            require(helper, countPlayerInventory(player, Items.IRON_INGOT) == 1, "Custom input matched a plain block");
            var namedBlock = new ItemStack(Items.RAW_GOLD_BLOCK);
            namedBlock.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Souvenir"));
            bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(namedBlock)));
            player.getInventory().add(new ItemStack(Items.RAW_GOLD));
            require(helper, countPlayerInventory(player, Items.RAW_GOLD) == 1, "Custom output matched a plain input");

            var legacy = new ArrayList<ItemStack>(java.util.Collections.nCopies(19, ItemStack.EMPTY));
            legacy.set(0, new ItemStack(Items.IRON_BLOCK));
            legacy.set(18, new ItemStack(Items.RAW_IRON, 9));
            bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(legacy));
            var before = bag.copy();
            player.getInventory().add(new ItemStack(Items.IRON_NUGGET));
            require(helper, !BackpackCompaction.compactIfEnabled(helper.getLevel(), bag)
                    && ItemStack.matches(before, bag), "Automation changed an oversized legacy backpack");
            bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.IRON_BLOCK))));
            install(bag, RemnantItemRegistration.UPGRADE_MATCHING_PICKUP);
            player.getInventory().add(new ItemStack(Items.IRON_INGOT));
            require(helper, countPlayerInventory(player, Items.IRON_INGOT) == 2, "Removed compactor still matched");
            helper.succeed();
        } finally {
            player.discard();
        }
    }

    @GameTest(maxTicks = 20)
    public void metalCompactionChainsNuggetsAndIngotsUsingLiveRecipes(GameTestHelper helper) {
        ItemStack backpack = new ItemStack(RemnantItemRegistration.BACKPACK_ADVANCED);
        install(backpack, RemnantItemRegistration.UPGRADE_COMPACTION);
        backpack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(
                new ItemStack(Items.IRON_NUGGET, 64),
                new ItemStack(Items.IRON_NUGGET, 18),
                new ItemStack(Items.GOLD_NUGGET, 64),
                new ItemStack(Items.GOLD_NUGGET, 17),
                new ItemStack(Items.COPPER_INGOT, 9),
                new ItemStack(Items.NETHERITE_INGOT, 9)
        )));

        require(helper, BackpackCompaction.compactIfEnabled(helper.getLevel(), backpack),
                "Metal compaction did not use the live nugget and ingot recipes");
        List<ItemStack> compacted = backpack.getOrDefault(
                DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().toList();
        require(helper, count(compacted, Items.IRON_BLOCK) == 1
                        && count(compacted, Items.IRON_NUGGET) == 1
                        && count(compacted, Items.IRON_INGOT) == 0,
                "Iron nuggets did not safely chain through ingots to one block plus the remainder");
        require(helper, count(compacted, Items.GOLD_BLOCK) == 1
                        && count(compacted, Items.GOLD_NUGGET) == 0
                        && count(compacted, Items.GOLD_INGOT) == 0,
                "Exactly 81 gold nuggets did not chain to one gold block");
        require(helper, count(compacted, Items.COPPER_BLOCK.weathering().unaffected()) == 1
                        && count(compacted, Items.COPPER_INGOT) == 0,
                "Copper ingots did not compact through the current 3x3 recipe");
        require(helper, count(compacted, Items.NETHERITE_BLOCK) == 1
                        && count(compacted, Items.NETHERITE_INGOT) == 0,
                "Netherite ingots did not compact through the current 3x3 recipe");
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(maxTicks = 20)
    public void installedCraftingModuleEmbedsPortableThreeByThreeGrid(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            ItemStack backpack = new ItemStack(RemnantItemRegistration.BACKPACK_BASIC);
            install(backpack, RemnantItemRegistration.UPGRADE_CRAFTING);
            player.setItemInHand(InteractionHand.MAIN_HAND, backpack);
            backpack.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);

            require(helper, player.containerMenu instanceof dev.totem.remnant.inventory.BackpackMenu,
                    "Using the backpack did not open the extended backpack menu");
            dev.totem.remnant.inventory.BackpackMenu menu =
                    (dev.totem.remnant.inventory.BackpackMenu) player.containerMenu;
            require(helper, menu.craftingInputSlots().size() == 9,
                    "Backpack menu did not expose a 3x3 crafting grid");
            menu.craftingInputSlots().get(0).set(new ItemStack(Items.OAK_PLANKS));
            menu.craftingInputSlots().get(1).set(new ItemStack(Items.OAK_PLANKS));
            menu.craftingInputSlots().get(3).set(new ItemStack(Items.OAK_PLANKS));
            menu.craftingInputSlots().get(4).set(new ItemStack(Items.OAK_PLANKS));
            require(helper, menu.craftingResultSlot().getItem().is(Items.CRAFTING_TABLE),
                    "Embedded 3x3 grid did not resolve the live crafting-table recipe");
            require(helper, player.containerMenu == menu,
                    "Embedded crafting unexpectedly replaced the backpack menu");
            ItemStack crafted = menu.craftingResultSlot().safeTake(1, 1, player);
            require(helper, crafted.is(Items.CRAFTING_TABLE),
                    "Embedded crafting result could not be taken");
            require(helper, menu.craftingInputSlots().stream().noneMatch(slot -> slot.hasItem()),
                    "Taking the embedded crafting result did not consume its ingredients");

            menu.craftingInputSlots().getFirst().set(new ItemStack(Items.OAK_PLANKS, 3));
            require(helper, !menu.getSlot(menu.upgradeSlotStart()).mayPickup(player),
                    "Crafting module could be removed while its soon-hidden grid held ingredients");
            require(helper, menu.quickMoveStack(player, menu.craftingInputSlotStart())
                            .is(Items.OAK_PLANKS),
                    "Could not safely return unfinished ingredients before module removal");
            require(helper, menu.getSlot(menu.upgradeSlotStart()).mayPickup(player),
                    "Emptying the crafting grid did not permit module removal");
            menu.getSlot(menu.upgradeSlotStart()).set(ItemStack.EMPTY);
            menu.broadcastChanges();
            require(helper, !menu.isCraftingEnabled()
                            && !menu.craftingResultSlot().isActive()
                            && menu.craftingInputSlots().stream().noneMatch(slot -> slot.isActive()),
                    "Removing the crafting module left its hidden slots interactive");
            require(helper, countPlayerInventory(player, Items.OAK_PLANKS) == 3,
                    "Moving unfinished ingredients out before removal changed their count");
            helper.succeed();
        } finally {
            player.discard();
        }
    }

    @SuppressWarnings("removal")
    @GameTest(maxTicks = 20)
    public void craftingResultClicksAndQuickMovesNeverDropItems(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            // Other tests also create mock players at (0, 0, 0). Observe drops
            // inside this test's own structure so unrelated item entities cannot
            // make a successful result pickup look like an accidental drop.
            var position = helper.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1));
            player.setPos(position.getX() + 0.5, position.getY(), position.getZ() + 0.5);
            require(helper, nearbyDrops(player) == 0, "Crafting fixture already contains an ItemEntity");
            ItemStack backpack = new ItemStack(RemnantItemRegistration.BACKPACK_BASIC);
            install(backpack, RemnantItemRegistration.UPGRADE_CRAFTING);
            player.setItemInHand(InteractionHand.MAIN_HAND, backpack);
            backpack.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            dev.totem.remnant.inventory.BackpackMenu menu =
                    (dev.totem.remnant.inventory.BackpackMenu) player.containerMenu;

            fillCraftingTableRecipe(menu);
            menu.clicked(menu.craftingResultSlotIndex(), 0, ContainerInput.PICKUP, player);
            require(helper, menu.getCarried().is(Items.CRAFTING_TABLE),
                    "A normal result click did not put the crafted item on the cursor");
            require(helper, menu.craftingInputSlots().stream().noneMatch(slot -> slot.hasItem()),
                    "A normal result click did not consume exactly one recipe");
            require(helper, nearbyDrops(player) == 0,
                    "A normal result click spawned an ItemEntity");

            menu.setCarried(ItemStack.EMPTY);
            fillCraftingTableRecipe(menu);
            ItemStack moved = menu.quickMoveStack(player, menu.craftingResultSlotIndex());
            require(helper, moved.is(Items.CRAFTING_TABLE)
                            && countPlayerInventory(player, Items.CRAFTING_TABLE) == 1,
                    "Shift-click did not safely move the result into the player inventory");
            require(helper, menu.craftingInputSlots().stream().noneMatch(slot -> slot.hasItem()),
                    "Shift-click did not consume exactly one recipe");
            require(helper, nearbyDrops(player) == 0,
                    "Shift-click spawned an ItemEntity despite available inventory space");
            helper.succeed();
        } finally {
            player.discard();
        }
    }

    @SuppressWarnings("removal")
    @GameTest(maxTicks = 20)
    public void openBackpackViewStaysSynchronizedAfterCompaction(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            ItemStack backpack = new ItemStack(RemnantItemRegistration.BACKPACK_BASIC);
            install(backpack, RemnantItemRegistration.UPGRADE_COMPACTION);
            player.setItemInHand(InteractionHand.MAIN_HAND, backpack);
            DeathBackpackInventory storage = new DeathBackpackInventory(
                    player, InteractionHand.MAIN_HAND, 9);

            storage.setItem(0, new ItemStack(Items.RAW_GOLD, 9));

            require(helper, storage.getItem(0).is(Items.RAW_GOLD_BLOCK)
                            && storage.getItem(0).getCount() == 1,
                    "Open backpack view kept stale raw gold after component compaction");
            require(helper, backpack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
                            .nonEmptyItemCopyStream().anyMatch(stack -> stack.is(Items.RAW_GOLD_BLOCK)),
                    "Compacted open backpack did not persist its raw-gold block");
            helper.succeed();
        } finally {
            player.discard();
        }
    }

    @SuppressWarnings("removal")
    @GameTest(maxTicks = 40)
    public void soulboundChargeRetainsBackpackOnceAndConsumesIt(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            ItemStack backpack = new ItemStack(RemnantItemRegistration.BACKPACK_BASIC);
            install(backpack, RemnantItemRegistration.UPGRADE_SOULBOUND_CHARGE);
            backpack.set(DataComponents.CONTAINER,
                    ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND, 5))));
            player.getInventory().setItem(0, backpack);
            player.getInventory().setItem(1, new ItemStack(Items.APPLE, 2));

            require(helper, DeathBackpackCaptureService.captureBeforeVanillaDrop(player, helper.getLevel()),
                    "Death capture did not commit around a charged backpack");
            require(helper, player.getInventory().isEmpty(),
                    "Charged backpack was not staged separately from death capture");
            require(helper, SoulboundDeathItemRetention.restoreAfterRespawn(player),
                    "Charged backpack was not restored");

            ItemStack restored = player.getInventory().getItem(0);
            require(helper, restored.is(RemnantItemRegistration.BACKPACK_BASIC),
                    "Restored item was not the protected backpack");
            require(helper, !BackpackUpgradeData.has(restored, BackpackUpgradeType.SOULBOUND_CHARGE),
                    "Single-use soulbound module was not consumed");
            require(helper, restored.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
                            .nonEmptyItemCopyStream().anyMatch(stack -> stack.is(Items.DIAMOND)
                                    && stack.getCount() == 5),
                    "Protected backpack contents were not retained");
            helper.succeed();
        } finally {
            player.discard();
        }
    }

    @GameTest(maxTicks = 40)
    @SuppressWarnings("removal")
    public void automationSettingsAreIndependentAndServerOwned(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        try {
            var bag = new ItemStack(RemnantItemRegistration.BACKPACK_STANDARD);
            install(bag, RemnantItemRegistration.UPGRADE_MATCHING_PICKUP, RemnantItemRegistration.UPGRADE_COMPACTION);
            player.setItemInHand(InteractionHand.MAIN_HAND, bag);
            bag.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            var menu = (BackpackMenu) player.containerMenu;
            int allow = AutomationControls.button(Channel.PICKUP, AutomationControls.CYCLE);
            int set = AutomationControls.button(Channel.PICKUP, AutomationControls.SET);
            int toggle = AutomationControls.button(Channel.COMPACTION, AutomationControls.TOGGLE);
            require(helper, !menu.clickMenuButton(player, 999) && !menu.clickMenuButton(player, set),
                    "Unknown controls or an empty cursor were accepted");
            var sample = new ItemStack(Items.RAW_IRON, 7);
            sample.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Private sample name"));
            menu.setCarried(sample.copy());
            require(helper, menu.clickMenuButton(player, allow) && menu.clickMenuButton(player, set)
                    && menu.clickMenuButton(player, toggle), "Could not configure installed modules");
            require(helper, ItemStack.matches(menu.getCarried(), sample)
                    && !bag.get(DataComponents.CUSTOM_DATA).copyTag().toString().contains("Private sample name"),
                    "Ghost samples consumed an item or copied private metadata");
            menu.setCarried(ItemStack.EMPTY);
            var pickup = new ItemStack(Items.RAW_IRON, 2);
            require(helper, player.getInventory().add(pickup) && pickup.isEmpty()
                    && menu.storage().getItem(0).getCount() == 2, "Open view missed automatic pickup");
            menu.storage().setItem(1, new ItemStack(Items.DIRT));
            require(helper, bag.get(DataComponents.CONTAINER).nonEmptyItemCopyStream().count() == 2
                    && menu.storage().removeItem(0, 2).getCount() == 2 && menu.storage().removeItem(1, 1).is(Items.DIRT),
                    "A later edit overwrote the automatic deposit");
            player.closeContainer();
            require(helper, !menu.clickMenuButton(player, toggle), "Closed menu changed automation");
            var incoming = new ItemStack(Items.RAW_IRON, 9);
            require(helper, BackpackMatchingPickup.deposit(player.getInventory(), incoming) && incoming.isEmpty()
                    && bag.get(DataComponents.CONTAINER).nonEmptyItemCopyStream().anyMatch(s -> s.is(Items.RAW_IRON)),
                    "Allow list failed on an empty bag or paused compaction still ran");
            require(helper, !BackpackMatchingPickup.deposit(player.getInventory(), new ItemStack(Items.RAW_GOLD)),
                    "Pickup allow list admitted another item");
            bag.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            menu = (BackpackMenu) player.containerMenu;
            require(helper, menu.automation().filter(Channel.PICKUP).samples().getFirst() == Items.RAW_IRON
                    && !menu.automation().filter(Channel.COMPACTION).enabled(), "Settings lost on reopen");
            require(helper, menu.clickMenuButton(player, allow) && menu.clickMenuButton(player, toggle)
                    && menu.clickMenuButton(player, AutomationControls.button(Channel.COMPACTION, AutomationControls.CYCLE)),
                    "Unable to switch pickup to deny and compaction to allow");
            menu.setCarried(new ItemStack(Items.RAW_GOLD));
            require(helper, menu.clickMenuButton(player, AutomationControls.button(Channel.COMPACTION, AutomationControls.SET)),
                    "Could not configure compaction independently");
            menu.setCarried(ItemStack.EMPTY);
            player.closeContainer();
            require(helper, !BackpackMatchingPickup.deposit(player.getInventory(), new ItemStack(Items.RAW_IRON))
                    && BackpackMatchingPickup.deposit(player.getInventory(), new ItemStack(Items.RAW_GOLD, 9)),
                    "Pickup deny rule did not exclude exactly raw iron");
            var contents = bag.get(DataComponents.CONTAINER).nonEmptyItemCopyStream().toList();
            require(helper, contents.size() == 2 && contents.get(0).is(Items.RAW_IRON)
                    && contents.get(0).getCount() == 9 && contents.get(1).is(Items.RAW_GOLD_BLOCK),
                    "Compaction did not respect its independent input list");
            install(bag, RemnantItemRegistration.UPGRADE_MATCHING_PICKUP);
            bag.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            menu = (BackpackMenu) player.containerMenu;
            require(helper, !menu.clickMenuButton(player, toggle)
                    && menu.clickMenuButton(player, AutomationControls.button(Channel.PICKUP, AutomationControls.CLEAR))
                    && menu.automation().filter(Channel.PICKUP).samples().getFirst() == Items.AIR,
                    "Missing upgrade accepted controls or sample would not clear");
            player.setItemInHand(InteractionHand.MAIN_HAND, bag.copy());
            require(helper, !menu.clickMenuButton(player, allow), "Replaced backpack accepted stale controls");
            helper.succeed();
        } finally {
            player.discard();
        }
    }

    @GameTest(maxTicks = 40)
    @SuppressWarnings("removal")
    public void reservedAndRememberedSlotsSurvivePickupSortingAndReopen(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        try {
            var bag = new ItemStack(RemnantItemRegistration.BACKPACK_STANDARD);
            install(bag, RemnantItemRegistration.UPGRADE_MATCHING_PICKUP, RemnantItemRegistration.UPGRADE_COMPACTION);
            player.setItemInHand(InteractionHand.MAIN_HAND, bag);
            bag.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            var menu = (BackpackMenu) player.containerMenu;
            require(helper, !menu.clickMenuButton(player, BackpackLayout.PIN + 18)
                    && !menu.clickMenuButton(player, BackpackLayout.REMEMBER + 17)
                    && !menu.clickMenuButton(player, Integer.MAX_VALUE), "Unusable layout buttons were accepted");
            require(helper, menu.clickMenuButton(player, BackpackLayout.PIN), "Could not pin an empty slot");
            menu.setCarried(new ItemStack(Items.RAW_IRON, 7));
            require(helper, menu.clickMenuButton(player, BackpackLayout.REMEMBER + 17)
                    && menu.getCarried().getCount() == 7, "Remembering a sample consumed it");
            menu.setCarried(new ItemStack(Items.DIRT));
            menu.clicked(17, 0, ContainerInput.PICKUP, player);
            require(helper, !menu.getSlot(17).hasItem() && menu.getCarried().is(Items.DIRT),
                    "Different item entered remembered slot");
            menu.setCarried(ItemStack.EMPTY);
            require(helper, player.getInventory().add(new ItemStack(Items.RAW_IRON, 8))
                    && menu.getSlot(17).getItem().getCount() == 8, "Empty memory did not attract incoming iron");
            menu.storage().setItem(0, new ItemStack(Items.RAW_IRON));
            require(helper, menu.getSlot(0).getItem().is(Items.RAW_IRON), "Pinned iron was consumed by compaction");
            require(helper, player.getInventory().add(new ItemStack(Items.RAW_IRON))
                    && menu.getSlot(0).getItem().getCount() == 1 && !menu.getSlot(17).hasItem()
                    && menu.getSlot(1).getItem().is(Items.RAW_IRON_BLOCK), "Output overwrote reserved inputs");
            menu.storage().setItem(16, new ItemStack(Items.APPLE));
            require(helper, BackpackActions.sort(player, false) && menu.getSlot(0).getItem().is(Items.RAW_IRON)
                    && menu.getSlot(1).getItem().is(Items.APPLE) && !menu.getSlot(17).hasItem(),
                    "Sort did not preserve reserved slots");
            player.closeContainer();
            require(helper, !menu.clickMenuButton(player, BackpackLayout.PIN), "Stale menu could edit layout");
            bag.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            menu = (BackpackMenu) player.containerMenu;
            require(helper, menu.layout().locked(0) && menu.layout().remembers(Items.RAW_IRON, 18),
                    "Reopen lost layout");
            player.getInventory().setItem(9, new ItemStack(Items.RAW_IRON, 2));
            require(helper, !menu.quickMoveStack(player, menu.playerSlotStart()).isEmpty()
                    && menu.getSlot(17).getItem().getCount() == 2 && menu.getSlot(0).getItem().getCount() == 1,
                    "Quick transfer did not honor memory before ordinary stacks");
            require(helper, menu.clickMenuButton(player, BackpackLayout.PIN)
                    && menu.clickMenuButton(player, BackpackLayout.REMEMBER + 17)
                    && !menu.layout().configured(18), "Layout could not be cleared");
            helper.succeed();
        } finally {
            player.discard();
        }
    }

    @GameTest(maxTicks = 40)
    @SuppressWarnings("removal")
    public void panelHoverAndFullBagRespectLayout(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        try {
            var bag = new ItemStack(RemnantItemRegistration.BACKPACK_BASIC);
            install(bag, RemnantItemRegistration.UPGRADE_COMPACTION);
            player.setItemInHand(InteractionHand.MAIN_HAND, bag);
            bag.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            var menu = (BackpackMenu) player.containerMenu;
            menu.setCarried(new ItemStack(Items.RAW_IRON));
            require(helper, menu.clickMenuButton(player, BackpackLayout.REMEMBER + 6)
                    && menu.clickMenuButton(player, BackpackLayout.PIN + 1), "Layout setup failed");
            menu.setCarried(ItemStack.EMPTY);
            player.closeContainer();
            var contents = new ArrayList<ItemStack>();
            for (int i = 0; i < 9; i++) contents.add(new ItemStack(Items.STONE, 64));
            contents.set(1, new ItemStack(Items.RAW_IRON, 3));
            contents.set(6, new ItemStack(Items.RAW_IRON, 9));
            bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
            var before = bag.copy();
            require(helper, !BackpackCompaction.compactIfEnabled(helper.getLevel(), bag) && ItemStack.matches(before, bag),
                    "Compaction used a remembered input slot for the output or lost materials");
            contents.set(6, ItemStack.EMPTY);
            contents.set(8, new ItemStack(Items.APPLE));
            bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
            var access = (dev.totem.remnant.inventory.BackpackPanelMenuAccess) player.inventoryMenu;
            access.totem$selectBackpackSlot(0);
            var panel = access.totem$getBackpackPanel();
            require(helper, !panel.canPlaceItem(6, new ItemStack(Items.DIRT))
                    && panel.canPlaceItem(6, new ItemStack(Items.RAW_IRON)), "Panel ignored the remembered type");
            require(helper, BackpackActions.sort(player, false)
                    && panel.getItem(0).is(Items.APPLE) && panel.getItem(6).isEmpty()
                    && panel.getItem(1).getCount() == 3, "Panel sort changed reserved positions");
            require(helper, BackpackActions.sortHovered(player, 36, bag.copy())
                    && panel.getItem(6).isEmpty() && panel.getItem(1).getCount() == 3, "Hovered sort moved a reservation");
            player.getInventory().setItem(9, new ItemStack(Items.RAW_IRON, 2));
            require(helper, BackpackActions.sort(player, true) && panel.getItem(6).getCount() == 2
                    && panel.getItem(1).getCount() == 3 && player.getInventory().getItem(9).isEmpty(),
                    "Matching sort did not fill memory or changed the pinned sample");
            helper.succeed();
        } finally {
            player.discard();
        }
    }

    private static void install(ItemStack backpack, net.minecraft.world.item.Item... modules) {
        int capacity = ((dev.totem.remnant.item.TieredBackpackItem) backpack.getItem())
                .tier().upgradeSlots();
        List<ItemStack> installed = new ArrayList<>(capacity);
        for (net.minecraft.world.item.Item module : modules) installed.add(new ItemStack(module));
        while (installed.size() < capacity) installed.add(ItemStack.EMPTY);
        BackpackUpgradeData.write(backpack, installed, capacity);
    }

    private static void fillCraftingTableRecipe(dev.totem.remnant.inventory.BackpackMenu menu) {
        menu.craftingInputSlots().get(0).set(new ItemStack(Items.OAK_PLANKS));
        menu.craftingInputSlots().get(1).set(new ItemStack(Items.OAK_PLANKS));
        menu.craftingInputSlots().get(3).set(new ItemStack(Items.OAK_PLANKS));
        menu.craftingInputSlots().get(4).set(new ItemStack(Items.OAK_PLANKS));
    }

    private static int nearbyDrops(ServerPlayer player) {
        return player.level().getEntitiesOfClass(
                ItemEntity.class,
                new AABB(player.blockPosition()).inflate(4.0D),
                ItemEntity::isAlive
        ).size();
    }

    private static int count(List<ItemStack> stacks, net.minecraft.world.item.Item item) {
        return stacks.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static int countPlayerInventory(ServerPlayer player, net.minecraft.world.item.Item item) {
        int total = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(item)) total += stack.getCount();
        }
        return total;
    }

    private static void require(GameTestHelper helper, boolean condition, String message) {
        if (!condition) helper.fail(message);
    }
}
