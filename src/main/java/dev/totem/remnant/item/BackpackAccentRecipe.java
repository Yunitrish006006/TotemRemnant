package dev.totem.remnant.item;

import com.mojang.serialization.MapCodec;
import dev.totem.remnant.registry.RemnantDataComponents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import java.util.ArrayList;

/** String selects the front pocket. With no dye, remove its override and follow the body again. */
public final class BackpackAccentRecipe extends CustomRecipe {
    private static final BackpackAccentRecipe INSTANCE = new BackpackAccentRecipe();
    private static final RecipeSerializer<BackpackAccentRecipe> SERIALIZER =
            new RecipeSerializer<>(MapCodec.unit(INSTANCE), StreamCodec.unit(INSTANCE));

    public static void register() {
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, Identifier.fromNamespaceAndPath("totem", "remnant_accent"),
                SERIALIZER);
    }

    @Override public RecipeSerializer<BackpackAccentRecipe> getSerializer() { return SERIALIZER; }

    @Override public boolean matches(CraftingInput input, Level level) {
        return !assemble(input).isEmpty();
    }

    @Override public ItemStack assemble(CraftingInput input) {
        ItemStack bag = ItemStack.EMPTY;
        boolean thread = false;
        var dyes = new ArrayList<DyeColor>();
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) continue;
            if (stack.getItem() instanceof TieredBackpackItem && bag.isEmpty()) bag = stack;
            else if (stack.is(Items.STRING) && !thread) thread = true;
            else {
                DyeColor dye = dye(stack);
                if (dye == null) return ItemStack.EMPTY;
                dyes.add(dye);
            }
        }
        if (bag.isEmpty() || !thread || dyes.isEmpty() && !bag.has(RemnantDataComponents.ACCENT)) return ItemStack.EMPTY;
        ItemStack result = bag.copyWithCount(1);
        if (dyes.isEmpty()) result.remove(RemnantDataComponents.ACCENT);
        else result.set(RemnantDataComponents.ACCENT, DyedItemColor.applyDyes(bag.get(RemnantDataComponents.ACCENT), dyes));
        return result;
    }

    private static DyeColor dye(ItemStack stack) {
        for (DyeColor color : DyeColor.values()) if (stack.is(Items.DYE.pick(color))) return color;
        return null;
    }
}
