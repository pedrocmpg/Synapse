package dev.pedrocmpg.synapse.augment;

import java.util.List;

import dev.pedrocmpg.synapse.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.Nullable;

/** O item de um {@link Augment}. O tooltip mostra o efeito da quantidade na pilha. */
public class AugmentItem extends Item {
    public static final String COUNT_KEY = "tooltip.synapse.augment.count";
    public static final String CONFLICT_KEY = "tooltip.synapse.augment.conflict";

    private final Augment augment;

    public AugmentItem(Augment augment, Properties properties) {
        super(properties);
        this.augment = augment;
    }

    @Nullable
    public static Augment of(ItemStack stack) {
        return stack.getItem() instanceof AugmentItem item ? item.augment : null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(augment.descriptionKey()).withStyle(ChatFormatting.GRAY));
        int count = Math.min(stack.getCount(), Augment.MAX_COUNT);
        tooltip.add(Component.translatable(COUNT_KEY, count, Augment.MAX_COUNT).withStyle(ChatFormatting.DARK_AQUA));
        for (Component line : augment.effect(count)) {
            tooltip.add(Component.literal(" ").append(line).withStyle(ChatFormatting.AQUA));
        }
        for (Augment other : Augment.values()) {
            if (augment.conflictsWith(other)) {
                tooltip.add(Component.translatable(CONFLICT_KEY, ModItems.AUGMENTS.get(other).get().getDescription())
                        .withStyle(ChatFormatting.RED));
            }
        }
    }
}
