package dev.totem.remnant.client;

import dev.totem.core.api.v1.manual.TotemManualAssembler;
import dev.totem.remnant.registry.RemnantGameRules;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.item.ItemStack;

/** Captures each virtual spread of the localized Totem manual in the production book screen. */
@SuppressWarnings("UnstableApiUsage")
public final class TotemManualVisualGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        String original = context.computeOnClient(client -> client.options.languageCode);
        int scale = context.computeOnClient(client -> client.options.guiScale().get());
        context.runOnClient(client -> client.options.guiScale().set(3));
        context.getInput().resizeWindow(1280, 720);

        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            singleplayer.getConnection().waitForChunksRender();
            singleplayer.getServer().runOnServer(server -> server.getGameRules().set(
                    RemnantGameRules.DEATH_BACKPACK_OWNER_PICKUP_ONLY,
                    false,
                    server
            ));
            context.waitFor(client -> RemnantGameRules.clientRulesSynchronized()
                    && !RemnantGameRules.clientDeathBackpackOwnerPickupOnly());
            for (String language : new String[]{"zh_tw", "en_us", "ja_jp", "es_es"}) {
                selectLanguage(context, language);
                captureManual(context, language);
            }
        } finally {
            context.runOnClient(client -> client.options.guiScale().set(scale));
            selectLanguage(context, original);
        }
    }

    private void selectLanguage(ClientGameTestContext context, String language) {
        var reload = context.computeOnClient(client -> {
            client.options.languageCode = language;
            client.getLanguageManager().setSelected(language);
            return client.reloadResourcePacks();
        });
        context.waitFor(client -> reload.isDone() && client.gui.overlay() == null);
        reload.join();
    }

    private void captureManual(ClientGameTestContext context, String language) {
        int pageCount = context.computeOnClient(client -> {
            if (I18n.get("book.totem.remnant.packing.page.4").equals("book.totem.remnant.packing.page.4")
                    || (language.equals("zh_tw") && !I18n.get("book.totem.remnant.basics.title").equals("背包與升級"))) {
                throw new AssertionError("Missing manual resources for " + language);
            }
            ItemStack manual = TotemManualAssembler.create();
            int count = TotemManualAssembler.virtualPages(TotemManualAssembler.sections(manual)).size();
            if (count < 40) {
                throw new AssertionError("Missing Remnant chapter in manual");
            }
            client.setScreenAndShow(new BookViewScreen(BookViewScreen.BookAccess.fromItem(manual)));
            return count;
        });
        context.waitForScreen(BookViewScreen.class);
        context.waitTicks(10);

        for (int page = 0; page < pageCount; page += 2) {
            int capturedPage = page;
            context.runOnClient(client -> {
                BookViewScreen screen = (BookViewScreen) client.gui.screen();
                if (screen == null) {
                    throw new AssertionError("Totem manual screen closed before page " + (capturedPage + 1));
                }
                if (!screen.setPage(capturedPage) && capturedPage > 0) {
                    throw new AssertionError("Cannot open manual page " + (capturedPage + 1));
                }
            });
            context.waitTicks(2);
            int rightPage = Math.min(page + 2, pageCount);
            context.takeScreenshot("totem-manual-%s-spread-%02d-%02d".formatted(language, page + 1, rightPage));
        }

        context.runOnClient(client -> client.setScreenAndShow(null));
    }
}
