package dev.pedrocmpg.synapse.conduit.item;

import java.util.List;

import dev.pedrocmpg.synapse.registry.ModDataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Filtro de uma face de item axon. Vai no slot da face e se configura pela própria GUI (clique direito
 * com ele na mão).
 */
public class ReceptorItem extends Item {
    private final Kind kind;

    public ReceptorItem(Kind kind, Properties properties) {
        super(properties.stacksTo(1));
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    /** O Basic guarda 9 itens; o Advanced, 18, com tags e comparação de componentes. */
    public enum Kind {
        BASIC(9, false),
        ADVANCED(18, true);

        private final int slots;
        private final boolean advanced;

        Kind(int slots, boolean advanced) {
            this.slots = slots;
            this.advanced = advanced;
        }

        public int slots() {
            return slots;
        }

        /** Se aceita tags e a opção de comparar componentes. */
        public boolean advanced() {
            return advanced;
        }
    }

    public static FilterConfig filter(ItemStack receptor) {
        return receptor.getOrDefault(ModDataComponents.FILTER.get(), FilterConfig.EMPTY);
    }

    /** Se o receptor deixa o item passar. Sem receptor, tudo passa. */
    public static boolean allows(ItemStack receptor, ItemStack candidate) {
        return !(receptor.getItem() instanceof ReceptorItem item)
                || filter(receptor).allows(candidate, item.kind.advanced);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer) {
            ReceptorMenu.open(serverPlayer, hand, kind);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        FilterConfig filter = filter(stack);
        long entries = filter.entries().stream().filter(entry -> !entry.isEmpty()).count();
        tooltip.add(Component.translatable(filter.blacklist() ? "gui.synapse.receptor.blacklist"
                : "gui.synapse.receptor.whitelist").append(" · ")
                .append(Component.translatable("gui.synapse.receptor.entries", entries)));
    }
}
