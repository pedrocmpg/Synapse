package dev.pedrocmpg.synapse.conduit;

import java.util.Map;

import dev.pedrocmpg.synapse.conduit.bundle.ConduitBundleBlockEntity;
import dev.pedrocmpg.synapse.registry.ModDataComponents;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Um conduit de um tipo e tier. Colocado no mundo, vira um bundle; usado num bundle que ainda não tem
 * o tipo dele, entra nesse bundle; se o bundle tiver o tipo em outro tier, substitui e devolve o antigo.
 */
public class ConduitItem extends BlockItem {
    private final ConduitKind kind;
    private final SynapseTier tier;

    public ConduitItem(Block bundle, ConduitKind kind, SynapseTier tier, Item.Properties properties) {
        super(bundle, properties);
        this.kind = kind;
        this.tier = tier;
    }

    public ConduitKind kind() {
        return kind;
    }

    public SynapseTier tier() {
        return tier;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        // Primeiro o bundle clicado, depois o que estiver encostado na face clicada.
        InteractionResult result = addToBundle(context, context.getClickedPos());
        if (result == InteractionResult.PASS) {
            result = addToBundle(context, context.getClickedPos().relative(context.getClickedFace()));
        }
        return result == InteractionResult.PASS ? super.useOn(context) : result;
    }

    private InteractionResult addToBundle(UseOnContext context, BlockPos pos) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        if (!(level.getBlockEntity(pos) instanceof ConduitBundleBlockEntity bundle) || !bundle.canAdd(this)
                || (player != null && !player.mayUseItemAt(pos, context.getClickedFace(), stack))) {
            return InteractionResult.PASS;
        }
        ConduitItem replaced = bundle.conduit(kind);
        // Na troca de tier a configuração das faces fica, a não ser que o item novo traga a dele.
        SideConfig config = replaced != null && !stack.has(ModDataComponents.SIDE_CONFIG.get())
                ? bundle.sideConfig(kind)
                : sides(stack);
        if (!level.isClientSide) {
            bundle.add(this, config);
        }
        SoundType sound = level.getBlockState(pos).getSoundType(level, pos, player);
        level.playSound(player, pos, sound.getPlaceSound(), SoundSource.BLOCKS,
                (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
        stack.consume(1, player);
        // Depois de consumir, para o antigo poder entrar no espaço que abriu.
        if (replaced != null && player != null && !level.isClientSide) {
            player.getInventory().placeItemBackInInventory(new ItemStack(replaced));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static SideConfig sides(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.SIDE_CONFIG.get(), SideConfig.DEFAULT);
    }

    /** Chamado logo depois de o bundle novo ser colocado. */
    @Override
    protected boolean updateCustomBlockEntityTag(BlockPos pos, Level level, Player player, ItemStack stack,
            BlockState state) {
        if (level.getBlockEntity(pos) instanceof ConduitBundleBlockEntity bundle && bundle.canAdd(this)) {
            bundle.add(this, sides(stack));
            return true;
        }
        return false;
    }

    /** Vários conduits compartilham o bloco do bundle: cada item usa o próprio nome. */
    @Override
    public String getDescriptionId() {
        return getOrCreateDescriptionId();
    }

    /** Pelo mesmo motivo, nenhum deles é registrado como "o item do bloco". */
    @Override
    public void registerBlocks(Map<Block, Item> blockToItemMap, Item item) {}
}
