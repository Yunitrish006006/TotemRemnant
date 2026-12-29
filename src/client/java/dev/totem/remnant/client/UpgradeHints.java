package dev.totem.remnant.client;

import dev.totem.remnant.client.screen.BackpackScreen;
import dev.totem.remnant.item.TieredBackpackItem.BackpackTier;
import dev.totem.remnant.upgrade.BackpackUpgradeItem;
import dev.totem.remnant.upgrade.BackpackUpgradeType;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Explain rejected upgrades before the player tries to install them. */
final class UpgradeHints {
    private UpgradeHints() {}

    static void register() {
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            if (!(stack.getItem() instanceof BackpackUpgradeItem incoming)
                    || !(Minecraft.getInstance().gui.screen() instanceof BackpackScreen screen)) return;
            var menu = screen.getMenu();
            if (menu.isDeathBackpack()) return;
            if (incoming.type() == BackpackUpgradeType.FIRE_PROTECTION
                    && menu.upgradeSlotCount() == BackpackTier.NETHERITE.upgradeSlots()) {
                lines.add(Component.translatable("tooltip.totem.backpack.fireproof").withStyle(ChatFormatting.GOLD));
                return;
            }
            for (int i = 0; i < menu.upgradeSlotCount(); i++) {
                var installed = menu.getSlot(menu.upgradeSlotStart() + i).getItem();
                if (stack != installed && installed.getItem() instanceof BackpackUpgradeItem existing
                        && incoming.type().overlaps(existing.type())) {
                    lines.add(Component.translatable("tooltip.totem.backpack.overlap",
                            installed.getHoverName()).withStyle(ChatFormatting.GOLD));
                    return;
                }
            }
        });
    }
}
