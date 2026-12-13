package dev.pedrocmpg.synapse.conduit.bundle;

import dev.pedrocmpg.synapse.conduit.gui.ConduitFaceMenu;

import java.util.List;
import java.util.Optional;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Bloco que carrega um ou mais conduits. O modelo e a forma seguem o {@link BundleLayout}. */
public class ConduitBundleBlock extends BaseEntityBlock {
    public static final MapCodec<ConduitBundleBlock> CODEC = simpleCodec(ConduitBundleBlock::new);
    /** Usada enquanto o bundle ainda não tem conteúdo (por exemplo, na hora de colocar). */
    private static final VoxelShape EMPTY_SHAPE = Block.box(6, 6, 6, 10, 10, 10);

    public ConduitBundleBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ConduitBundleBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return level.getBlockEntity(pos) instanceof ConduitBundleBlockEntity bundle && !bundle.conduits().isEmpty()
                ? bundle.layout().shape()
                : EMPTY_SHAPE;
    }

    /** As faces de input só trabalham conforme o sinal de redstone. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos,
            boolean isMoving) {
        if (level.getBlockEntity(pos) instanceof ConduitBundleBlockEntity bundle) {
            bundle.updatePowered();
        }
    }

    /** Mão vazia: abre a configuração da face apontada. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()
                || !(level.getBlockEntity(pos) instanceof ConduitBundleBlockEntity bundle)) {
            return InteractionResult.PASS;
        }
        Optional<BundleLayout.Target> target = bundle.targetAt(hit);
        if (target.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            ConduitFaceMenu.open(serverPlayer, bundle, target.get().conduit(), target.get().side());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * Quebrar devolve os conduits contidos (são baratos e feitos em lote, então não há penalidade); com silk
     * touch, eles levam a configuração das faces.
     */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof ConduitBundleBlockEntity bundle) {
            ItemStack tool = params.getOptionalParameter(LootContextParams.TOOL);
            boolean silkTouch = tool != null && tool.getEnchantmentLevel(params.getLevel().registryAccess()
                    .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH)) > 0;
            // Os Receptors são inventário: caem em qualquer caso, sem levar a configuração.
            List<ItemStack> drops = new java.util.ArrayList<>(bundle.conduitItems(silkTouch));
            bundle.conduits().forEach(conduit -> drops.addAll(bundle.receptorItems(conduit.kind())));
            return drops;
        }
        return List.of();
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        if (level.getBlockEntity(pos) instanceof ConduitBundleBlockEntity bundle) {
            return bundle.conduits().stream().findFirst().map(ItemStack::new).orElse(ItemStack.EMPTY);
        }
        return ItemStack.EMPTY;
    }
}
