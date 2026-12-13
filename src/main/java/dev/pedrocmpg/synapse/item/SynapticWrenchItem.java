package dev.pedrocmpg.synapse.item;

import dev.pedrocmpg.synapse.conduit.ConduitKind;
import dev.pedrocmpg.synapse.conduit.bundle.BundleLayout;
import dev.pedrocmpg.synapse.conduit.bundle.ConduitBundleBlockEntity;

import java.util.List;
import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Chave do mod. Clique direito num conduit liga ou desliga a conexão da face; shift + clique direito retira
 * direto para o inventário, preservando os dados: o conduit apontado, no caso de um bundle, e os
 * Receptors dele.
 */
public class SynapticWrenchItem extends Item {
    public SynapticWrenchItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Object target = level.getBlockEntity(pos) != null
                ? level.getBlockEntity(pos)
                : level.getBlockState(pos).getBlock();
        if (player == null
                || !(target instanceof WrenchRemovable removable)
                || !level.mayInteract(player, pos)
                || !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand())) {
            return InteractionResult.PASS;
        }
        if (!player.isSecondaryUseActive()) {
            return removable instanceof ConduitBundleBlockEntity bundle ? toggle(context, bundle)
                    : InteractionResult.PASS;
        }
        SoundType sound = level.getBlockState(pos).getSoundType(level, pos, player);
        level.playSound(player, pos, sound.getBreakSound(), SoundSource.BLOCKS,
                (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
        if (!level.isClientSide) {
            List<ItemStack> items;
            // Um bundle perde só o conduit apontado; o bloco sai quando era o último.
            if (removable instanceof ConduitBundleBlockEntity bundle && targetKind(context, bundle) != null) {
                items = bundle.removeConduit(targetKind(context, bundle));
                if (bundle.conduits().isEmpty()) {
                    level.removeBlock(pos, false);
                }
            } else {
                items = removable.wrenchItems();
                // O inventário de uma máquina cai no chão pelo onRemove do bloco.
                level.removeBlock(pos, false);
            }
            // O que não couber no inventário cai aos pés do jogador.
            items.forEach(player.getInventory()::placeItemBackInInventory);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static ConduitKind targetKind(UseOnContext context, ConduitBundleBlockEntity bundle) {
        return bundle.targetAt(new BlockHitResult(context.getClickLocation(), context.getClickedFace(),
                context.getClickedPos(), context.isInside())).map(target -> target.conduit().kind()).orElse(null);
    }

    private static InteractionResult toggle(UseOnContext context, ConduitBundleBlockEntity bundle) {
        Optional<BundleLayout.Target> target = bundle.targetAt(new BlockHitResult(
                context.getClickLocation(), context.getClickedFace(), context.getClickedPos(), context.isInside()));
        if (target.isEmpty()) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        if (!level.isClientSide) {
            ConduitKind kind = target.get().conduit().kind();
            Direction side = target.get().side();
            bundle.setConnected(kind, side, !bundle.isConnected(kind, side));
        }
        level.playSound(context.getPlayer(), context.getClickedPos(), SoundEvents.LEVER_CLICK, SoundSource.BLOCKS,
                0.3F, 0.7F);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
