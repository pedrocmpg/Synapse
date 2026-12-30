package dev.pedrocmpg.synapse.machine.base;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import dev.pedrocmpg.synapse.augment.Augment;
import dev.pedrocmpg.synapse.augment.AugmentItem;
import dev.pedrocmpg.synapse.registry.ModDataComponents;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;

/** Bloco base de máquina: direção, estado aceso, abertura da GUI, tick no servidor e drop do inventário. */
public abstract class MachineBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final String STORED_ENERGY_KEY = "tooltip.synapse.stored_energy";

    protected MachineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    /** Tipo do block entity desta máquina, usado para ligar o ticker. */
    protected abstract BlockEntityType<? extends MachineBlockEntity> blockEntityType();

    /** Slots de augment que a máquina tem; sem tier, nenhum. */
    public int augmentSlots() {
        return 0;
    }

    /** Os augments que funcionam nesta máquina. */
    public Set<Augment> supportedAugments() {
        return Set.of();
    }

    /** Slots de augment de cada tier. */
    public static int augmentSlots(SynapseTier tier) {
        return switch (tier) {
            case SPARKING -> 1;
            case PULSING -> 2;
            case SURGING -> 3;
            case CASCADING, TEMPEST, EPIPHANIC -> Augment.MAX_SLOTS;
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Integer energy = stack.get(ModDataComponents.ENERGY.get());
        if (energy != null) {
            tooltip.add(Component.translatable(STORED_ENERGY_KEY, energy).withStyle(ChatFormatting.GRAY));
        }
        var augments = stack.get(ModDataComponents.AUGMENTS.get());
        if (augments != null) {
            augments.nonEmptyItems().forEach(installed -> tooltip.add(augmentLine(installed)));
        }
    }

    /** "Speed ×8: Speed ×3.00, FE per operation ×2.00". */
    private static Component augmentLine(ItemStack installed) {
        MutableComponent line = Component.empty().append(installed.getHoverName()).append(" ×" + installed.getCount());
        String separator = ": ";
        for (Component effect : AugmentItem.of(installed) == null ? List.<Component>of()
                : AugmentItem.of(installed).effect(installed.getCount())) {
            line.append(separator).append(effect);
            separator = ", ";
        }
        return line.withStyle(ChatFormatting.AQUA);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
            BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            machine.updatePowered();
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            player.openMenu(machine);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Os augments caem à parte, a não ser que o item da máquina os leve (silk touch). */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof MachineBlockEntity machine
                && drops.stream().noneMatch(stack -> stack.has(ModDataComponents.AUGMENTS.get()))) {
            drops = new ArrayList<>(drops);
            drops.addAll(machine.augments().stacks());
        }
        return drops;
    }

    /** No criativo o bloco não dropa nada, mas o que está dentro dele cai, como o inventário. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative()
                && level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            machine.augments().stacks().forEach(stack -> popResource(level, pos, stack));
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            machine.dropContents(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!(level instanceof ServerLevel)) {
            return null;
        }
        return createTickerHelper(type, blockEntityType(),
                (tickLevel, pos, tickState, machine) -> machine.tick((ServerLevel) tickLevel, pos, tickState));
    }
}
