package dev.pedrocmpg.synapse.client;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.machine.generator.GeneratorScreen;
import dev.pedrocmpg.synapse.machine.generator.SimpleGeneratorScreen;
import dev.pedrocmpg.synapse.machine.processing.ProcessingScreen;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModMenus;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = Synapse.MODID, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.SIMPLE_GENERATOR.get(), SimpleGeneratorScreen::new);
        event.register(ModMenus.CONDUIT_FACE.get(), ConduitFaceScreen::new);
        event.register(ModMenus.GENERATOR.get(), GeneratorScreen::new);
        event.register(ModMenus.PROCESSING.get(), ProcessingScreen::new);
        event.register(ModMenus.RESONATOR_CORE.get(), ResonatorCoreScreen::new);
        event.register(ModMenus.RECEPTOR.get(), ReceptorScreen::new);
    }

    /** O bundle usa um modelo montado em código no lugar do modelo gerado (que só dá a textura de partículas). */
    @SubscribeEvent
    public static void replaceModels(ModelEvent.ModifyBakingResult event) {
        ConduitBundleModel bundle = new ConduitBundleModel(
                sprite(event, "block/conduit_casing"), sprite(event, "block/conduit_neon"),
                sprite(event, "block/conduit_neon_dashed"));
        for (BlockState state : ModBlocks.CONDUIT_BUNDLE.get().getStateDefinition().getPossibleStates()) {
            event.getModels().put(BlockModelShaper.stateToModelLocation(state), bundle);
        }
    }

    private static TextureAtlasSprite sprite(ModelEvent.ModifyBakingResult event, String path) {
        return event.getTextureGetter().apply(new Material(InventoryMenu.BLOCK_ATLAS,
                ResourceLocation.fromNamespaceAndPath(Synapse.MODID, path)));
    }
}
