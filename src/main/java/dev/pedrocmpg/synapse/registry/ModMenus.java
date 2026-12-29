package dev.pedrocmpg.synapse.registry;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.conduit.gui.ConduitFaceMenu;
import dev.pedrocmpg.synapse.conduit.item.ReceptorMenu;
import dev.pedrocmpg.synapse.machine.generator.GeneratorMenu;
import dev.pedrocmpg.synapse.machine.generator.SimpleGeneratorMenu;
import dev.pedrocmpg.synapse.machine.processing.ProcessingMenu;
import dev.pedrocmpg.synapse.resonance.ResonatorCoreMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Synapse.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<SimpleGeneratorMenu>> SIMPLE_GENERATOR =
            MENUS.register("simple_generator",
                    () -> IMenuTypeExtension.create((id, inventory, buffer) -> new SimpleGeneratorMenu(id, inventory)));

    public static final DeferredHolder<MenuType<?>, MenuType<ConduitFaceMenu>> CONDUIT_FACE =
            MENUS.register("conduit_face", () -> IMenuTypeExtension.create(ConduitFaceMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ResonatorCoreMenu>> RESONATOR_CORE =
            MENUS.register("resonator_core",
                    () -> IMenuTypeExtension.create((id, inventory, buffer) -> new ResonatorCoreMenu(id, inventory)));

    public static final DeferredHolder<MenuType<?>, MenuType<GeneratorMenu>> GENERATOR =
            MENUS.register("generator", () -> IMenuTypeExtension.create(GeneratorMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ProcessingMenu>> PROCESSING =
            MENUS.register("processing_machine", () -> IMenuTypeExtension.create(ProcessingMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ReceptorMenu>> RECEPTOR =
            MENUS.register("receptor", () -> IMenuTypeExtension.create(ReceptorMenu::new));

    private ModMenus() {}
}
