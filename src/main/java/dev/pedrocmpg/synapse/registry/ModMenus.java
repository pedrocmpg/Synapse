package dev.pedrocmpg.synapse.registry;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.machine.generator.BasicGeneratorMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Synapse.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<BasicGeneratorMenu>> BASIC_GENERATOR =
            MENUS.register("basic_generator",
                    () -> IMenuTypeExtension.create((id, inventory, buffer) -> new BasicGeneratorMenu(id, inventory)));

    private ModMenus() {}
}
