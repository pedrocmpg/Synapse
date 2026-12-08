package dev.pedrocmpg.synapse.registry;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.conduit.gui.ConduitFaceMenu;
import dev.pedrocmpg.synapse.machine.generator.SimpleGeneratorMenu;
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

    private ModMenus() {}
}
