package dev.pedrocmpg.synapse.item;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;

/** Chave do mod. Shift + clique direito retira o bloco direto para o inventário, preservando os dados. */
public class SynapticWrenchItem extends Item {
    public SynapticWrenchItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (player == null || !player.isSecondaryUseActive()
                || !(level.getBlockEntity(pos) instanceof WrenchRemovable removable)
                || !level.mayInteract(player, pos)
                || !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand())) {
            return InteractionResult.PASS;
        }
        SoundType sound = level.getBlockState(pos).getSoundType(level, pos, player);
        level.playSound(player, pos, sound.getBreakSound(), SoundSource.BLOCKS,
                (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
        if (!level.isClientSide) {
            List<ItemStack> items = removable.wrenchItems();
            // O inventário de uma máquina cai no chão pelo onRemove do bloco.
            level.removeBlock(pos, false);
            // O que não couber no inventário cai aos pés do jogador.
            items.forEach(player.getInventory()::placeItemBackInInventory);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
