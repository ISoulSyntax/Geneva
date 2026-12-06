package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.weapon.CbcGcFlamethrower;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidHandlerItemStack;

/** Серверный расход топлива и нагрев. Клиент не решает, кого поразила струя. */
public final class CbcGcFlamethrowerItem extends Item {
    public static final int CAPACITY=4000, COST_PER_TICK=8, MAX_HEAT=160, WARMUP=6;
    public CbcGcFlamethrowerItem() { super(new Properties().stacksTo(1).fireResistant()); }
    public static int heat(ItemStack stack) { return stack.getOrDefault(CbcGcModDataComponents.FLAMETHROWER_HEAT,0); }
    public static FluidHandlerItemStack handler(ItemStack stack) {
        return new FluidHandlerItemStack(CbcGcModDataComponents.FLAMETHROWER_FUEL,stack,CAPACITY) {
            @Override public boolean isFluidValid(int tank,FluidStack fluid) { return fluid.is(CbcGcModFluids.NAPALM.get()); }
            @Override public boolean canFillFluidType(FluidStack fluid) { return isFluidValid(0,fluid); }
        };
    }
    public static int fuel(ItemStack stack) { return handler(stack).getFluid().getAmount(); }
    public static float fuelNeedleAngle(ItemStack stack) {
        return 60-120*net.minecraft.util.Mth.clamp(fuel(stack)/(float)CAPACITY,0,1);
    }
    public static float heatNeedleAngle(ItemStack stack) {
        return 60-120*net.minecraft.util.Mth.clamp(heat(stack)/(float)MAX_HEAT,0,1);
    }
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerItem(Capabilities.FluidHandler.ITEM,(stack,context)->handler(stack),CbcGcModItems.FLAMETHROWER.get());
    }
    @Override public int getUseDuration(ItemStack stack,LivingEntity entity) { return 72000; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.NONE; }
    @Override public boolean shouldCauseReequipAnimation(ItemStack oldStack,ItemStack newStack,boolean slotChanged) {
        // Расход и нагрев обновляют компоненты постоянно: это не смена оружия.
        return slotChanged || !ItemStack.isSameItem(oldStack,newStack);
    }
    @Override public boolean isBarVisible(ItemStack stack) { return true; }
    @Override public int getBarWidth(ItemStack stack) { return Math.round(13F*fuel(stack)/CAPACITY); }
    @Override public int getBarColor(ItemStack stack) { return heat(stack)>120 ? 0xE84A24 : 0xF0AC32; }

    @Override public InteractionResult useOn(UseOnContext context) {
        Player player=context.getPlayer();
        if(player==null || !player.isShiftKeyDown()) return InteractionResult.PASS;
        var tank=context.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,context.getClickedPos(),context.getClickedFace());
        if(tank==null) return InteractionResult.PASS;
        if(context.getLevel().isClientSide) return InteractionResult.SUCCESS;
        // Только заправка, без случайного опустошения огнемёта в чужой бак.
        FluidStack offered=tank.drain(new FluidStack(CbcGcModFluids.NAPALM.get(),CAPACITY-fuel(context.getItemInHand())),FluidAction.SIMULATE);
        int accepted=handler(context.getItemInHand()).fill(offered,FluidAction.SIMULATE);
        if(accepted<=0) return InteractionResult.FAIL;
        handler(context.getItemInHand()).fill(tank.drain(offered.copyWithAmount(accepted),FluidAction.EXECUTE),FluidAction.EXECUTE);
        sound(player,CbcGcModSounds.FT_RELOAD.get(),.8F);
        return InteractionResult.SUCCESS;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        ItemStack stack=player.getItemInHand(hand);
        if(hand!=InteractionHand.MAIN_HAND || !player.getOffhandItem().isEmpty()) {
            if(!level.isClientSide) player.displayClientMessage(Component.translatable("message.cbc_gc.flamethrower.hands"),true);
            return InteractionResultHolder.fail(stack);
        }
        if(player.isShiftKeyDown()) {
            if(!level.isClientSide) refillBucket(player,stack);
            return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
        }
        if(heat(stack)>120 || (!player.isCreative() && fuel(stack)<COST_PER_TICK)) {
            if(!level.isClientSide) sound(player,CbcGcModSounds.FT_EMPTY.get(),.7F);
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        if(!level.isClientSide) sound(player,CbcGcModSounds.FT_VALVE.get(),.65F);
        return InteractionResultHolder.consume(stack);
    }

    public static boolean refillBucket(Player player,ItemStack stack) {
        if(CAPACITY-fuel(stack)<1000) return false;
        for(int i=0;i<player.getInventory().getContainerSize();i++) {
            ItemStack bucket=player.getInventory().getItem(i);
            if(!bucket.is(CbcGcModItems.NAPALM_BUCKET.get())) continue;
            handler(stack).fill(new FluidStack(CbcGcModFluids.NAPALM.get(),1000),FluidAction.EXECUTE);
            if(!player.isCreative()) {
                bucket.shrink(1);
                player.getInventory().placeItemBackInInventory(new ItemStack(Items.BUCKET));
            }
            player.getInventory().setChanged();
            sound(player,CbcGcModSounds.FT_RELOAD.get(),.8F);
            return true;
        }
        return false;
    }

    @Override public void onUseTick(Level level,LivingEntity living,ItemStack stack,int remaining) {
        if(level.isClientSide || !(living instanceof Player player)) return;
        int ticks=getUseDuration(stack,living)-remaining;
        if(player.isInWaterOrBubble() || !player.getOffhandItem().isEmpty()
                || heat(stack)>=MAX_HEAT || (!player.isCreative() && fuel(stack)<COST_PER_TICK)) {
            if(heat(stack)>=MAX_HEAT) {
                sound(player,CbcGcModSounds.FT_OVERHEAT.get(),1);
                player.getCooldowns().addCooldown(this,60);
            }
            player.stopUsingItem();
            sound(player,CbcGcModSounds.FT_STOP.get(),.7F);
            return;
        }
        if(ticks<WARMUP) return;
        if(ticks==WARMUP) sound(player,CbcGcModSounds.FT_IGNITE.get(),1);
        if(!player.isCreative()) handler(stack).drain(COST_PER_TICK,FluidAction.EXECUTE);
        stack.set(CbcGcModDataComponents.FLAMETHROWER_HEAT,Math.min(MAX_HEAT,heat(stack)+1));
        CbcGcFlamethrower.fire(player,stack,Math.min(1,(ticks-WARMUP+1)/12F));
    }
    @Override public void releaseUsing(ItemStack stack,Level level,LivingEntity entity,int remaining) {
        if(!level.isClientSide && entity instanceof Player player) sound(player,CbcGcModSounds.FT_STOP.get(),.7F);
    }
    @Override public void inventoryTick(ItemStack stack,Level level,Entity entity,int slot,boolean selected) {
        if(!level.isClientSide && heat(stack)>0 && (!(entity instanceof LivingEntity living)
                || !living.isUsingItem() || living.getUseItem()!=stack))
            stack.set(CbcGcModDataComponents.FLAMETHROWER_HEAT,Math.max(0,heat(stack)-2));
    }
    private static void sound(Player player,net.minecraft.sounds.SoundEvent event,float volume) {
        player.level().playSound(null,player.blockPosition(),event,SoundSource.PLAYERS,volume,1);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,java.util.List<Component> tooltip,TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.cbc_gc.flamethrower.fuel",fuel(stack),CAPACITY).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.cbc_gc.flamethrower.controls").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.cbc_gc.flamethrower.reload").withStyle(ChatFormatting.DARK_GRAY));
    }
}
