package dev.pedrocmpg.synapse.machine.generator;

import com.mojang.serialization.MapCodec;

import dev.pedrocmpg.synapse.machine.base.MachineBlock;
import dev.pedrocmpg.synapse.machine.base.MachineBlockEntity;
import dev.pedrocmpg.synapse.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class BasicGeneratorBlock extends MachineBlock {
    public static final MapCodec<BasicGeneratorBlock> CODEC = simpleCodec(BasicGeneratorBlock::new);

    public BasicGeneratorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<BasicGeneratorBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<? extends MachineBlockEntity> blockEntityType() {
        return ModBlockEntities.BASIC_GENERATOR.get();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BasicGeneratorBlockEntity(pos, state);
    }
}
