package dev.pedrocmpg.synapse.registry;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.worldgen.SynapseOre;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Synapse.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + Synapse.MODID))
                    .icon(() -> ModItems.SIMPLE_GENERATOR.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.SIMPLE_GENERATOR.get());
                        ModItems.ENERGY_AXONS.values().forEach(axon -> output.accept(axon.get()));
                        ModItems.ITEM_AXONS.values().forEach(axon -> output.accept(axon.get()));
                        output.accept(ModItems.BASIC_RECEPTOR.get());
                        output.accept(ModItems.ADVANCED_RECEPTOR.get());
                        ModItems.GENERATORS.values().forEach(byTier ->
                                byTier.values().forEach(generator -> output.accept(generator.get())));
                        ModItems.PROCESSING.values().forEach(byTier ->
                                byTier.values().forEach(machine -> output.accept(machine.get())));
                        ModItems.AUGMENTS.values().forEach(augment -> output.accept(augment.get()));
                        output.accept(ModItems.SYNAPTIC_WRENCH.get());
                        output.accept(ModItems.RESONATOR_CORE.get());
                        ModItems.PYLONS.values().forEach(pylon -> output.accept(pylon.get()));
                        ModItems.ENGRAMS.values().forEach(engram -> output.accept(engram.get()));
                        ModItems.DUSTS.values().forEach(dust -> output.accept(dust.get()));
                        ModItems.ALLOY_INGOTS.values().forEach(ingot -> output.accept(ingot.get()));
                        ModItems.ALLOY_BLOCKS.values().forEach(block -> output.accept(block.get()));
                        for (SynapseOre ore : SynapseOre.values()) {
                            output.accept(ModItems.ORES.get(ore).get());
                            output.accept(ModItems.RAW_MATERIALS.get(ore).get());
                            output.accept(ModItems.RAW_BLOCKS.get(ore).get());
                        }
                    })
                    .build());

    private ModCreativeTabs() {}
}
