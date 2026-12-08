package dev.pedrocmpg.synapse.machine.generator;

import com.mojang.serialization.MapCodec;

import dev.pedrocmpg.synapse.machine.base.MachineBlock;
import dev.pedrocmpg.synapse.machine.base.MachineBlockEntity;
import dev.pedrocmpg.synapse.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class SimpleGeneratorBlock extends MachineBlock {
    public static final MapCodec<SimpleGeneratorBlock> CODEC = simpleCodec(SimpleGeneratorBlock::new);

    public SimpleGeneratorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<SimpleGeneratorBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockEntityType<? extends MachineBlockEntity> blockEntityType() {
        return ModBlockEntities.SIMPLE_GENERATOR.get();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SimpleGeneratorBlockEntity(pos, state);
    }
}
