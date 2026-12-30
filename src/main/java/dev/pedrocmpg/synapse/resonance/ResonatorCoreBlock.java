package dev.pedrocmpg.synapse.resonance;

import java.util.Set;

import com.mojang.serialization.MapCodec;

import dev.pedrocmpg.synapse.augment.Augment;
import dev.pedrocmpg.synapse.machine.base.MachineBlock;
import dev.pedrocmpg.synapse.machine.base.MachineBlockEntity;
import dev.pedrocmpg.synapse.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class ResonatorCoreBlock extends MachineBlock {
    public static final MapCodec<ResonatorCoreBlock> CODEC = simpleCodec(ResonatorCoreBlock::new);

    public ResonatorCoreBlock(Properties properties) {
        super(properties);
    }

    /** O Core não tem tier: quantos destes slots valem depende do tier da câmara. */
    @Override
    public int augmentSlots() {
        return Augment.MAX_SLOTS;
    }

    @Override
    public Set<Augment> supportedAugments() {
        return Set.of(Augment.CAPACITY, Augment.COHERENCE);
    }

    @Override
    protected MapCodec<ResonatorCoreBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<? extends MachineBlockEntity> blockEntityType() {
        return ModBlockEntities.RESONATOR_CORE.get();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ResonatorCoreBlockEntity(pos, state);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!newState.is(this)) {
            ResonatorCoreBlockEntity.setPylonsActive(level, pos, false);
        }
    }
}
