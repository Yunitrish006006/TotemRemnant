package dev.totem.remnant.client.render;

import com.mojang.serialization.MapCodec;
import dev.totem.remnant.registry.RemnantDataComponents;
import net.minecraft.client.color.item.Dye;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public final class BackpackAccentTint implements ItemTintSource {
    private static final MapCodec<BackpackAccentTint> CODEC = MapCodec.unit(new BackpackAccentTint());
    private static final Dye BODY = new Dye(-2913711);

    public static void register() {
        Registry.register(BuiltInClientRegistries.ITEM_TINT_SOURCE_TYPE,
                Identifier.fromNamespaceAndPath("totem", "remnant_accent"), CODEC);
    }

    @Override public int calculate(ItemStack bag, ClientLevel level, LivingEntity owner) {
        var accent = bag.get(RemnantDataComponents.ACCENT);
        return accent == null ? BODY.calculate(bag, level, owner) : accent.rgb() | 0xff000000;
    }

    @Override public MapCodec<BackpackAccentTint> type() { return CODEC; }
}
