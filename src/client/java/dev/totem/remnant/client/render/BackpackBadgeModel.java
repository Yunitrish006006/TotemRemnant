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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Keeps the ordinary dyed model and adds untinted pins for installed modules. */
public final class BackpackBadgeModel extends WrapperUnbakedItemModel {
    private final List<ItemModel.Unbaked> badges = new ArrayList<>();
    private static final BackpackUpgradeType[] TYPES = BackpackUpgradeType.values();

    private BackpackBadgeModel(ItemModel.Unbaked base) {
        super(base);
        for (BackpackUpgradeType type : TYPES) {
            Identifier id = Identifier.fromNamespaceAndPath("totem",
                    "item/remnant/backpack/badge_" + type.name().toLowerCase(Locale.ROOT));
            badges.add(new CuboidItemModelWrapper.Unbaked(id, Optional.empty(), List.of()));
        }
        for (int count = 2; count <= 4; count++) {
            Identifier id = Identifier.fromNamespaceAndPath("totem", "item/remnant/backpack/capacity_" + count);
            badges.add(new CuboidItemModelWrapper.Unbaked(id, Optional.empty(), List.of()));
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
        badges.forEach(badge -> badge.resolveDependencies(resolver));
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
            return badges.stream().map(badge -> badge.bake(context, local)).toList();
        }).toList()).toList();

        return (state, stack, resolver, display, level, owner, seed) -> {
            base.update(state, stack, resolver, display, level, owner, seed);
            if (display != net.minecraft.world.item.ItemDisplayContext.GUI
                    || !(stack.getItem() instanceof TieredBackpackItem backpack) || !stack.has(DataComponents.CUSTOM_DATA)) {
                return;
            }
            List<ItemStack> slots = BackpackUpgradeData.read(stack, backpack.tier().upgradeSlots());
            int capacity = 0;
            int count = 0;
            for (ItemStack slot : slots) {
                if (!(slot.getItem() instanceof BackpackUpgradeItem module)) continue;
                if (module.type() != BackpackUpgradeType.CAPACITY || ++capacity == 1) count++;
            }
            state.ensureCapacity(count);
            int index = 0;
            for (ItemStack slot : slots) {
                if (!(slot.getItem() instanceof BackpackUpgradeItem module)) continue;
                int badgeIndex = module.type().ordinal();
                if (module.type() == BackpackUpgradeType.CAPACITY) {
                    if (capacity == 0) continue;
                    if (capacity > 1) badgeIndex = TYPES.length + capacity - 2;
                    capacity = 0;
                }
                layouts.get(count).get(index++).get(badgeIndex).update(state, stack, resolver, display, level, owner, seed);
            }
        };
    }
}
