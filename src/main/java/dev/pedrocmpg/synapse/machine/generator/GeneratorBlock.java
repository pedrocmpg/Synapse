package dev.pedrocmpg.synapse.machine.generator;

import java.util.EnumSet;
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

/** Bloco de um gerador com tier. O comportamento fica no block entity de cada {@link GeneratorType}. */
public class GeneratorBlock extends MachineBlock {
    public static final MapCodec<GeneratorBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance
            .group(GeneratorType.CODEC.fieldOf("generator").forGetter(GeneratorBlock::generatorType),
                    SynapseTier.CODEC.fieldOf("tier").forGetter(GeneratorBlock::tier), propertiesCodec())
            .apply(instance, GeneratorBlock::new));

    private final GeneratorType generatorType;
    private final SynapseTier tier;

    public GeneratorBlock(GeneratorType generatorType, SynapseTier tier, Properties properties) {
        super(properties);
        this.generatorType = generatorType;
        this.tier = tier;
    }

    public GeneratorType generatorType() {
        return generatorType;
    }

    public SynapseTier tier() {
        return tier;
    }

    @Override
    public int augmentSlots() {
        return augmentSlots(tier);
    }

    /** No Epiphanic o buffer já é ilimitado. */
    @Override
    public Set<Augment> supportedAugments() {
        EnumSet<Augment> supported = switch (generatorType) {
            case SCULK_TRANSDUCER -> EnumSet.of(Augment.ECHO_AMPLIFIER);
            case NERVE_SIPHON -> EnumSet.of(Augment.PAINLESS, Augment.FRENZY);
            case ENGRAM_BURNER -> EnumSet.of(Augment.MEMORY_COMPRESSION);
        };
        if (tier != SynapseTier.EPIPHANIC) {
            supported.add(Augment.CAPACITY);
        }
        return supported;
    }

    @Override
    protected MapCodec<GeneratorBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<? extends MachineBlockEntity> blockEntityType() {
        return switch (generatorType) {
            case SCULK_TRANSDUCER -> ModBlockEntities.SCULK_TRANSDUCER.get();
            case NERVE_SIPHON -> ModBlockEntities.NERVE_SIPHON.get();
            case ENGRAM_BURNER -> ModBlockEntities.ENGRAM_BURNER.get();
        };
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return blockEntityType().create(pos, state);
    }
}
