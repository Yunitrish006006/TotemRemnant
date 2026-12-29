package dev.totem.remnant.block;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BackpackBlock extends BaseEntityBlock {
    public static final Identifier ID = Identifier.fromNamespaceAndPath("totem", "remnant/placed_backpack");
    private static final VoxelShape X = Block.box(2, 0, 0, 14, 15, 16);
    private static final VoxelShape Z = Block.box(0, 0, 2, 16, 15, 14);

    public static final BackpackBlock BLOCK = Registry.register(BuiltInRegistries.BLOCK, ID, new BackpackBlock());
    public static final BlockEntityType<PlacedBackpack> TYPE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            ID, FabricBlockEntityTypeBuilder.create(PlacedBackpack::new, BLOCK).build());

    public static void register() {}

    private BackpackBlock() {
        super(Properties.of().setId(ResourceKey.create(Registries.BLOCK, ID)).noLootTable().noOcclusion()
                .strength(0.8f, 6f).sound(BlockSoundSets.WOOL).pushReaction(PushReaction.IMMOVEABLE));
    }

    @Override public PlacedBackpack newBlockEntity(BlockPos pos, BlockState state) {
        return new PlacedBackpack(pos, state);
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis() == Direction.Axis.X ? X : Z;
    }

    public static InteractionResult place(UseOnContext use) {
        var player = use.getPlayer();
        if (player == null || !player.isSecondaryUseActive()) return InteractionResult.PASS;
        var placement = new BlockPlaceContext(use);
        var pos = placement.getClickedPos();
        var level = use.getLevel();
        var held = use.getItemInHand();
        var state = BLOCK.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,
                player.getDirection().getOpposite());
        if (player.getItemInHand(use.getHand()) != held || !player.mayBuild() || player.isSpectator() || held.getCount() != 1
                || !level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || !level.mayInteract(player, pos) || !player.mayUseItemAt(pos, placement.getClickedFace(), held)
                || !placement.canPlace() || level.getBlockEntity(pos) != null || !level.getFluidState(pos).isEmpty()
                || !level.isUnobstructed(state, pos, CollisionContext.of(player))) return InteractionResult.FAIL;
        if (!level.isClientSide()) {
            if (!level.setBlock(pos, state, Block.UPDATE_ALL)
                    || !(level.getBlockEntity(pos) instanceof PlacedBackpack placed)) return InteractionResult.FAIL;
            // Creative restores the count on the original stack after useOn. Transfer ownership instead.
            player.setItemInHand(use.getHand(), net.minecraft.world.item.ItemStack.EMPTY);
            placed.install(held);
            level.playSound(null, pos, SoundEvents.BUNDLE_INSERT, SoundSource.BLOCKS, 1, 1);
        }
        return InteractionResult.SUCCESS;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                         Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof PlacedBackpack placed
                && !placed.interact(server, player.isSecondaryUseActive())) return InteractionResult.FAIL;
        return InteractionResult.SUCCESS;
    }
}
