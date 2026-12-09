package dev.pedrocmpg.synapse.resonance;

import java.util.List;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.pedrocmpg.synapse.item.WrenchRemovable;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Um segmento de coluna da Resonance Chamber. Não tem block entity: ao entrar ou sair do mundo ele avisa os
 * Cores que poderiam usá-lo, e é o Core que liga e desliga o {@link #ACTIVE}.
 */
public class ResonancePylonBlock extends Block implements WrenchRemovable {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final MapCodec<ResonancePylonBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance
            .group(SynapseTier.CODEC.fieldOf("tier").forGetter(ResonancePylonBlock::tier), propertiesCodec())
            .apply(instance, ResonancePylonBlock::new));
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 16, 13);

    private final SynapseTier tier;

    public ResonancePylonBlock(SynapseTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
    }

    public SynapseTier tier() {
        return tier;
    }

    @Override
    protected MapCodec<ResonancePylonBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) {
            notifyCores(level, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!newState.is(this)) {
            notifyCores(level, pos);
        }
    }

    private static void notifyCores(Level level, BlockPos pylon) {
        for (BlockPos pos : ChamberStructure.possibleCores(pylon)) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof ResonatorCoreBlockEntity core) {
                core.structureChanged();
            }
        }
    }

    @Override
    public List<ItemStack> wrenchItems() {
        return List.of(new ItemStack(this));
    }
}
