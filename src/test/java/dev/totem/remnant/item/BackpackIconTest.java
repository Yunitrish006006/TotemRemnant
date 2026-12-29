package dev.totem.remnant.item;

import com.google.gson.JsonParser;
import dev.totem.remnant.upgrade.BackpackUpgradeType;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class BackpackIconTest {
    private static final String ASSETS = "/assets/totem/";

    @Test
    void tierTrimsAndModuleBadgesHaveDistinctSprites() throws IOException {
        var sprites = new HashSet<String>();
        for (var tier : TieredBackpackItem.BackpackTier.values()) {
            String name = tier.name().toLowerCase(Locale.ROOT);
            assertTrue(sprites.add(sprite("backpack_" + name, "layer0", name + "_body")), name);
            assertTrue(sprites.add(sprite("backpack_" + name, "layer1", name)), name);
            assertTrue(sprites.add(sprite("backpack_" + name, "layer2", name + "_pocket")), name);
        }
        for (int count = 2; count <= 4; count++) {
            String name = "capacity_" + count;
            assertTrue(sprites.add(sprite("backpack/" + name, "layer0", name)), name);
        }
        assertTrue(sprites.add(sprite("death_backpack", "layer0", "death")));
        for (var upgrade : BackpackUpgradeType.values()) {
            String name = "badge_" + upgrade.name().toLowerCase(Locale.ROOT);
            assertTrue(sprites.add(sprite("backpack/" + name, "layer0", name)), name);
        }
    }

    @Test
    void guiKeepsSpritesAndOtherContextsHaveDepth() throws IOException {
        for (String tier : java.util.List.of("basic", "standard", "advanced", "netherite", "death")) {
            String item = tier.equals("death") ? "death_backpack" : "backpack_" + tier;
            var selector = json("items/remnant/" + item).getAsJsonObject("model");
            assertEquals("minecraft:display_context", selector.get("property").getAsString());
            var gui = selector.getAsJsonArray("cases").get(0).getAsJsonObject();
            assertEquals("gui", gui.get("when").getAsString());
            assertEquals("totem:item/remnant/" + item, gui.getAsJsonObject("model").get("model").getAsString());
            var mesh = selector.getAsJsonObject("fallback");
            assertEquals("totem:item/remnant/backpack/pack_" + tier, mesh.get("model").getAsString());
            if (!tier.equals("death")) {
                assertEquals(gui.getAsJsonObject("model").get("tints"), mesh.get("tints"));
                assertEquals("totem:remnant_accent", mesh.getAsJsonArray("tints").get(2)
                        .getAsJsonObject().get("type").getAsString());
            }
            var model = json("models/item/remnant/backpack/pack_" + tier);
            if (!tier.equals("death")) {
                assertEquals("totem:item/remnant/backpack/cloth_leather", model.getAsJsonObject("textures").get("skin").getAsString());
            }
            var parts = model.getAsJsonArray("elements");
            assertTrue(parts.size() > 1);
            for (var part : parts) {
                var from = part.getAsJsonObject().getAsJsonArray("from");
                var to = part.getAsJsonObject().getAsJsonArray("to");
                for (int axis = 0; axis < 3; axis++) {
                    assertTrue(from.get(axis).getAsFloat() >= 0 && from.get(axis).getAsFloat() < to.get(axis).getAsFloat()
                            && to.get(axis).getAsFloat() <= 16, tier);
                }
            }
        }
    }

    @Test
    void leatherTrimAndDedicatedSlotArt() throws IOException {
        var palette = java.util.Set.of(0x321d19, 0xe8b579, 0xc78850, 0x9c5832, 0x743a21,
                0x552819, 0x3d2016, 0xffe2b4, 0xd7995a, 0x804427);
        for (String tier : java.util.List.of("basic", "standard", "advanced", "netherite")) {
            for (int pixel : pixels("item/remnant/backpack/" + tier))
                if (pixel >>> 24 != 0) assertTrue(palette.contains(pixel & 0xffffff), tier);
        }
        var pack = pixels("gui/sprites/container/slot/backpack");
        var wings = pixels("gui/sprites/container/slot/elytra");
        assertFalse(Arrays.equals(pack, wings));
        assertTrue(Arrays.stream(pack).anyMatch(p -> p >>> 24 == 255));
        assertTrue(Arrays.stream(wings).anyMatch(p -> p >>> 24 == 255));
    }

    private static int[] pixels(String path) throws IOException {
        try (var input = BackpackIconTest.class.getResourceAsStream(ASSETS + "textures/" + path + ".png")) {
            assertNotNull(input, path);
            var image = ImageIO.read(input);
            assertEquals(16, image.getWidth());
            assertEquals(16, image.getHeight());
            return image.getRGB(0, 0, 16, 16, null, 0, 16);
        }
    }

    private static com.google.gson.JsonObject json(String path) throws IOException {
        try (var input = BackpackIconTest.class.getResourceAsStream(ASSETS + path + ".json")) {
            assertNotNull(input, path);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test
    void upgradeItemsHaveDistinctTexturesBeforeInstallation() throws IOException {
        var sprites = new HashSet<String>();
        for (var upgrade : BackpackUpgradeType.values()) {
            String name = "upgrade_" + upgrade.name().toLowerCase(Locale.ROOT);
            assertTrue(sprites.add(sprite(name, "layer0", name, "item/remnant/")), name);
        }
    }

    private static String sprite(String model, String layer, String name) throws IOException {
        return sprite(model, layer, name, "item/remnant/backpack/");
    }

    private static String sprite(String model, String layer, String name, String folder) throws IOException {
        String path = ASSETS + "models/item/remnant/" + model + ".json";
        String texture = folder + name;
        try (var input = BackpackIconTest.class.getResourceAsStream(path)) {
            assertNotNull(input, path);
            var json = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals("totem:" + texture, json.getAsJsonObject("textures").get(layer).getAsString(), model);
        }
        try (var input = BackpackIconTest.class.getResourceAsStream(ASSETS + "textures/" + texture + ".png")) {
            assertNotNull(input, texture);
            var image = ImageIO.read(input);
            assertEquals(16, image.getWidth(), texture);
            assertEquals(16, image.getHeight(), texture);
            return Arrays.toString(image.getRGB(0, 0, 16, 16, null, 0, 16));
        }
    }
}
