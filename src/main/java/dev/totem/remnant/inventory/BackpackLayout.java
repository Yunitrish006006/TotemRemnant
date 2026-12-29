package dev.totem.remnant.inventory;

import dev.totem.remnant.item.TieredBackpackItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

import java.util.List;

/** Slot preferences. Persistent IDs are namespaced, numeric IDs are only used within a session. */
public final class BackpackLayout extends SimpleContainerData {
    private static final String KEY = "totem_remnant_layout";
    public static final int LIMIT = 72;
    public static final int PIN = 100;
    public static final int REMEMBER = PIN + LIMIT;
    public static final int LOCKED = -1;

    private BackpackLayout() { super(LIMIT * 2); }

    public static BackpackLayout read(ItemStack bag) {
        var layout = new BackpackLayout();
        if (!(bag.getItem() instanceof TieredBackpackItem) || !bag.has(DataComponents.CUSTOM_DATA)) return layout;
        var entries = bag.get(DataComponents.CUSTOM_DATA).copyTag().getCompoundOrEmpty(KEY);
        for (int index = 0; index < LIMIT; index++) {
            String value = entries.getStringOr(Integer.toString(index), "");
            if (value.isEmpty()) continue;
            if (value.equals("*")) layout.setRule(index, LOCKED);
            else {
                Identifier id = Identifier.tryParse(value);
                Item item = id == null ? null : BuiltInRegistries.ITEM.getValue(id);
                // Keep unknown items reserved if their mod is temporarily unavailable.
                layout.setRule(index, item == null || item == Items.AIR ? LOCKED : Item.getId(item));
            }
        }
        return layout;
    }

    public int rule(int slot) {
        if (slot < 0 || slot >= LIMIT) return 0;
        return (get(slot * 2) & 0xffff) | (get(slot * 2 + 1) << 16);
    }

    public void setRule(int slot, int rule) {
        set(slot * 2, (short) rule);
        set(slot * 2 + 1, (short) (rule >>> 16));
    }

    public boolean configured(int capacity) {
        for (int i = 0; i < Math.min(capacity, LIMIT); i++) if (rule(i) != 0) return true;
        return false;
    }

    public boolean locked(int slot) { return rule(slot) == LOCKED; }

    public boolean accepts(int slot, ItemStack stack) {
        int rule = rule(slot);
        return rule <= 0 || stack.isEmpty() || rule == Item.getId(stack.getItem());
    }

    public boolean remembers(Item item, int slots) {
        int id = Item.getId(item);
        for (int i = 0; i < Math.min(slots, LIMIT); i++) if (rule(i) == id) return true;
        return false;
    }

    boolean change(BackpackMenu menu, int button) {
        if (button < PIN || button >= REMEMBER + LIMIT) return false;
        boolean remember = button >= REMEMBER;
        int index = button - (remember ? REMEMBER : PIN);
        if (index >= menu.storageSlotCount()) return false;
        ItemStack existing = menu.getSlot(index).getItem();
        ItemStack sample = existing.isEmpty() ? menu.getCarried() : existing;
        if (remember && rule(index) <= 0 && sample.isEmpty()) return false;
        int next = remember ? (rule(index) > 0 ? 0 : Item.getId(sample.getItem())) : (locked(index) ? 0 : LOCKED);
        CustomData.update(DataComponents.CUSTOM_DATA, menu.trackedBackpack(), root -> {
            CompoundTag entries = root.getCompoundOrEmpty(KEY);
            String key = Integer.toString(index);
            if (next == 0) entries.remove(key);
            else entries.putString(key, next == LOCKED ? "*" : BuiltInRegistries.ITEM.getKey(sample.getItem()).toString());
            if (entries.isEmpty()) root.remove(KEY);
            else root.put(KEY, entries);
        });
        setRule(index, next);
        return true;
    }

    /** Prefer remembered stacks and spaces, then ordinary stacks and spaces. Never write locked slots. */
    public boolean insert(List<ItemStack> contents, int capacity, ItemStack incoming) {
        int before = incoming.getCount();
        for (int pass = 0; pass < 4 && !incoming.isEmpty(); pass++) {
            for (int i = 0; i < capacity && !incoming.isEmpty(); i++) {
                int rule = rule(i);
                if (rule == LOCKED || (rule > 0) != (pass < 2) || !accepts(i, incoming)) continue;
                var stored = contents.get(i);
                if (stored.isEmpty() != (pass % 2 == 1)) continue;
                if (!stored.isEmpty() && !ItemStack.isSameItemSameComponents(stored, incoming)) continue;
                int moved = Math.min(incoming.getCount(), incoming.getMaxStackSize() - stored.getCount());
                if (moved <= 0) continue;
                contents.set(i, incoming.copyWithCount(stored.getCount() + moved));
                incoming.shrink(moved);
            }
        }
        return before != incoming.getCount();
    }
}
