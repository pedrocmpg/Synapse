package dev.pedrocmpg.synapse;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import dev.pedrocmpg.synapse.config.SynapseConfig;
import dev.pedrocmpg.synapse.registry.ModAttachments;
import dev.pedrocmpg.synapse.registry.ModBlockEntities;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModCreativeTabs;
import dev.pedrocmpg.synapse.registry.ModDataComponents;
import dev.pedrocmpg.synapse.registry.ModItems;
import dev.pedrocmpg.synapse.registry.ModMenus;
import dev.pedrocmpg.synapse.registry.ModRecipes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

@Mod(Synapse.MODID)
public class Synapse {
    public static final String MODID = "synapse";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Synapse(IEventBus modEventBus, ModContainer modContainer) {
        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModDataComponents.COMPONENTS.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
        ModCreativeTabs.TABS.register(modEventBus);
        ModAttachments.ATTACHMENTS.register(modEventBus);
        ModRecipes.TYPES.register(modEventBus);
        ModRecipes.SERIALIZERS.register(modEventBus);

        modContainer.registerConfig(ModConfig.Type.COMMON, SynapseConfig.SPEC);
    }
}
