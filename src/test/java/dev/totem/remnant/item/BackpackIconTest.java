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
