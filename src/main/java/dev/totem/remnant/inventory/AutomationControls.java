package dev.totem.remnant.inventory;

import dev.totem.remnant.upgrade.AutomationFilter;
import dev.totem.remnant.upgrade.AutomationFilter.Channel;
import dev.totem.remnant.upgrade.AutomationFilter.Mode;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;

/** Server chooses all filter values. Buttons carry only the action and the index of a ghost slot. */
public final class AutomationControls extends SimpleContainerData {
    public static final int TOGGLE = 0;
    public static final int CYCLE = 1;
    public static final int SET = 2;
    public static final int CLEAR = SET + AutomationFilter.SIZE;
    private static final int ACTIONS = CLEAR + AutomationFilter.SIZE;
    private static final int FIRST_BUTTON = 10;
    // Vanilla menu data synchronizes signed shorts. Split each numeric registry ID in two.
    private static final int STRIDE = 1 + 2 * AutomationFilter.SIZE;
    public static final int DATA_SIZE = STRIDE * Channel.values().length;

    AutomationControls(ItemStack bag) {
        super(DATA_SIZE);
        if (!bag.isEmpty()) for (Channel channel : Channel.values()) sync(bag, channel);
    }

    public static int button(Channel channel, int action) {
        return FIRST_BUTTON + channel.ordinal() * ACTIONS + action;
    }

    private void sync(ItemStack bag, Channel channel) {
        var filter = AutomationFilter.read(bag, channel);
        int offset = STRIDE * channel.ordinal();
        set(offset, filter.mode().ordinal() + (filter.enabled() ? 0 : 4));
        for (Item sample : filter.samples()) {
            int id = Item.getId(sample);
            set(++offset, (short) id);
            set(++offset, (short) (id >>> 16));
        }
    }

    public AutomationFilter filter(Channel channel) {
        int offset = STRIDE * channel.ordinal();
        int flags = get(offset);
        var samples = new ArrayList<Item>(AutomationFilter.SIZE);
        for (int i = 0; i < AutomationFilter.SIZE; i++) {
            int id = (get(++offset) & 65535) | (get(++offset) << 16);
            Item item = Item.byId(id);
            samples.add(item == null ? Items.AIR : item);
        }
        Mode mode = switch (flags & 3) {
            case 1 -> Mode.ALLOW;
            case 2 -> Mode.DENY;
            default -> Mode.DEFAULT;
        };
        return new AutomationFilter((flags & 4) == 0, mode, samples);
    }

    boolean change(BackpackMenu menu, int button) {
        if (button < FIRST_BUTTON || button >= FIRST_BUTTON + Channel.values().length * ACTIONS) return false;
        Channel channel = Channel.values()[(button - FIRST_BUTTON) / ACTIONS];
        if (!menu.hasUpgrade(channel.module)) return false;
        int action = (button - FIRST_BUTTON) % ACTIONS;
        ItemStack bag = menu.trackedBackpack();
        var current = AutomationFilter.read(bag, channel);
        var samples = new ArrayList<>(current.samples());
        Mode mode = current.mode();
        if (action == CYCLE) mode = Mode.values()[(mode.ordinal() + 1) % Mode.values().length];
        if (action >= CLEAR) samples.set(action - CLEAR, Items.AIR);
        else if (action >= SET) {
            if (menu.getCarried().isEmpty()) return false;
            samples.set(action - SET, menu.getCarried().getItem());
        }
        new AutomationFilter(current.enabled() != (action == TOGGLE), mode, samples).write(bag, channel);
        sync(bag, channel);
        return true;
    }
}
