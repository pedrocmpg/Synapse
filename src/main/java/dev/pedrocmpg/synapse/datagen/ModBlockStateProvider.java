package dev.pedrocmpg.synapse.datagen;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.machine.base.MachineBlock;
import dev.pedrocmpg.synapse.material.SynapseAlloy;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.resonance.ResonancePylonBlock;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import dev.pedrocmpg.synapse.worldgen.SynapseOre;
import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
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
        resonatorCore();
        ModBlocks.GENERATORS.forEach((type, byTier) ->
                byTier.forEach((tier, block) -> tieredMachine(type.blockId(tier), type.id(), tier, block.get())));
        ModBlocks.PROCESSING.forEach((machine, byTier) -> byTier.forEach((tier, block) ->
                tieredMachine(machine.blockId(tier), machine.id(), tier, block.get())));
        ModBlocks.PYLONS.forEach((tier, pylon) -> pylon(tier, pylon.get()));
        ModBlocks.ALLOY_BLOCKS.forEach((alloy, block) -> simpleBlock(block.get(), alloyBlock(alloy)));
        for (SynapseOre ore : SynapseOre.values()) {
            simpleBlock(ModBlocks.ORES.get(ore).get(), glowing(ore.oreId(), ore.tier(),
                    mcLoc("block/" + ore.host().sideTexture()), mcLoc("block/" + ore.host().endTexture()),
                    modLoc("block/ore_dots")));
            simpleBlock(ModBlocks.RAW_BLOCKS.get(ore).get(), glowing(ore.rawBlockId(), ore.tier(),
                    modLoc("block/raw_block_base"), modLoc("block/raw_block_base"), modLoc("block/raw_block_glow")));
        }
    }

    /** Uma textura só, em tons de cinza, pintada com a cor da liga. */
    private ModelFile alloyBlock(SynapseAlloy alloy) {
        return models().withExistingParent(alloy.blockId(), mcLoc("block/block"))
                .texture("all", modLoc("block/alloy_block"))
                .texture("particle", "#all")
                .element().from(0, 0, 0).to(16, 16, 16)
                .allFaces((direction, face) -> face.cullface(direction).texture("#all"))
                .color(alloy.argb())
                .end();
    }

    private void resonatorCore() {
        ModelFile idle = core("resonator_core", 0xFF7C8494, 5);
        ModelFile lit = core("resonator_core_on", 0xFFFFFFFF, 15);
        getVariantBuilder(ModBlocks.RESONATOR_CORE.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(MachineBlock.LIT) ? lit : idle)
                .build());
        itemModels().withExistingParent("resonator_core", modLoc("block/resonator_core"));
    }

    private ModelFile core(String name, int color, int light) {
        return layered(name, modLoc("block/raw_block_base"), modLoc("block/raw_block_base"),
                modLoc("block/resonator_core_glow"), color, light);
    }

    private void tieredMachine(String name, String machine, SynapseTier tier, Block block) {
        ResourceLocation base = modLoc("block/raw_block_base");
        ResourceLocation glow = modLoc("block/" + machine + "_glow");
        ModelFile idle = layered(name, base, base, glow, dim(tier), 5);
        ModelFile working = layered(name + "_on", base, base, glow, tier.argb(), 15);
        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(MachineBlock.LIT) ? working : idle)
                .build());
        itemModels().withExistingParent(name, modLoc("block/" + name));
    }

    /** A cor do tier mais escura, para o neon de uma máquina parada. */
    private static int dim(SynapseTier tier) {
        return 0xFF000000 | (tier.color() >> 1 & 0x7F7F7F);
    }

    private void pylon(SynapseTier tier, ResonancePylonBlock block) {
        String name = tier.getSerializedName() + "_resonance_pylon";
        // Parado: o mesmo neon, mais escuro e com pouca luz própria.
        ModelFile idle = pylonModel(name, dim(tier), 6);
        ModelFile active = pylonModel(name + "_active", tier.argb(), 15);
        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(ResonancePylonBlock.ACTIVE) ? active : idle)
                .build());
        itemModels().withExistingParent(name, modLoc("block/" + name));
    }

    /** Haste com um anel em cada ponta e uma faixa neon em cada lado; empilhados, formam a coluna. */
    private ModelFile pylonModel(String name, int color, int light) {
        BlockModelBuilder model = models().withExistingParent(name, mcLoc("block/block"))
                .texture("casing", modLoc("block/conduit_casing"))
                .texture("neon", modLoc("block/conduit_neon"))
                .texture("particle", "#casing");
        casing(model, 4, 0, 4, 12, 16, 12);
        casing(model, 3, 0, 3, 13, 2, 13);
        casing(model, 3, 14, 3, 13, 16, 13);
        neon(model, 7, 2, 3.8F, 9, 14, 12.2F, color, light);
        neon(model, 3.8F, 2, 7, 12.2F, 14, 9, color, light);
        return model;
    }

    private static void casing(BlockModelBuilder model, float x1, float y1, float z1, float x2, float y2, float z2) {
        model.element().from(x1, y1, z1).to(x2, y2, z2)
                .allFaces((direction, face) -> face.texture("#casing"))
                .end();
    }

    private static void neon(BlockModelBuilder model, float x1, float y1, float z1, float x2, float y2, float z2,
            int color, int light) {
        model.element().from(x1, y1, z1).to(x2, y2, z2)
                .allFaces((direction, face) -> face.texture("#neon"))
                .color(color)
                .emissivity(light, light)
                .ao(false)
                .end();
    }

    /** Um cubo com uma segunda camada emissiva, na cor do tier, por cima. */
    private ModelFile glowing(String name, SynapseTier tier, ResourceLocation side, ResourceLocation end,
            ResourceLocation glow) {
        return layered(name, side, end, glow, tier.argb(), 15);
    }

    private ModelFile layered(String name, ResourceLocation side, ResourceLocation end, ResourceLocation glow,
            int color, int light) {
        return models().withExistingParent(name, mcLoc("block/block"))
                .renderType("cutout")
                .texture("side", side)
                .texture("end", end)
                .texture("glow", glow)
                .texture("particle", "#side")
                .element().from(0, 0, 0).to(16, 16, 16)
                .allFaces((direction, face) -> face.cullface(direction)
                        .texture(direction.getAxis() == Direction.Axis.Y ? "#end" : "#side"))
                .end()
                .element().from(0, 0, 0).to(16, 16, 16)
                .allFaces((direction, face) -> face.cullface(direction).texture("#glow"))
                .color(color)
                .emissivity(light, light)
                .ao(false)
                .end();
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
