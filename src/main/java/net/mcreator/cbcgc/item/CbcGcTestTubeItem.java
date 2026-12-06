package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.init.CbcGcModDataComponents;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidHandlerItemStack;

import java.util.List;

/** Универсальная пробирка на четверть ведра, без привязки к реестру наших веществ.
 * Стандартная капабилити поддерживает баки/Spout и сохраняет компоненты жидкости.
 * Содержимое в SimpleFluidContent неизменяемо: нельзя мутировать общий FluidStack
 * в компоненте, иначе меню не заметит изменения и не пришлёт новый цвет клиенту.
 * Все пробирки хранятся по одной: размер стопки не выдаёт скрытое загрязнение.
 */
public class CbcGcTestTubeItem extends Item {
    public static final int CAPACITY = 250;

    public CbcGcTestTubeItem(Properties properties) { super(properties); }
    @Override public int getMaxStackSize(ItemStack stack) { return 1; }

    public static FluidStack fluid(ItemStack stack) {
        var contents = stack.get(CbcGcModDataComponents.TUBE_FLUID.get());
        return contents == null ? FluidStack.EMPTY : contents.copy();
    }

    public static FluidHandlerItemStack handler(ItemStack stack) {
        return new FluidHandlerItemStack(CbcGcModDataComponents.TUBE_FLUID, stack, CAPACITY) {
            @Override
            public boolean isFluidValid(int tank, FluidStack fluid) {
                return !net.mcreator.cbcgc.bio.CbcGcTubePathogens.sample(container)
                        && net.mcreator.cbcgc.bio.CbcGcTubePathogens.compatible(net.mcreator.cbcgc.bio.CbcGcTubePathogens.residue(container),
                            fluid.getOrDefault(CbcGcModDataComponents.BIO_TRACES,java.util.List.of())) && super.isFluidValid(tank,fluid);
            }

            @Override
            public boolean canFillFluidType(FluidStack fluid) {
                return isFluidValid(0,fluid);
            }
            @Override
            protected void setFluid(FluidStack fluid) {
                var copy=fluid.copy();
                if(!copy.isEmpty()) {
                    var traces=net.mcreator.cbcgc.bio.CbcGcBioTrace.merge(copy.getOrDefault(CbcGcModDataComponents.BIO_TRACES,java.util.List.of()),
                            net.mcreator.cbcgc.bio.CbcGcTubePathogens.residue(container),System.currentTimeMillis());
                    if(!traces.isEmpty())copy.set(CbcGcModDataComponents.BIO_TRACES,traces);
                    net.mcreator.cbcgc.bio.CbcGcTubePathogens.stain(container,traces);
                }
                super.setFluid(copy);net.mcreator.cbcgc.bio.CbcGcTubePathogens.updateStackSize(container);
            }

            @Override
            protected void setContainerToEmpty() {
                net.mcreator.cbcgc.bio.CbcGcTubePathogens.stain(container,net.mcreator.cbcgc.bio.CbcGcTubePathogens.contents(container));
                super.setContainerToEmpty();
                // remove удаляет и унаследованный компонент предмета, а не
                // восстанавливает исходное значение: его надо задать явно.
                net.mcreator.cbcgc.bio.CbcGcTubePathogens.updateStackSize(container);
            }
        };
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> handler(stack), CbcGcModItems.TEST_TUBE.get());
    }

    @Override
    public Component getName(ItemStack stack) {
        if(net.mcreator.cbcgc.bio.CbcGcTubePathogens.blood(stack)!=null)return Component.translatable("item.cbc_gc.test_tube.blood");
        if (net.mcreator.cbcgc.bio.CbcGcTubePathogens.sample(stack))
            return Component.translatable("item.cbc_gc.test_tube.pathogen");
        FluidStack fluid = fluid(stack);
        return fluid.isEmpty() ? super.getName(stack)
                : Component.translatable("item.cbc_gc.test_tube.filled",fluid.getHoverName());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        var blood=net.mcreator.cbcgc.bio.CbcGcTubePathogens.blood(stack);
        if(blood!=null) {
            tooltip.add(Component.translatable("tooltip.cbc_gc.syringe.donor",Component.literal(blood.donorName())).withStyle(ChatFormatting.GRAY));
            var report=net.mcreator.cbcgc.bio.CbcGcMedicalReport.get(stack);
            if(report.hasUUID("Snapshot") && blood.snapshotId().isPresent() && report.getUUID("Snapshot").equals(blood.snapshotId().get()))
                tooltip.addAll(net.mcreator.cbcgc.bio.CbcGcMedicalReport.lines(report));
            tooltip.add(Component.translatable("tooltip.cbc_gc.test_tube.blood"));return;
        }
        if (net.mcreator.cbcgc.bio.CbcGcTubePathogens.sample(stack)) {
            tooltip.add(Component.translatable("tooltip.cbc_gc.test_tube.pathogen").withStyle(ChatFormatting.GREEN));
            if(stack.has(CbcGcModDataComponents.STRAIN_ID))tooltip.add(Component.literal(stack.get(CbcGcModDataComponents.STRAIN_ID)).withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        FluidStack fluid = fluid(stack);
        tooltip.add(Component.translatable("tooltip.cbc_gc.test_tube.volume",fluid.getAmount(),CAPACITY).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.cbc_gc.test_tube.fill").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.cbc_gc.test_tube.world_sample").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable(CbcGcTestTubeSpills.explodesOnLanding(fluid)
                ? "tooltip.cbc_gc.test_tube.explodes" : "tooltip.cbc_gc.test_tube.breaks").withStyle(ChatFormatting.RED));
        if (!fluid.isEmpty() && !(fluid.getFluid() instanceof FlowingFluid))
            tooltip.add(Component.translatable("tooltip.cbc_gc.test_tube.no_world_fluid").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if(player.isShiftKeyDown() && net.mcreator.cbcgc.bio.CbcGcTubePathogens.sample(context.getItemInHand())) {
            if(!context.getLevel().isClientSide)net.mcreator.cbcgc.bio.CbcGcTubePathogens.empty(context.getItemInHand());
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        }
        // В баках расход строго 250 мБ (или свободный остаток пробирки), без потерь.
        var tank = context.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                context.getClickedPos(),context.getClickedFace());
        if (tank == null) return InteractionResult.PASS;
        if (context.getLevel().isClientSide) return InteractionResult.SUCCESS;
        return FluidUtil.interactWithFluidHandler(player,context.getHand(),tank)
                ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        var other=hand==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND;
        if(net.mcreator.cbcgc.bio.CbcGcSyringePathogens.pourIntoTube(player,other)
                || net.mcreator.cbcgc.bio.CbcGcSyringePathogens.fillFromTube(player,other))return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
        if (net.mcreator.cbcgc.bio.CbcGcTubePathogens.filled(stack)) return InteractionResultHolder.pass(stack);
        var hit = getPlayerPOVHitResult(level,player,ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK) return InteractionResultHolder.pass(stack);
        BlockPos pos = hit.getBlockPos();
        var source = level.getFluidState(pos);
        if (!source.isSource() || !(source.getType() instanceof FlowingFluid)
                || !level.mayInteract(player,pos) || !player.mayUseItemAt(pos,hit.getDirection(),stack))
            return InteractionResultHolder.fail(stack);
        // Только чистый блок жидкости. Водосодержащие лестницы/баки нельзя уничтожать
        // ради пробы; их содержимое забирается стандартным API, если оно доступно.
        if (!(level.getBlockState(pos).getBlock() instanceof net.minecraft.world.level.block.LiquidBlock))
            return InteractionResultHolder.pass(stack);
        if (!level.isClientSide) {
            // Мировой источник неделим (ведро = 1000 мБ): набирается одна проба,
            // остаток теряется. Иначе источник давал бы бесконечные реагенты в Spout.
            // removeBlock сохраняет находящуюся в блоке жидкость и потому не удаляет
            // LiquidBlock! Для реально забранного источника нужен явный AIR.
            if (!level.setBlock(pos,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),3))
                return InteractionResultHolder.fail(stack);
            // Набирается одна пробирка из стопки. Остальные остаются в руке,
            // заполненная уходит в инвентарь, как ванильная бутылочка воды.
            ItemStack full = stack.copyWithCount(1);
            handler(full).fill(new FluidStack(source.getType(),CAPACITY),IFluidHandler.FluidAction.EXECUTE);
            ItemStack remaining = net.minecraft.world.item.ItemUtils.createFilledResult(stack,player,full,false);
            player.setItemInHand(hand,remaining);
            level.playSound(null,pos,SoundEvents.BOTTLE_FILL,SoundSource.PLAYERS,1,1);
            player.getInventory().setChanged();
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
    }
}
