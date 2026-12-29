package dev.pedrocmpg.synapse.registry;

import java.util.List;

import dev.pedrocmpg.synapse.Synapse;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

@EventBusSubscriber(modid = Synapse.MODID)
public final class ModCapabilities {
    private ModCapabilities() {}

    @SubscribeEvent
    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.SIMPLE_GENERATOR.get(),
                (generator, side) -> generator.energyCapability(side));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.SIMPLE_GENERATOR.get(),
                (generator, side) -> generator.itemCapability(side));
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.CONDUIT_BUNDLE.get(),
                (bundle, side) -> bundle.energyCapability(side));
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.RESONATOR_CORE.get(),
                (core, side) -> core.energyCapability(side));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.RESONATOR_CORE.get(),
                (core, side) -> core.itemCapability(side));
        List.of(ModBlockEntities.SCULK_TRANSDUCER.get(), ModBlockEntities.NERVE_SIPHON.get(),
                ModBlockEntities.ENGRAM_BURNER.get()).forEach(type -> event.registerBlockEntity(
                        Capabilities.EnergyStorage.BLOCK, type, (generator, side) -> generator.energyCapability(side)));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.ENGRAM_BURNER.get(),
                (burner, side) -> burner.itemCapability(side));
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.PROCESSING.get(),
                (machine, side) -> machine.energyCapability(side));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.PROCESSING.get(),
                (machine, side) -> machine.itemCapability(side));
    }
}
