package dev.pedrocmpg.synapse.datagen;

import java.util.Locale;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.client.ConduitFaceScreen;
import dev.pedrocmpg.synapse.client.ResonatorCoreScreen;
import dev.pedrocmpg.synapse.client.jei.ResonanceCategory;
import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.conduit.gui.ConduitFaceMenu;
import dev.pedrocmpg.synapse.machine.base.MachineBlock;
import dev.pedrocmpg.synapse.machine.base.MachineScreen;
import dev.pedrocmpg.synapse.machine.generator.GeneratorScreen;
import dev.pedrocmpg.synapse.machine.generator.GeneratorType;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModItems;
import dev.pedrocmpg.synapse.resonance.ChamberStatus;
import dev.pedrocmpg.synapse.resonance.ChamberStructure;
import dev.pedrocmpg.synapse.tier.SynapseTier;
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
        ModItems.ENERGY_AXONS.forEach((tier, axon) ->
                add(axon.get(), capitalize(tier.getSerializedName()) + " Energy Axon"));
        generators();
        add(ModItems.SYNAPTIC_WRENCH.get(), "Synaptic Wrench");
        add(MachineScreen.ENERGY_TOOLTIP_KEY, "%s / %s FE");
        add(MachineBlock.STORED_ENERGY_KEY, "Stored: %s FE");
        conduitGui();
        resonance();
        for (SynapseOre ore : SynapseOre.values()) {
            add(ModBlocks.ORES.get(ore).get(), ore.displayName() + " Ore");
            add(ModItems.RAW_MATERIALS.get(ore).get(), "Raw " + ore.displayName());
            add(ModBlocks.RAW_BLOCKS.get(ore).get(), "Block of Raw " + ore.displayName());
        }
    }

    private void generators() {
        ModBlocks.GENERATORS.forEach((type, byTier) -> byTier.forEach((tier, block) ->
                add(block.get(), capitalize(tier.getSerializedName()) + " " + type.displayName())));
        add(GeneratorScreen.RATE_KEY, "Output: %s FE/t");
        add(GeneratorScreen.infoKey(GeneratorType.SCULK_TRANSDUCER), "Last vibration: %s%%");
        add(GeneratorScreen.infoKey(GeneratorType.NERVE_SIPHON), "Draining: %s mobs");
        add(GeneratorScreen.infoKey(GeneratorType.ENGRAM_BURNER), "Stored XP: %s");
        add("death.attack.synapse.nerve_siphon", "%1$s was drained by a Nerve Siphon");
        add("death.attack.synapse.nerve_siphon.player", "%1$s was drained by a Nerve Siphon");
    }

    private void resonance() {
        add(ModBlocks.RESONATOR_CORE.get(), "Resonator Core");
        for (SynapseTier tier : SynapseTier.values()) {
            add(tier.translationKey(), capitalize(tier.getSerializedName()));
        }
        ModBlocks.PYLONS.forEach((tier, pylon) ->
                add(pylon.get(), capitalize(tier.getSerializedName()) + " Resonance Pylon"));
        ModItems.ENGRAMS.forEach((tier, engram) ->
                add(engram.get(), capitalize(tier.getSerializedName()) + " Engram"));

        status(ChamberStatus.INCOMPLETE, "Structure incomplete");
        status(ChamberStatus.IDLE, "Idle: no valid ingredients");
        status(ChamberStatus.TIER_TOO_LOW, "Needs a %s chamber");
        status(ChamberStatus.OUTPUT_FULL, "Output is full");
        status(ChamberStatus.NO_ENERGY, "Not enough energy");
        status(ChamberStatus.WORKING, "Resonating");
        add(ResonatorCoreScreen.TIER_KEY, "Chamber tier: %s");
        add(ResonatorCoreScreen.LIMITED_KEY, "Limited by: %s");
        add(ResonatorCoreScreen.MISSING_KEY, "%s column: %s missing");
        for (Direction side : ChamberStructure.SIDES) {
            add(ResonatorCoreScreen.SIDE_KEY + side.getSerializedName(), capitalize(side.getSerializedName()));
        }
        add(ResonanceCategory.TITLE_KEY, "Resonance Chamber");
        add(ResonanceCategory.COST_KEY, "%s FE, at least %s ticks");
        add(ResonanceCategory.TIER_KEY, "%s chamber or better");
    }

    private void status(ChamberStatus status, String text) {
        add(ResonatorCoreScreen.STATUS_KEY + status.name().toLowerCase(Locale.ROOT), text);
    }

    private static String capitalize(String word) {
        return Character.toUpperCase(word.charAt(0)) + word.substring(1);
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
