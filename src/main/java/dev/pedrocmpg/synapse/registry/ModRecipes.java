package dev.pedrocmpg.synapse.registry;

import java.util.EnumMap;
import java.util.Map;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.machine.processing.ProcessingMachine;
import dev.pedrocmpg.synapse.recipe.MachineUpgradeRecipe;
import dev.pedrocmpg.synapse.recipe.ProcessingRecipe;
import dev.pedrocmpg.synapse.recipe.ResonanceRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRecipes {
    public static final DeferredRegister<RecipeType<?>> TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, Synapse.MODID);
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, Synapse.MODID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<ResonanceRecipe>> RESONANCE = TYPES.register(
            "resonance", () -> RecipeType.simple(ResourceLocation.fromNamespaceAndPath(Synapse.MODID, "resonance")));

    public static final DeferredHolder<RecipeSerializer<?>, ResonanceRecipe.Serializer> RESONANCE_SERIALIZER =
            SERIALIZERS.register("resonance", ResonanceRecipe.Serializer::new);

    /** Receita da bancada: usa o {@code RecipeType} de crafting do vanilla. */
    public static final DeferredHolder<RecipeSerializer<?>, MachineUpgradeRecipe.Serializer>
            MACHINE_UPGRADE_SERIALIZER = SERIALIZERS.register("machine_upgrade", MachineUpgradeRecipe.Serializer::new);

    /** Um tipo e um serializer por máquina de processamento com receitas próprias. */
    public static final Map<ProcessingMachine, DeferredHolder<RecipeType<?>, RecipeType<ProcessingRecipe>>> PROCESSING =
            new EnumMap<>(ProcessingMachine.class);
    public static final Map<ProcessingMachine, DeferredHolder<RecipeSerializer<?>, ProcessingRecipe.Serializer>>
            PROCESSING_SERIALIZERS = new EnumMap<>(ProcessingMachine.class);

    static {
        for (ProcessingMachine machine : ProcessingMachine.values()) {
            if (machine.hasOwnRecipes()) {
                PROCESSING.put(machine, TYPES.register(machine.id(), id -> RecipeType.simple(id)));
                PROCESSING_SERIALIZERS.put(machine,
                        SERIALIZERS.register(machine.id(), () -> new ProcessingRecipe.Serializer(machine)));
            }
        }
    }

    private ModRecipes() {}
}
