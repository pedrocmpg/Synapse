package dev.pedrocmpg.synapse.client;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.machine.generator.SimpleGeneratorScreen;
import dev.pedrocmpg.synapse.registry.ModMenus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = Synapse.MODID, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.SIMPLE_GENERATOR.get(), SimpleGeneratorScreen::new);
    }
}
