package dev.pedrocmpg.synapse.datagen;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.machine.base.MachineBlock;
import dev.pedrocmpg.synapse.machine.base.MachineScreen;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModItems;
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
    }
}
