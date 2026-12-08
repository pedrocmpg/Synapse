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

    /** Provisório (até a 2b): um cubo central, do mesmo tamanho da caixa de seleção. */
    private void conduitBundle() {
        ModelFile core = models().withExistingParent("conduit_bundle", "block/block")
                .texture("all", modLoc("block/conduit_bundle"))
                .texture("particle", "#all")
                .element()
                .from(5, 5, 5)
                .to(11, 11, 11)
                .allFaces((direction, face) -> face.texture("#all"))
                .end();
        simpleBlock(ModBlocks.CONDUIT_BUNDLE.get(), core);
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
