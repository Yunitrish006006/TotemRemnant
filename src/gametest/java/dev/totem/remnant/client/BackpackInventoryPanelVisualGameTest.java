package dev.totem.remnant.client;

import dev.totem.remnant.registry.RemnantItemRegistration;
import dev.totem.remnant.client.screen.BackpackScreen;
import dev.totem.remnant.inventory.BackpackMenu;
import dev.totem.remnant.inventory.BackpackPanelMenuAccess;
import dev.totem.remnant.upgrade.BackpackUpgradeData;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

/** Captures the real vanilla inventory with Remnant's adjacent ordinary-backpack panel. */
@SuppressWarnings("UnstableApiUsage")
public final class BackpackInventoryPanelVisualGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        selectLanguage(context, "zh_tw");
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            singleplayer.getConnection().waitForChunksRender();
            singleplayer.getServer().runOnServer(server -> {
                var players = server.getPlayerList().getPlayers();
                if (players.isEmpty()) {
                    throw new IllegalStateException("Client GameTest server did not provide a player");
                }
                var player = players.getFirst();
                player.getInventory().setItem(0, visualBackpack());
                player.getInventory().setItem(1,
                        new ItemStack(RemnantItemRegistration.BACKPACK_BASIC));
                player.getInventory().setItem(2, new ItemStack(Items.OAK_LOG, 32));
                player.getInventory().setItem(3, new ItemStack(Items.OAK_PLANKS, 4));
                player.inventoryMenu.broadcastFullState();
            });
            context.waitFor(client -> client.player != null
                    && client.player.getInventory().getItem(0)
                    .is(RemnantItemRegistration.BACKPACK_ADVANCED));
            context.runOnClient(client -> {
                if (client.player == null) {
                    throw new IllegalStateException("Client GameTest did not provide a player inventory");
                }
                client.setScreenAndShow(new InventoryScreen(client.player));
            });
            context.waitForScreen(InventoryScreen.class);
            context.waitTicks(120);
            context.runOnClient(client -> {
                BackpackPanelMenuAccess access = (BackpackPanelMenuAccess) client.player.inventoryMenu;
                int firstPanelSlot = access.totem$getBackpackPanelSlotStart();
                if (!client.player.inventoryMenu.getSlot(firstPanelSlot).isActive()
                        || !client.player.inventoryMenu.getSlot(firstPanelSlot).getItem().is(Items.DIAMOND)
                        || client.player.inventoryMenu.getSlot(firstPanelSlot).x <= -1_000) {
                    throw new AssertionError("Backpack side panel must expose positioned real menu slots");
                }
            });
            context.takeScreenshot("inventory-backpack-side-panel");

            // Regression: the Remnant side panel must not disturb vanilla InventoryMenu
            // cursor ownership for normal left/right clicks.
            int[] vanillaSlot = inventorySlotCenter(context, 2);
            context.getInput().setCursorPos(vanillaSlot[0], vanillaSlot[1]);
            context.getInput().pressMouse(0);
            context.waitTicks(3);
            context.runOnClient(client -> {
                if (!client.player.inventoryMenu.getCarried().is(Items.OAK_LOG)
                        || client.player.inventoryMenu.getCarried().getCount() != 32
                        || !client.player.getInventory().getItem(2).isEmpty()) {
                    throw new AssertionError("Vanilla InventoryScreen left-click duplicated or desynchronized the stack");
                }
            });
            singleplayer.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                if (!player.inventoryMenu.getCarried().is(Items.OAK_LOG)
                        || player.inventoryMenu.getCarried().getCount() != 32
                        || !player.getInventory().getItem(2).isEmpty()) {
                    throw new AssertionError("Server disagreed with vanilla left-click ownership");
                }
            });

            // Start a fresh double-click after returning the single-click fixture.
            // Client/server assertions between clicks can exceed Minecraft's real
            // double-click deadline on a busy runner, turning it into two single clicks.
            context.waitTicks(8);
            context.getInput().pressMouse(0);
            context.waitTicks(8);
            context.getInput().pressMouse(0);
            context.getInput().pressMouse(0);
            context.waitTicks(3);
            AtomicReference<String> vanillaDoubleClickServerState = new AtomicReference<>();
            singleplayer.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                ItemStack source = player.getInventory().getItem(2);
                ItemStack carried = player.inventoryMenu.getCarried();
                int backpackOak = countContained(player.getInventory().getItem(0), Items.OAK_LOG);
                vanillaDoubleClickServerState.set("source=" + source
                        + ", carried=" + carried
                        + ", backpackOak=" + backpackOak
                        + ", stateId=" + player.inventoryMenu.getStateId());
            });
            context.runOnClient(client -> {
                ItemStack source = client.player.getInventory().getItem(2);
                ItemStack carried = client.player.inventoryMenu.getCarried();
                int backpackOak = countContained(client.player.getInventory().getItem(0), Items.OAK_LOG);
                if (!source.isEmpty()
                        || !carried.is(Items.OAK_LOG)
                        || carried.getCount() != 32
                        || backpackOak != 32) {
                    throw new AssertionError("Vanilla double-click crossed into the backpack panel: "
                            + "client source=" + source + ", carried=" + carried
                            + ", backpackOak=" + backpackOak
                            + "; server " + vanillaDoubleClickServerState.get());
                }
            });

            // Now leave the double-click window and place the carried stack back normally.
            context.waitTicks(8);
            context.getInput().pressMouse(0);
            context.waitTicks(3);
            singleplayer.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                if (!player.inventoryMenu.getCarried().isEmpty()
                        || !player.getInventory().getItem(2).is(Items.OAK_LOG)
                        || player.getInventory().getItem(2).getCount() != 32
                        || countContained(player.getInventory().getItem(0), Items.OAK_LOG) != 32) {
                    throw new AssertionError("Server failed to return the vanilla stack after double-click window");
                }
            });
            context.runOnClient(client -> {
                if (!client.player.inventoryMenu.getCarried().isEmpty()
                        || !client.player.getInventory().getItem(2).is(Items.OAK_LOG)
                        || client.player.getInventory().getItem(2).getCount() != 32
                        || countContained(client.player.getInventory().getItem(0), Items.OAK_LOG) != 32) {
                    throw new AssertionError("Returning the vanilla stack after double-click window changed ownership");
                }
            });

            context.getInput().pressMouse(1);
            context.waitTicks(3);
            context.runOnClient(client -> {
                if (!client.player.inventoryMenu.getCarried().is(Items.OAK_LOG)
                        || client.player.inventoryMenu.getCarried().getCount() != 16
                        || client.player.getInventory().getItem(2).getCount() != 16) {
                    throw new AssertionError("Vanilla InventoryScreen right-click split duplicated or desynchronized items");
                }
            });
            singleplayer.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                if (!player.inventoryMenu.getCarried().is(Items.OAK_LOG)
                        || player.inventoryMenu.getCarried().getCount() != 16
                        || player.getInventory().getItem(2).getCount() != 16) {
                    throw new AssertionError("Server disagreed with vanilla right-click split ownership");
                }
            });

            context.getInput().pressMouse(0);
            context.waitTicks(3);
            context.runOnClient(client -> {
                if (!client.player.inventoryMenu.getCarried().isEmpty()
                        || client.player.getInventory().getItem(2).getCount() != 32) {
                    throw new AssertionError("Merging the vanilla split stack back changed its count");
                }
            });

            // Physical 2x2 crafting regression: right-click one plank into each vanilla
            // crafting input, then take exactly one crafting-table result.
            int[] plankSlot = inventorySlotCenter(context, 3);
            context.getInput().setCursorPos(plankSlot[0], plankSlot[1]);
            context.getInput().pressMouse(0);
            context.waitTicks(2);
            for (int craftSlot = 1; craftSlot <= 4; craftSlot++) {
                int[] craftCenter = menuSlotCenter(context, craftSlot);
                context.getInput().setCursorPos(craftCenter[0], craftCenter[1]);
                context.getInput().pressMouse(1);
                context.waitTicks(2);
            }
            context.waitFor(client -> client.player.inventoryMenu.getCarried().isEmpty()
                    && client.player.inventoryMenu.getSlot(0).getItem().is(Items.CRAFTING_TABLE));
            singleplayer.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                if (!player.inventoryMenu.getCarried().isEmpty()
                        || !player.inventoryMenu.getSlot(0).getItem().is(Items.CRAFTING_TABLE)) {
                    throw new AssertionError("Server did not resolve the vanilla 2x2 crafting result");
                }
                for (int craftSlot = 1; craftSlot <= 4; craftSlot++) {
                    if (!player.inventoryMenu.getSlot(craftSlot).getItem().is(Items.OAK_PLANKS)
                            || player.inventoryMenu.getSlot(craftSlot).getItem().getCount() != 1) {
                        throw new AssertionError("Server vanilla 2x2 input count diverged");
                    }
                }
            });

            int[] resultCenter = menuSlotCenter(context, 0);
            context.getInput().setCursorPos(resultCenter[0], resultCenter[1]);
            context.getInput().pressMouse(0);
            context.waitTicks(3);
            context.runOnClient(client -> {
                if (!client.player.inventoryMenu.getCarried().is(Items.CRAFTING_TABLE)
                        || client.player.inventoryMenu.getCarried().getCount() != 1) {
                    throw new AssertionError("Vanilla 2x2 result was duplicated or desynchronized on the client");
                }
                for (int craftSlot = 1; craftSlot <= 4; craftSlot++) {
                    if (client.player.inventoryMenu.getSlot(craftSlot).hasItem()) {
                        throw new AssertionError("Client vanilla 2x2 input was not consumed exactly once");
                    }
                }
            });
            singleplayer.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                if (!player.inventoryMenu.getCarried().is(Items.CRAFTING_TABLE)
                        || player.inventoryMenu.getCarried().getCount() != 1) {
                    throw new AssertionError("Server vanilla 2x2 result ownership diverged");
                }
                for (int craftSlot = 1; craftSlot <= 4; craftSlot++) {
                    if (player.inventoryMenu.getSlot(craftSlot).hasItem()) {
                        throw new AssertionError("Server vanilla 2x2 input was not consumed exactly once");
                    }
                }
            });
            context.getInput().setCursorPos(plankSlot[0], plankSlot[1]);
            context.getInput().pressMouse(0);
            context.waitTicks(2);

            int[] firstSlot = panelSlotCenter(context, 0);
            int[] secondSlot = panelSlotCenter(context, 1);
            context.getInput().setCursorPos(firstSlot[0], firstSlot[1]);
            context.getInput().pressMouse(0);
            context.waitTicks(3);
            context.runOnClient(client -> {
                if (!client.player.inventoryMenu.getCarried().is(Items.DIAMOND)) {
                    throw new AssertionError("Clicking a backpack panel slot must pick up its stack");
                }
            });
            context.getInput().setCursorPos(secondSlot[0], secondSlot[1]);
            context.getInput().pressMouse(0);
            context.waitTicks(3);
            context.runOnClient(client -> {
                BackpackPanelMenuAccess access = (BackpackPanelMenuAccess) client.player.inventoryMenu;
                int secondPanelSlot = access.totem$getBackpackPanelSlotStart() + 1;
                if (!client.player.inventoryMenu.getCarried().isEmpty()
                        || !client.player.inventoryMenu.getSlot(secondPanelSlot).getItem().is(Items.DIAMOND)) {
                    throw new AssertionError("Clicking an empty backpack panel slot must place the carried stack");
                }
            });
            context.takeScreenshot("inventory-backpack-side-panel-interactive");

            selectLanguage(context, "en_us");
            context.waitTicks(20);
            context.takeScreenshot("inventory-backpack-side-panel-en-us");
            selectLanguage(context, "zh_tw");
            context.waitTicks(20);

            // Open a real synchronized backpack menu and click its side-panel result.
            singleplayer.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                player.closeContainer();
                ItemStack backpack = new ItemStack(RemnantItemRegistration.BACKPACK_BASIC);
                BackpackUpgradeData.write(backpack, List.of(
                        new ItemStack(RemnantItemRegistration.UPGRADE_CRAFTING)), 1);
                player.setItemInHand(InteractionHand.MAIN_HAND, backpack);
                backpack.getItem().use(player.level(), player, InteractionHand.MAIN_HAND);
                if (!(player.containerMenu instanceof BackpackMenu menu)) {
                    throw new AssertionError("Server did not open the real backpack menu");
                }
                fillCraftingTableRecipe(menu);
                menu.broadcastChanges();
            });
            context.waitForScreen(BackpackScreen.class);
            context.waitFor(client -> client.player != null
                    && client.player.containerMenu instanceof BackpackMenu menu
                    && menu.craftingResultSlot().getItem().is(Items.CRAFTING_TABLE));
            context.takeScreenshot("backpack-crafting-result-before-click");
            int[] resultSlot = backpackSlotCenter(context, BackpackMenu.CRAFTING_RESULT_X,
                    BackpackMenu.CRAFTING_RESULT_Y);
            context.getInput().setCursorPos(resultSlot[0], resultSlot[1]);
            String cursorState = context.computeOnClient(client -> {
                BackpackScreen screen = (BackpackScreen) client.gui.screen();
                double cursorX = client.mouseHandler.getScaledXPos(client.getWindow()) * ((double) client.getWindow().getScreenWidth() / client.getWindow().getGuiScaledWidth());
                double cursorY = client.mouseHandler.getScaledYPos(client.getWindow()) * ((double) client.getWindow().getScreenHeight() / client.getWindow().getGuiScaledHeight());
                double xScale = (double) client.getWindow().getScreenWidth()
                        / client.getWindow().getGuiScaledWidth();
                double yScale = (double) client.getWindow().getScreenHeight()
                        / client.getWindow().getGuiScaledHeight();
                double logicalX = cursorX / xScale;
                double logicalY = cursorY / yScale;
                int left = client.getWindow().getGuiScaledWidth() / 2 - 176 / 2
                        - (BackpackMenu.CRAFTING_PANEL_X
                        + BackpackMenu.CRAFTING_PANEL_WIDTH - 176) / 2;
                int visibleRows = Math.min(screen.getMenu().getRowCount(), 6);
                int top = (client.getWindow().getGuiScaledHeight()
                        - (114 + visibleRows * 18)) / 2;
                return "requestedPhysical=" + resultSlot[0] + "," + resultSlot[1]
                        + ", mouseHandlerPhysical=" + cursorX + "," + cursorY
                        + ", logical=" + logicalX + "," + logicalY
                        + ", raw/guiScale=" + xScale + "," + yScale
                        + ", configuredGuiScale=" + client.getWindow().getGuiScale()
                        + ", screen/gui=" + client.getWindow().getScreenWidth() + "x"
                        + client.getWindow().getScreenHeight() + "/"
                        + client.getWindow().getGuiScaledWidth() + "x"
                        + client.getWindow().getGuiScaledHeight()
                        + ", left/top=" + left + "," + top
                        + ", outside=" + screen.hasClickedOutside(
                        logicalX, logicalY)
                        + ", resultActive=" + screen.getMenu().craftingResultSlot().isActive();
            });
            context.getInput().pressMouse(0);
            context.waitTicks(5);
            context.takeScreenshot("backpack-crafting-result-after-click");
            AtomicReference<String> serverClickState = new AtomicReference<>();
            singleplayer.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                BackpackMenu menu = (BackpackMenu) player.containerMenu;
                serverClickState.set("carried=" + menu.getCarried()
                        + ", result=" + menu.craftingResultSlot().getItem()
                        + ", nonEmptyInputs=" + menu.craftingInputSlots().stream()
                        .filter(slot -> slot.hasItem()).count()
                        + ", nearbyItemEntities=" + player.level().getEntitiesOfClass(
                        ItemEntity.class,
                        new AABB(player.blockPosition()).inflate(4.0D),
                        ItemEntity::isAlive
                ).size());
            });
            context.runOnClient(client -> {
                BackpackMenu menu = (BackpackMenu) client.player.containerMenu;
                if (!menu.getCarried().is(Items.CRAFTING_TABLE)) {
                    throw new AssertionError("Physical result click did not reach the synchronized menu: client carried="
                            + menu.getCarried() + ", result=" + menu.craftingResultSlot().getItem()
                            + ", screen=" + client.gui.screen().getClass().getName()
                            + ", cursor=" + cursorState + ", server=" + serverClickState.get());
                }
            });
            singleplayer.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                BackpackMenu menu = (BackpackMenu) player.containerMenu;
                if (!menu.getCarried().is(Items.CRAFTING_TABLE)
                        || menu.craftingInputSlots().stream().anyMatch(slot -> slot.hasItem())) {
                    throw new AssertionError("Real side-panel click did not take the crafting result normally");
                }
                if (!player.level().getEntitiesOfClass(
                        ItemEntity.class,
                        new AABB(player.blockPosition()).inflate(4.0D),
                        ItemEntity::isAlive
                ).isEmpty()) {
                    throw new AssertionError("Clicking the crafting result spawned an ItemEntity");
                }
                player.getInventory().add(menu.getCarried());
                menu.setCarried(ItemStack.EMPTY);
                player.closeContainer();
            });
            context.waitTicks(5);

            context.runOnClient(client -> {
                BackpackMenu menu = BackpackMenu.clientSide(
                        7, client.player.getInventory(), 4, 4);
                menu.getSlot(0).set(new ItemStack(Items.DIAMOND, 12));
                menu.getSlot(3).set(new ItemStack(Items.IRON_PICKAXE));
                menu.getSlot(72).set(new ItemStack(RemnantItemRegistration.UPGRADE_ENDER_ACCESS));
                menu.getSlot(73).set(new ItemStack(RemnantItemRegistration.UPGRADE_BLAST_PROTECTION));
                menu.getSlot(74).set(new ItemStack(RemnantItemRegistration.UPGRADE_FIRE_PROTECTION));
                menu.getSlot(75).set(new ItemStack(RemnantItemRegistration.UPGRADE_VOID_PROTECTION));
                client.player.containerMenu = menu;
                client.setScreenAndShow(new BackpackScreen(
                        menu,
                        client.player.getInventory(),
                        Component.translatable("container.totem.backpack.netherite")
                ));
            });
            context.waitForScreen(BackpackScreen.class);
            context.waitTicks(10);
            context.runOnClient(client -> {
                BackpackScreen screen = (BackpackScreen) client.gui.screen();
                BackpackMenu menu = screen.getMenu();
                if (menu.isCraftingEnabled()
                        || menu.craftingResultSlot().isActive()
                        || menu.craftingInputSlots().stream().anyMatch(slot -> slot.isActive())
                        || !screen.isEnderAccessButtonVisible()) {
                    throw new AssertionError("Crafting slots remained active without the module");
                }
                int left = screen.width / 2 - 176 / 2
                        - (BackpackMenu.CRAFTING_PANEL_X + BackpackMenu.CRAFTING_PANEL_WIDTH - 176) / 2;
                int top = (screen.height - (114 + 4 * 18)) / 2;
                if (!screen.hasClickedOutside(
                        left + BackpackMenu.CRAFTING_RESULT_X + 9,
                        top + BackpackMenu.CRAFTING_RESULT_Y + 9)) {
                    throw new AssertionError("Absent crafting panel still intercepted pointer input");
                }
            });
            context.takeScreenshot("backpack-upgrade-bay-no-crafting");
            int[] enderButton = backpackButtonCenter(context,
                    BackpackScreen.ENDER_BUTTON_X + 10,
                    BackpackScreen.ENDER_BUTTON_Y + 9);
            context.getInput().setCursorPos(enderButton[0], enderButton[1]);
            context.waitTicks(20);
            context.takeScreenshot("backpack-ender-access-zh-tw");
            selectLanguage(context, "en_us");
            context.waitTicks(20);
            context.takeScreenshot("backpack-ender-access-en-us");
            selectLanguage(context, "zh_tw");
            context.waitTicks(10);

            context.runOnClient(client -> {
                BackpackScreen screen = (BackpackScreen) client.gui.screen();
                BackpackMenu menu = screen.getMenu();
                menu.getSlot(menu.upgradeSlotStart()).set(
                        new ItemStack(RemnantItemRegistration.UPGRADE_CRAFTING));
                fillCraftingTableRecipe(menu);
                menu.craftingResultSlot().set(new ItemStack(Items.CRAFTING_TABLE));
                int left = screen.width / 2 - 176 / 2
                        - (BackpackMenu.CRAFTING_PANEL_X + BackpackMenu.CRAFTING_PANEL_WIDTH - 176) / 2;
                int top = (screen.height - (114 + 4 * 18)) / 2;
                if (!menu.isCraftingEnabled()
                        || menu.craftingInputSlots().stream().anyMatch(slot -> !slot.isActive())
                        || screen.hasClickedOutside(
                        left + BackpackMenu.CRAFTING_RESULT_X + 9,
                        top + BackpackMenu.CRAFTING_RESULT_Y + 9)) {
                    throw new AssertionError("Installed crafting panel was not visible and interactive");
                }
            });
            context.waitTicks(2);
            context.takeScreenshot("backpack-upgrade-bay");

            context.runOnClient(client -> client.options.guiScale().set(2));
            context.getInput().resizeWindow(1280, 720);
            context.waitTicks(5);
            for (int modules = 1; modules <= 4; modules++) {
                int capacityModules = modules;
                context.runOnClient(client -> showCapacityBackpack(client, capacityModules));
                context.waitForScreen(BackpackScreen.class);
                context.waitTicks(10);
                context.getInput().setCursorPos(10, 10);
                context.waitTick();
                context.takeScreenshot("backpack-capacity-" + modules + "-modules");
            }
            context.runOnClient(client -> client.options.guiScale().set(3));
            context.getInput().resizeWindow(1280, 720);
            context.runOnClient(client -> showCapacityBackpack(client, 4));
            context.waitForScreen(BackpackScreen.class);
            context.waitTicks(5);
            context.runOnClient(client -> {
                if (client.getWindow().getGuiScale() != 3) {
                    throw new AssertionError("Scrollable backpack must preserve the player's GUI scale");
                }
                BackpackScreen screen = (BackpackScreen) client.gui.screen();
                screen.mouseScrolled(100.0D, 50.0D, 0.0D, -1.0D);
                screen.mouseScrolled(100.0D, 50.0D, 0.0D, -1.0D);
                if (screen.firstVisibleRow() != 2) {
                    throw new AssertionError("Two wheel steps should reveal the final two capacity rows");
                }
                if (screen.getMenu().getSlot(0).isActive()
                        || !screen.getMenu().getSlot(18).isActive()
                        || screen.getMenu().getSlot(18).y != 18
                        || screen.getMenu().getSlot(63).y != 108) {
                    throw new AssertionError("Scrolled visual slots must retain their real menu indices");
                }
            });
            context.takeScreenshot("backpack-capacity-small-screen-scrolled");
            context.runOnClient(client -> {
                client.setScreenAndShow(null);
                if (client.getWindow().getGuiScale() != 3) {
                    throw new AssertionError("Backpack must not modify the player's GUI scale");
                }
                if (client.player != null) client.player.containerMenu = client.player.inventoryMenu;
            });
        }
    }

    private static int countContained(ItemStack containerStack, net.minecraft.world.item.Item item) {
        return containerStack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
                .nonEmptyItemCopyStream()
                .filter(stack -> stack.is(item))
                .mapToInt(ItemStack::getCount)
                .sum();
    }

    private static ItemStack visualBackpack() {
        ItemStack backpack = new ItemStack(RemnantItemRegistration.BACKPACK_ADVANCED);
        NonNullList<ItemStack> contents = NonNullList.withSize(27, ItemStack.EMPTY);
        contents.set(0, new ItemStack(Items.DIAMOND, 12));
        contents.set(3, new ItemStack(Items.IRON_PICKAXE));
        contents.set(8, new ItemStack(Items.TORCH, 48));
        contents.set(10, new ItemStack(Items.BREAD, 16));
        contents.set(17, new ItemStack(Items.WATER_BUCKET));
        contents.set(22, new ItemStack(Items.OAK_LOG, 32));
        contents.set(26, new ItemStack(Items.EMERALD, 7));
        backpack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
        return backpack;
    }

    private static int[] menuSlotCenter(ClientGameTestContext context, int menuSlot) {
        return context.computeOnClient(client -> {
            InventoryScreen screen = (InventoryScreen) client.gui.screen();
            var target = client.player.inventoryMenu.getSlot(menuSlot);
            int left = (screen.width - 176) / 2;
            int top = (screen.height - 166) / 2;
            double xScale = (double) client.getWindow().getScreenWidth()
                    / client.getWindow().getGuiScaledWidth();
            double yScale = (double) client.getWindow().getScreenHeight()
                    / client.getWindow().getGuiScaledHeight();
            return new int[]{
                    (int) Math.round((left + target.x + 9) * xScale),
                    (int) Math.round((top + target.y + 9) * yScale)
            };
        });
    }

    private static int[] inventorySlotCenter(ClientGameTestContext context, int inventorySlot) {
        return context.computeOnClient(client -> {
            InventoryScreen screen = (InventoryScreen) client.gui.screen();
            var menu = client.player.inventoryMenu;
            net.minecraft.world.inventory.Slot target = null;
            for (var slot : menu.slots) {
                if (slot.container == client.player.getInventory()
                        && slot.getContainerSlot() == inventorySlot) {
                    target = slot;
                    break;
                }
            }
            if (target == null) {
                throw new IllegalStateException("Could not find player inventory slot " + inventorySlot);
            }
            int left = (screen.width - 176) / 2;
            int top = (screen.height - 166) / 2;
            double xScale = (double) client.getWindow().getScreenWidth()
                    / client.getWindow().getGuiScaledWidth();
            double yScale = (double) client.getWindow().getScreenHeight()
                    / client.getWindow().getGuiScaledHeight();
            return new int[]{
                    (int) Math.round((left + target.x + 9) * xScale),
                    (int) Math.round((top + target.y + 9) * yScale)
            };
        });
    }

    private static int[] panelSlotCenter(ClientGameTestContext context, int panelSlot) {
        return context.computeOnClient(client -> {
            InventoryScreen screen = (InventoryScreen) client.gui.screen();
            BackpackPanelMenuAccess access = (BackpackPanelMenuAccess) client.player.inventoryMenu;
            var slot = client.player.inventoryMenu.getSlot(
                    access.totem$getBackpackPanelSlotStart() + panelSlot
            );
            int left = (screen.width - 176) / 2;
            int top = (screen.height - 166) / 2;
            double xScale = (double) client.getWindow().getScreenWidth()
                    / client.getWindow().getGuiScaledWidth();
            double yScale = (double) client.getWindow().getScreenHeight()
                    / client.getWindow().getGuiScaledHeight();
            return new int[]{
                    (int) Math.round((left + slot.x + 9) * xScale),
                    (int) Math.round((top + slot.y + 9) * yScale)
            };
        });
    }

    private static int[] backpackSlotCenter(ClientGameTestContext context, int slotX,
                                            int slotY) {
        return context.computeOnClient(client -> {
            BackpackMenu menu = ((BackpackScreen) client.gui.screen()).getMenu();
            int left = client.getWindow().getGuiScaledWidth() / 2 - 176 / 2
                    - (BackpackMenu.CRAFTING_PANEL_X + BackpackMenu.CRAFTING_PANEL_WIDTH - 176) / 2;
            int visibleRows = Math.min(menu.getRowCount(), 6);
            int top = (client.getWindow().getGuiScaledHeight() - (114 + visibleRows * 18)) / 2;
            double xScale = (double) client.getWindow().getScreenWidth()
                    / client.getWindow().getGuiScaledWidth();
            double yScale = (double) client.getWindow().getScreenHeight()
                    / client.getWindow().getGuiScaledHeight();
            return new int[]{
                    (int) Math.round((left + slotX + 9) * xScale),
                    (int) Math.round((top + slotY + 9) * yScale)
            };
        });
    }

    private static int[] backpackButtonCenter(ClientGameTestContext context, int relativeX,
                                              int relativeY) {
        return context.computeOnClient(client -> {
            BackpackScreen screen = (BackpackScreen) client.gui.screen();
            int left = client.getWindow().getGuiScaledWidth() / 2 - 176 / 2
                    - (BackpackMenu.CRAFTING_PANEL_X
                    + BackpackMenu.CRAFTING_PANEL_WIDTH - 176) / 2;
            int visibleRows = Math.min(screen.getMenu().getRowCount(), 6);
            int top = (client.getWindow().getGuiScaledHeight()
                    - (114 + visibleRows * 18)) / 2;
            double xScale = (double) client.getWindow().getScreenWidth()
                    / client.getWindow().getGuiScaledWidth();
            double yScale = (double) client.getWindow().getScreenHeight()
                    / client.getWindow().getGuiScaledHeight();
            return new int[]{
                    (int) Math.round((left + relativeX) * xScale),
                    (int) Math.round((top + relativeY) * yScale)
            };
        });
    }

    private static void fillCraftingTableRecipe(BackpackMenu menu) {
        menu.craftingInputSlots().get(0).set(new ItemStack(Items.OAK_PLANKS));
        menu.craftingInputSlots().get(1).set(new ItemStack(Items.OAK_PLANKS));
        menu.craftingInputSlots().get(3).set(new ItemStack(Items.OAK_PLANKS));
        menu.craftingInputSlots().get(4).set(new ItemStack(Items.OAK_PLANKS));
    }

    private static void selectLanguage(ClientGameTestContext context, String language) {
        AtomicReference<CompletableFuture<Void>> reload = new AtomicReference<>();
        context.runOnClient(client -> {
            client.options.languageCode = language;
            client.getLanguageManager().setSelected(language);
            reload.set(client.reloadResourcePacks());
        });
        context.waitFor(client -> reload.get() != null && reload.get().isDone());
        context.waitFor(client -> client.gui.overlay() == null);
    }

    private static void showCapacityBackpack(Minecraft client, int capacityModules) {
        int rows = 4 + capacityModules;
        BackpackMenu menu = BackpackMenu.clientSide(
                8 + capacityModules, client.player.getInventory(), rows, 4);
        menu.getSlot(0).set(new ItemStack(Items.DIAMOND_PICKAXE));
        menu.getSlot(1).set(new ItemStack(Items.DIAMOND_AXE));
        menu.getSlot(2).set(new ItemStack(Items.TORCH, 64));
        menu.getSlot(9).set(new ItemStack(Items.OAK_LOG, 32));
        menu.getSlot(10).set(new ItemStack(Items.COBBLESTONE, 64));
        menu.getSlot(18).set(new ItemStack(Items.IRON_INGOT, 24));
        menu.getSlot(19).set(new ItemStack(Items.GOLD_INGOT, 12));
        menu.getSlot(27).set(new ItemStack(Items.BREAD, 16));
        menu.getSlot(28).set(new ItemStack(Items.WATER_BUCKET));

        ItemStack[][] addedRows = {
                stacks(Items.OAK_LOG, Items.COBBLESTONE, Items.RAW_IRON, Items.RAW_GOLD,
                        Items.COAL, Items.WHEAT, Items.BREAD, Items.EMERALD, Items.DIAMOND),
                stacks(Items.REDSTONE, Items.LAPIS_LAZULI, Items.QUARTZ, Items.COPPER_INGOT,
                        Items.IRON_INGOT, Items.GOLD_INGOT, Items.AMETHYST_SHARD,
                        Items.ENDER_PEARL, Items.BLAZE_ROD),
                stacks(Items.WHEAT_SEEDS, Items.CARROT, Items.POTATO, Items.BEETROOT_SEEDS,
                        Items.MELON_SEEDS, Items.PUMPKIN_SEEDS, Items.SUGAR_CANE,
                        Items.CACTUS, Items.COCOA_BEANS),
                stacks(Items.NETHERRACK, Items.BLACKSTONE, Items.BASALT, Items.SOUL_SAND,
                        Items.END_STONE, Items.OBSIDIAN, Items.CRYING_OBSIDIAN,
                        Items.GLOWSTONE, Items.NETHERITE_SCRAP)
        };
        for (int row = 0; row < capacityModules; row++) {
            for (int column = 0; column < 9; column++) {
                menu.getSlot(36 + row * 9 + column).set(addedRows[row][column]);
            }
        }

        int upgradeStart = rows * 9 + 36;
        for (int module = 0; module < capacityModules; module++) {
            menu.getSlot(upgradeStart + module).set(
                    new ItemStack(RemnantItemRegistration.UPGRADE_CAPACITY));
        }
        client.player.containerMenu = menu;
        client.setScreenAndShow(new BackpackScreen(
                menu,
                client.player.getInventory(),
                Component.translatable("container.totem.backpack.netherite")
        ));
    }

    private static ItemStack[] stacks(net.minecraft.world.item.Item... items) {
        ItemStack[] result = new ItemStack[items.length];
        for (int index = 0; index < items.length; index++) {
            result[index] = new ItemStack(items[index], index % 3 == 0 ? 32 : 16);
        }
        return result;
    }
}
