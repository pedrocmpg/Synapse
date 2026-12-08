package dev.pedrocmpg.synapse.datagen;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.client.ConduitFaceScreen;
import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.conduit.gui.ConduitFaceMenu;
import dev.pedrocmpg.synapse.machine.base.MachineBlock;
import dev.pedrocmpg.synapse.machine.base.MachineScreen;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModItems;
import dev.pedrocmpg.synapse.worldgen.SynapseOre;
import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.LanguageProvider;

public class EnUsLanguageProvider extends LanguageProvider {
    public EnUsLanguageProvider(PackOutput output) {
        super(output, Synapse.MODID, "en_us");
    }

    @Override
    protected void addTranslations() {
        add("itemGroup." + Synapse.MODID, "Synapse");
        add(ModBlocks.SIMPLE_GENERATOR.get(), "Simple Generator");
        add(ModBlocks.CONDUIT_BUNDLE.get(), "Conduit Bundle");
        add(ModItems.SPARKING_ENERGY_AXON.get(), "Sparking Energy Axon");
        add(ModItems.SYNAPTIC_WRENCH.get(), "Synaptic Wrench");
        add(MachineScreen.ENERGY_TOOLTIP_KEY, "%s / %s FE");
        add(MachineBlock.STORED_ENERGY_KEY, "Stored: %s FE");
        conduitGui();
        for (SynapseOre ore : SynapseOre.values()) {
            add(ModBlocks.ORES.get(ore).get(), ore.displayName() + " Ore");
            add(ModItems.RAW_MATERIALS.get(ore).get(), "Raw " + ore.displayName());
            add(ModBlocks.RAW_BLOCKS.get(ore).get(), "Block of Raw " + ore.displayName());
        }
    }

    private void conduitGui() {
        add(ConduitFaceMenu.TITLE_KEY, "%s: %s");
        add(ConduitFaceScreen.MODE_KEY, "Mode");
        add(ConduitFaceScreen.AUTOMATIC_MODE_KEY, "Mode (automatic)");
        add(ConduitFaceScreen.modeKey(FaceMode.INPUT), "Input");
        add(ConduitFaceScreen.modeKey(FaceMode.OUTPUT), "Output");
        add(ConduitFaceScreen.modeKey(FaceMode.BOTH), "Both");
        add(ConduitFaceScreen.modeKey(FaceMode.DISABLED), "Off");
        add(ConduitFaceScreen.CHANNEL_KEY, "Channel: %s");
        add(ConduitFaceScreen.CONNECTED_KEY, "Connected");
        add(ConduitFaceScreen.LINK_KEY, "Linked to another conduit");
        for (Direction side : Direction.values()) {
            String name = side.getSerializedName();
            add(ConduitFaceMenu.directionKey(side), Character.toUpperCase(name.charAt(0)) + name.substring(1));
        }
    }
}
