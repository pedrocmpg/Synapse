package dev.pedrocmpg.synapse.datagen;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.conduit.ConduitItem;
import dev.pedrocmpg.synapse.registry.ModItems;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import dev.pedrocmpg.synapse.worldgen.SynapseOre;
import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.client.model.generators.ItemModelBuilder;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.loaders.ItemLayerModelBuilder;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.registries.DeferredItem;

public class ModItemModelProvider extends ItemModelProvider {
    public ModItemModelProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, Synapse.MODID, existingFileHelper);
    }

    @Override
    protected void registerModels() {
        withExistingParent("simple_generator", modLoc("block/simple_generator"));
        ModItems.ENERGY_AXONS.values().forEach(this::conduit);
        for (SynapseOre ore : SynapseOre.values()) {
            withExistingParent(ore.oreId(), modLoc("block/" + ore.oreId()));
            withExistingParent(ore.rawBlockId(), modLoc("block/" + ore.rawBlockId()));
            rawMaterial(ore);
            engram(ore.tier());
        }
        String wrench = ModItems.SYNAPTIC_WRENCH.getId().getPath();
        withExistingParent(wrench, mcLoc("item/handheld")).texture("layer0", modLoc("item/" + wrench));
    }

    private void engram(SynapseTier tier) {
        glowingItem(tier.getSerializedName() + "_engram", "engram", tier);
    }

    /** Torrão grafite com os veios emissivos na cor do tier. */
    private void rawMaterial(SynapseOre ore) {
        glowingItem(ore.rawId(), "raw_material", ore.tier());
    }

    /** Item em duas camadas: a base e, por cima, o brilho emissivo na cor do tier. */
    private void glowingItem(String name, String texture, SynapseTier tier) {
        withExistingParent(name, mcLoc("item/generated"))
                .texture("layer0", modLoc("item/" + texture + "_base"))
                .texture("layer1", modLoc("item/" + texture + "_glow"))
                .customLoader(ItemLayerModelBuilder::begin)
                .color(tier.argb(), 1)
                .emissive(15, 15, 1);
    }

    /** Um pedaço reto do conduit: tubo grafite com a linha neon emissiva na cor do tier. */
    private void conduit(DeferredItem<ConduitItem> item) {
        int color = item.get().tier().argb();
        ItemModelBuilder model = withExistingParent(item.getId().getPath(), mcLoc("block/block"))
                .texture("casing", modLoc("block/conduit_casing"))
                .texture("neon", modLoc("block/conduit_neon"))
                .texture("particle", "#casing");
        model.element().from(5, 5, 0).to(11, 11, 16)
                .allFaces((direction, face) -> face.texture("#casing").uvs(6, 6, 10, 10))
                .end();
        neon(model, color, Direction.UP, 7, 11.02F, 0, 9, 11.02F, 16);
        neon(model, color, Direction.DOWN, 7, 4.98F, 0, 9, 4.98F, 16);
        neon(model, color, Direction.EAST, 11.02F, 7, 0, 11.02F, 9, 16);
        neon(model, color, Direction.WEST, 4.98F, 7, 0, 4.98F, 9, 16);
        neon(model, color, Direction.NORTH, 7, 7, -0.02F, 9, 9, -0.02F);
        neon(model, color, Direction.SOUTH, 7, 7, 16.02F, 9, 9, 16.02F);
    }

    private static void neon(ItemModelBuilder model, int color, Direction face, float x1, float y1, float z1,
            float x2, float y2, float z2) {
        model.element().from(x1, y1, z1).to(x2, y2, z2)
                .face(face).texture("#neon").end()
                .color(color)
                .emissivity(15, 15)
                .ao(false)
                .end();
    }
}
