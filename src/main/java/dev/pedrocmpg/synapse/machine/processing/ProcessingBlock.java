package dev.pedrocmpg.synapse.machine.processing;

import java.util.Set;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.pedrocmpg.synapse.augment.Augment;
import dev.pedrocmpg.synapse.machine.base.MachineBlock;
import dev.pedrocmpg.synapse.machine.base.MachineBlockEntity;
import dev.pedrocmpg.synapse.registry.ModBlockEntities;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Bloco de uma máquina de processamento de um tier. */
public class ProcessingBlock extends MachineBlock {
    public static final MapCodec<ProcessingBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance
            .group(ProcessingMachine.CODEC.fieldOf("machine").forGetter(ProcessingBlock::machine),
                    SynapseTier.CODEC.fieldOf("tier").forGetter(ProcessingBlock::tier), propertiesCodec())
            .apply(instance, ProcessingBlock::new));

    private final ProcessingMachine machine;
    private final SynapseTier tier;

    public ProcessingBlock(ProcessingMachine machine, SynapseTier tier, Properties properties) {
        super(properties);
        this.machine = machine;
        this.tier = tier;
    }

    public ProcessingMachine machine() {
        return machine;
    }

    public SynapseTier tier() {
        return tier;
    }

    @Override
    public int augmentSlots() {
        return augmentSlots(tier);
    }

    /** O Epiphanic já é grátis e instantâneo: só poupar ingredientes muda alguma coisa. */
    @Override
    public Set<Augment> supportedAugments() {
        return tier == SynapseTier.EPIPHANIC ? Set.of(Augment.REUPTAKE) : Set.of(Augment.SPEED, Augment.EFFICIENCY,
                Augment.CAPACITY, Augment.REUPTAKE, Augment.HYPEREXCITATION);
    }

    @Override
    protected MapCodec<ProcessingBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<? extends MachineBlockEntity> blockEntityType() {
        return ModBlockEntities.PROCESSING.get();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ProcessingBlockEntity(pos, state);
    }
}
