package dev.totem.remnant.block;

import dev.totem.remnant.inventory.BackpackMenu;
import dev.totem.remnant.inventory.BackpackUpgradeInventory;
import dev.totem.remnant.inventory.DeathBackpackInventory;
import dev.totem.remnant.item.TieredBackpackItem;
import dev.totem.remnant.registry.BackpackMenuRegistration;
import dev.totem.remnant.registry.RemnantDataComponents;
import dev.totem.remnant.upgrade.BackpackCapacity;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** The stack is the sole persistent inventory. Only one live menu may cache its contents. */
public final class PlacedBackpack extends BlockEntity {
    private ItemStack bag = ItemStack.EMPTY;
    private Session session;

    public PlacedBackpack(BlockPos pos, BlockState state) {
        super(BackpackBlock.TYPE, pos, state);
    }

    public ItemStack stack() { return bag; }

    void install(ItemStack stack) {
        bag = stack;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!bag.isEmpty()) output.store("pack", ItemStack.CODEC, bag);
    }

    @Override protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        bag = input.read("pack", ItemStack.CODEC)
                .filter(item -> item.getItem() instanceof TieredBackpackItem && item.getCount() == 1)
                .orElse(ItemStack.EMPTY);
        session = null;
    }

    @Override public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        if (!bag.isEmpty()) {
            var model = new ItemStack(bag.getItem());
            model.copyFrom(DataComponents.DYED_COLOR, bag);
            model.copyFrom(RemnantDataComponents.ACCENT, bag);
            out.store("pack", ItemStack.CODEC, model);
        }
        return out.buildResult();
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private boolean accessible(Player player) {
        return !bag.isEmpty() && !isRemoved() && player.isAlive() && !player.isSpectator()
                && level == player.level() && Container.stillValidBlockEntity(this, player)
                && level.mayInteract(player, worldPosition);
    }

    /** Each opening owns its own lease, including when the same player reopens the same stack. */
    public final class Session {
        private final ServerPlayer viewer;
        private final ItemStack original = bag;

        private Session(ServerPlayer player) { viewer = player; }
        public ItemStack stack() { return original; }
        public boolean valid(Player player) {
            return session == this && player == viewer && original == bag && accessible(player)
                    && viewer.containerMenu instanceof BackpackMenu menu && menu.trackedBackpack() == bag;
        }
        public void markDirty() { if (session == this) setChanged(); }
        public void close() { if (session == this) session = null; }
    }

    public boolean interact(ServerPlayer player, boolean take) {
        if (!accessible(player) || !(bag.getItem() instanceof TieredBackpackItem item)) return false;
        if (session != null && session.valid(session.viewer)) return false;
        session = null;
        if (take) {
            if (!player.mayBuild() || !player.getMainHandItem().isEmpty()) return false;
            var result = bag;
            bag = ItemStack.EMPTY;
            if (!level.removeBlock(worldPosition, false)) {
                bag = result;
                return false;
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, result);
            return true;
        }
        int rows = BackpackCapacity.slots(bag) / 9;
        int sockets = item.tier().upgradeSlots();
        return player.openMenu(new ExtendedMenuProvider<Integer>() {
            @Override public Integer getScreenOpeningData(ServerPlayer player) {
                return BackpackMenuRegistration.openingData(rows, sockets);
            }
            @Override public Component getDisplayName() { return bag.getHoverName(); }
            @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player owner) {
                session = new Session(player);
                return BackpackMenu.serverSide(id, inventory,
                        new DeathBackpackInventory(player, session, rows * 9),
                        new BackpackUpgradeInventory(player, session, sockets), rows);
            }
        }).isPresent();
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        var removed = bag;
        bag = ItemStack.EMPTY;
        session = null;
        if (!removed.isEmpty() && !level.isClientSide()) Block.popResource(level, worldPosition, removed);
    }
}
