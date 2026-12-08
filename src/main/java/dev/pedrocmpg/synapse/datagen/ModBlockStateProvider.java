package dev.pedrocmpg.synapse.datagen;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.machine.base.MachineBlock;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import net.minecraft.data.PackOutput;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public class ModBlockStateProvider extends BlockStateProvider {
    public ModBlockStateProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, Synapse.MODID, existingFileHelper);
    }

    @Override
    protected void registerStatesAndModels() {
        machine(ModBlocks.SIMPLE_GENERATOR.get(), "simple_generator");
        conduitBundle();
    }

    /** O modelo real é montado em código (ConduitBundleModel); este só fornece as partículas. */
    private void conduitBundle() {
        simpleBlock(ModBlocks.CONDUIT_BUNDLE.get(),
                models().getBuilder("conduit_bundle").texture("particle", modLoc("block/conduit_casing")));
    }

    /** Máquina com frente, lados e topo; a frente muda quando LIT e o bloco gira com FACING. */
    private void machine(Block block, String name) {
        ModelFile off = models().orientable(name,
                modLoc("block/" + name + "_side"), modLoc("block/" + name + "_front"), modLoc("block/" + name + "_top"));
        ModelFile on = models().orientable(name + "_on",
                modLoc("block/" + name + "_side"), modLoc("block/" + name + "_front_on"), modLoc("block/" + name + "_top"));

        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(MachineBlock.LIT) ? on : off)
                .rotationY(((int) state.getValue(MachineBlock.FACING).toYRot() + 180) % 360)
                .build());
    }
}
