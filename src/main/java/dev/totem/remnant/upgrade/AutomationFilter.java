package dev.totem.remnant.upgrade;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

import java.util.ArrayList;
import java.util.List;

/** One backpack's rules for one automation. Ghost entries store item IDs only. */
public record AutomationFilter(boolean enabled, Mode mode, List<Item> samples) {
    public enum Mode { DEFAULT, ALLOW, DENY }
    public enum Channel {
        PICKUP("pickup", BackpackUpgradeType.MATCHING_PICKUP),
        COMPACTION("compaction", BackpackUpgradeType.COMPACTION),
        REFILL("refill", BackpackUpgradeType.REFILL),
        FEEDING("feeding", BackpackUpgradeType.FEEDING);

        private final String key;
        public final BackpackUpgradeType module;
        Channel(String key, BackpackUpgradeType module) {
            this.key = "totem_remnant_filter_" + key;
            this.module = module;
        }
    }

    public static final int SIZE = 5;

    public AutomationFilter {
        samples = List.copyOf(samples);
        if (samples.size() != SIZE) throw new IllegalArgumentException("Expected five filter samples");
    }

    public boolean allows(Item input) {
        return enabled && switch (mode) {
            case DEFAULT -> true;
            case ALLOW -> samples.contains(input);
            case DENY -> !samples.contains(input);
        };
    }

    public static AutomationFilter read(ItemStack bag, Channel channel) {
        CompoundTag tag = bag.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag().getCompoundOrEmpty(channel.key);
        ListTag ids = tag.getListOrEmpty("items");
        var samples = new ArrayList<Item>(SIZE);
        for (int i = 0; i < SIZE; i++) {
            Identifier id = Identifier.tryParse(ids.getStringOr(i, ""));
            Item item = id == null ? null : BuiltInRegistries.ITEM.getValue(id);
            samples.add(item == null ? Items.AIR : item);
        }
        Mode mode = switch (tag.getStringOr("mode", "")) {
            case "allow" -> Mode.ALLOW;
            case "deny" -> Mode.DENY;
            default -> Mode.DEFAULT;
        };
        return new AutomationFilter(tag.getBooleanOr("enabled", true), mode, samples);
    }

    public void write(ItemStack bag, Channel channel) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("enabled", enabled);
        tag.putString("mode", mode.name().toLowerCase(java.util.Locale.ROOT));
        ListTag ids = new ListTag();
        for (Item sample : samples) ids.add(StringTag.valueOf(BuiltInRegistries.ITEM.getKey(sample).toString()));
        tag.put("items", ids);
        CustomData.update(DataComponents.CUSTOM_DATA, bag, root -> root.put(channel.key, tag));
    }
}
