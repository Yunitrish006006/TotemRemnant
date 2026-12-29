package dev.totem.remnant.mixin;

import dev.totem.remnant.inventory.BackGear;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Extend vanilla's creative packet range only for validated gear. Sidebar slots remain inaccessible. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class CreativeGearMixin {
    @Shadow public ServerPlayer player;

    @ModifyConstant(method = "handleSetCreativeModeSlot", constant = @Constant(intValue = 45))
    private int remnant$gearLimit(int original, ServerboundSetCreativeModeSlotPacket packet) {
        int index = packet.slotNum();
        if (index == net.minecraft.world.inventory.InventoryMenu.ARMOR_SLOT_START + 1
                && BackGear.destination(packet.itemStack()) != null) return index - 1;
        if (index >= player.inventoryMenu.slots.size() || (index != BackGear.PACK_SLOT && index != BackGear.WINGS_SLOT)) return original;
        var slot = player.inventoryMenu.getSlot(index);
        return slot instanceof BackGear.GearSlot && (packet.itemStack().isEmpty() || slot.mayPlace(packet.itemStack()))
                ? index : original;
    }
}
