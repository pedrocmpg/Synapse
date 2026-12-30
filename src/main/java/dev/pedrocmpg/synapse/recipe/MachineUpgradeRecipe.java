package dev.pedrocmpg.synapse.recipe;

import com.mojang.serialization.MapCodec;

import dev.pedrocmpg.synapse.machine.base.MachineBlock;
import dev.pedrocmpg.synapse.registry.ModRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;

/**
 * Upgrade de tier na bancada: uma receita com forma em que o resultado herda os data components da máquina usada
 * como ingrediente (energia, augments, estresse, configuração, nome). O JSON é igual ao da receita com forma do
 * vanilla, só com outro {@code type}.
 */
public class MachineUpgradeRecipe extends ShapedRecipe {
    public MachineUpgradeRecipe(ShapedRecipe shaped) {
        super(shaped.getGroup(), shaped.category(), shaped.pattern, shaped.getResultItem(RegistryAccess.EMPTY),
                shaped.showNotification());
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack result = super.assemble(input, registries);
        for (ItemStack stack : input.items()) {
            if (stack.getItem() instanceof BlockItem item && item.getBlock() instanceof MachineBlock) {
                result.applyComponents(stack.getComponentsPatch());
                break;
            }
        }
        return result;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.MACHINE_UPGRADE_SERIALIZER.get();
    }

    public static class Serializer implements RecipeSerializer<MachineUpgradeRecipe> {
        private static final MapCodec<MachineUpgradeRecipe> CODEC =
                ShapedRecipe.Serializer.CODEC.xmap(MachineUpgradeRecipe::new, recipe -> recipe);
        private static final StreamCodec<RegistryFriendlyByteBuf, MachineUpgradeRecipe> STREAM_CODEC =
                ShapedRecipe.Serializer.STREAM_CODEC.map(MachineUpgradeRecipe::new, recipe -> recipe);

        @Override
        public MapCodec<MachineUpgradeRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, MachineUpgradeRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
