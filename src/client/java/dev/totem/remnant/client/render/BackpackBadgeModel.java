package dev.totem.remnant.client.render;

import dev.totem.remnant.item.TieredBackpackItem;
import dev.totem.remnant.upgrade.BackpackUpgradeData;
import dev.totem.remnant.upgrade.BackpackUpgradeItem;
import dev.totem.remnant.upgrade.BackpackUpgradeType;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperUnbakedItemModel;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Keeps the ordinary dyed model and adds untinted pins for installed modules. */
public final class BackpackBadgeModel extends WrapperUnbakedItemModel {
    private final EnumMap<BackpackUpgradeType, ItemModel.Unbaked> badges = new EnumMap<>(BackpackUpgradeType.class);

    private BackpackBadgeModel(ItemModel.Unbaked base) {
        super(base);
        for (BackpackUpgradeType type : BackpackUpgradeType.values()) {
            Identifier id = Identifier.fromNamespaceAndPath("totem",
                    "item/remnant/backpack/badge_" + type.name().toLowerCase(Locale.ROOT));
            badges.put(type, new CuboidItemModelWrapper.Unbaked(id, Optional.empty(), List.of()));
        }
    }

    public static void register() {
        ModelLoadingPlugin.register(plugin -> plugin.modifyItemModelOnLoad().register((item, context) -> {
            if (!(BuiltInRegistries.ITEM.getValue(context.itemId()) instanceof TieredBackpackItem)) {
                return item;
            }
            return new ClientItem(new BackpackBadgeModel(item.model()), item.properties(), item.registrySwapper());
        }));
    }

    @Override
    public void resolveDependencies(ResolvableModel.Resolver resolver) {
        super.resolveDependencies(resolver);
        badges.values().forEach(badge -> badge.resolveDependencies(resolver));
    }

    // Offsets in texels from the single pin. Keep rows centered when only one pin is present.
    private record Position(int x, int y) {}
    private static final List<List<Position>> ROWS = List.of(
            List.of(),
            List.of(new Position(0, 0)),
            List.of(new Position(-3, 0), new Position(4, 0)),
            List.of(new Position(-3, 3), new Position(4, 3), new Position(0, -2)),
            List.of(new Position(-3, 3), new Position(4, 3), new Position(-3, -2), new Position(4, -2))
    );

    @Override
    public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transform) {
        ItemModel base = super.bake(context, transform);
        var layouts = ROWS.stream().map(row -> row.stream().map(position -> {
            // Extend slightly beyond both faces of the generated item to avoid coplanar quads.
            Matrix4f local = new Matrix4f(transform)
                    .translate(position.x() / 16f, position.y() / 16f, 0).scale(1, 1, 1.25f);
            var models = new EnumMap<BackpackUpgradeType, ItemModel>(BackpackUpgradeType.class);
            badges.forEach((type, badge) -> models.put(type, badge.bake(context, local)));
            return models;
        }).toList()).toList();

        return (state, stack, resolver, display, level, owner, seed) -> {
            base.update(state, stack, resolver, display, level, owner, seed);
            if (!(stack.getItem() instanceof TieredBackpackItem backpack) || !stack.has(DataComponents.CUSTOM_DATA)) {
                return;
            }
            List<ItemStack> slots = BackpackUpgradeData.read(stack, backpack.tier().upgradeSlots());
            int count = 0;
            for (ItemStack slot : slots) {
                if (!slot.isEmpty()) count++;
            }
            state.ensureCapacity(count);
            int index = 0;
            for (ItemStack slot : slots) {
                if (slot.getItem() instanceof BackpackUpgradeItem module) {
                    ItemModel badge = layouts.get(count).get(index++).get(module.type());
                    badge.update(state, stack, resolver, display, level, owner, seed);
                }
            }
        };
    }
}
