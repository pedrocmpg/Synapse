package dev.pedrocmpg.synapse.datagen;

import java.util.Locale;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.augment.AugmentItem;
import dev.pedrocmpg.synapse.client.ConduitFaceScreen;
import dev.pedrocmpg.synapse.client.MachineAugmentTab;
import dev.pedrocmpg.synapse.client.MachineSideTab;
import dev.pedrocmpg.synapse.machine.side.RelativeSide;
import dev.pedrocmpg.synapse.client.ReceptorScreen;
import dev.pedrocmpg.synapse.client.ResonatorCoreScreen;
import dev.pedrocmpg.synapse.client.jei.ProcessingCategory;
import dev.pedrocmpg.synapse.client.jei.ResonanceCategory;
import dev.pedrocmpg.synapse.conduit.Distribution;
import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.conduit.gui.ConduitFaceMenu;
import dev.pedrocmpg.synapse.conduit.item.ReceptorMenu;
import dev.pedrocmpg.synapse.machine.base.MachineBlock;
import dev.pedrocmpg.synapse.machine.base.MachineScreen;
import dev.pedrocmpg.synapse.machine.generator.GeneratorScreen;
import dev.pedrocmpg.synapse.machine.generator.GeneratorType;
import dev.pedrocmpg.synapse.machine.processing.ProcessingMachine;
import dev.pedrocmpg.synapse.machine.processing.ProcessingScreen;
import dev.pedrocmpg.synapse.machine.processing.ProcessingStatus;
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
        ModItems.ITEM_AXONS.forEach((tier, axon) ->
                add(axon.get(), capitalize(tier.getSerializedName()) + " Item Axon"));
        add(ModItems.BASIC_RECEPTOR.get(), "Basic Receptor");
        add(ModItems.ADVANCED_RECEPTOR.get(), "Advanced Receptor");
        generators();
        processing();
        augments();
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

    private void processing() {
        ModBlocks.PROCESSING.forEach((machine, byTier) -> byTier.forEach((tier, block) ->
                add(block.get(), capitalize(tier.getSerializedName()) + " " + machine.displayName())));
        ModItems.DUSTS.forEach((dust, item) -> add(item.get(), dust.displayName()));
        ModItems.ALLOY_INGOTS.forEach((alloy, ingot) -> {
            add(ingot.get(), alloy.displayName() + " Ingot");
            add(ModBlocks.ALLOY_BLOCKS.get(alloy).get(), "Block of " + alloy.displayName());
        });
        for (ProcessingMachine machine : ProcessingMachine.values()) {
            if (machine.hasOwnRecipes()) {
                add(ProcessingCategory.titleKey(machine), machine.displayName());
            }
        }
        add(ProcessingCategory.COST_KEY, "%s FE, %s ticks");
        add(ProcessingScreen.statusKey(ProcessingStatus.IDLE), "Idle");
        add(ProcessingScreen.statusKey(ProcessingStatus.OUTPUT_FULL), "Output is full");
        add(ProcessingScreen.statusKey(ProcessingStatus.REDSTONE_OFF), "Stopped by redstone");
        add(ProcessingScreen.statusKey(ProcessingStatus.NO_ENERGY), "Not enough energy");
        add(ProcessingScreen.statusKey(ProcessingStatus.WORKING), "Working");
        add(ProcessingScreen.statusKey(ProcessingStatus.SHUTDOWN), "Shut down: recovering");
    }

    private void augments() {
        ModItems.AUGMENTS.forEach((augment, item) -> {
            add(item.get(), augment.displayName() + " Augment");
            add(augment.descriptionKey(), augment.description());
        });
        add(AugmentItem.COUNT_KEY, "Effect of %s (max %s per slot):");
        add(AugmentItem.CONFLICT_KEY, "Cannot be combined with %s");
        add(MachineAugmentTab.TITLE_KEY, "Augments");
        add(MachineAugmentTab.EMPTY_KEY, "Empty");
        add(MachineAugmentTab.INACTIVE_KEY, "Inactive");
        add(MachineAugmentTab.STRESS_KEY, "Stress: %s%%");
        String effect = "augment.synapse.effect.";
        add(effect + "speed", "Speed ×%s");
        add(effect + "operation_energy", "FE cost ×%s");
        add(effect + "capacity", "Buffer ×%s");
        add(effect + "reuptake", "%s%% to save 1");
        add(effect + "stress_time", "Limit in %s s");
        add(effect + "resonance_energy", "FE cost ×%s");
        add(effect + "radius", "Radius: %s");
        add(effect + "no_damage", "No damage");
        add(effect + "generation", "Output ×%s");
        add(effect + "damage", "Damage ×%s");
        add(effect + "xp_energy", "FE per XP ×%s");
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
        status(ChamberStatus.REDSTONE_OFF, "Stopped by redstone");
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
        add(ConduitFaceScreen.PRIORITY_KEY, "Priority");
        add(ConduitFaceScreen.DISTRIBUTION_KEY, "Spread");
        add(ConduitFaceScreen.REDSTONE_KEY, "Redstone");
        add(ConduitFaceScreen.RECEPTOR_KEY, "Receptor");
        add(MachineSideTab.TITLE_KEY, "Sides");
        add(MachineSideTab.RESOURCE_KEY + "energy", "Energy");
        add(MachineSideTab.RESOURCE_KEY + "items", "Items");
        for (RelativeSide side : RelativeSide.values()) {
            String name = side.getSerializedName();
            add(MachineSideTab.SIDE_KEY + name, Character.toUpperCase(name.charAt(0)) + name.substring(1));
        }
        add(MachineSideTab.AUTO_EJECT_ON_KEY, "Auto-eject on");
        add(MachineSideTab.AUTO_EJECT_HINT_KEY, "Right-click: toggle auto-eject");
        add(MachineSideTab.REDSTONE_BUTTON_KEY, "Redstone: %s");
        for (Distribution distribution : Distribution.values()) {
            add("gui.synapse.distribution." + distribution.getSerializedName(),
                    distribution == Distribution.ROUND_ROBIN ? "Round-robin" : "Nearest first");
        }
        add("gui.synapse.redstone.always", "Always");
        add("gui.synapse.redstone.always.tooltip", "Always works");
        add("gui.synapse.redstone.on", "On");
        add("gui.synapse.redstone.on.tooltip", "Works only with a redstone signal");
        add("gui.synapse.redstone.off", "Off");
        add("gui.synapse.redstone.off.tooltip", "Works only without a redstone signal");
        add("gui.synapse.redstone.never", "Never");
        add("gui.synapse.redstone.never.tooltip", "Never works");
        add(ReceptorMenu.TITLE_KEY + ".basic", "Basic Receptor");
        add(ReceptorMenu.TITLE_KEY + ".advanced", "Advanced Receptor");
        add(ReceptorScreen.WHITELIST_KEY, "Whitelist");
        add(ReceptorScreen.BLACKLIST_KEY, "Blacklist");
        add(ReceptorScreen.COMPONENTS_KEY, "Match components");
        add(ReceptorScreen.IGNORE_COMPONENTS_KEY, "Ignore components");
        add(ReceptorScreen.TAG_KEY, "Tag: %s");
        add(ReceptorScreen.HINT_KEY, "Click with an item to add it, empty-handed to clear.");
        add(ReceptorScreen.HINT_ADVANCED_KEY, "Right-click an entry to cycle item and tags.");
        add("gui.synapse.receptor.entries", "%s entries");
        for (Direction side : Direction.values()) {
            String name = side.getSerializedName();
            add(ConduitFaceMenu.directionKey(side), Character.toUpperCase(name.charAt(0)) + name.substring(1));
        }
    }
}
