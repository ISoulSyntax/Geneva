package net.mcreator.cbcgc.item;

import java.util.*;
import net.mcreator.cbcgc.diagnostic.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

public final class CbcGcDiagnosticItem extends Item {
    public static final String KEY="cbc_gc_diagnostic_tool";
    private final int kind;
    public CbcGcDiagnosticItem(int kind){super(new Properties().stacksTo(1));this.kind=kind;}
    public int kind(){return kind;}
    @Override public void inventoryTick(ItemStack stack,Level level,Entity entity,int slot,boolean selected) {
        // Legacy in-hand measurements are obsolete. Also handles tools taken from old chests.
        if(kind!=0 || level.isClientSide || !(entity instanceof ServerPlayer) || !stack.has(DataComponents.CUSTOM_DATA))return;
        var tag=data(stack);
        if(!tag.getBoolean("Measuring"))return;
        tag.remove("Measuring");tag.remove("Session");tag.remove("Elapsed");tag.remove("Current");
        write(stack,tag);
    }
    public static CompoundTag data(ItemStack stack) {
        if(!(stack.getItem() instanceof CbcGcDiagnosticItem))return new CompoundTag();
        return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getCompound(KEY).copy();
    }
    public static void write(ItemStack stack,CompoundTag tag){CustomData.update(DataComponents.CUSTOM_DATA,stack,root->root.put(KEY,tag));}
    @Override public InteractionResult interactLivingEntity(ItemStack stack,Player player,LivingEntity target,InteractionHand hand) {
        if(!(target instanceof Player))return InteractionResult.PASS;
        if(player instanceof ServerPlayer doctor && target instanceof ServerPlayer patient)CbcGcExaminations.request(doctor,patient,hand,kind);
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        if(!level.isClientSide && player instanceof ServerPlayer server && player.isShiftKeyDown())
            CbcGcExaminations.request(server,server,hand,kind);
        return player.isShiftKeyDown()?InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide)
                :InteractionResultHolder.pass(player.getItemInHand(hand));
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag) {
        lines.add(Component.translatable(kind==0?"diagnostic.cbc_gc.thermometer_hint":"diagnostic.cbc_gc.tool_hint"));
        var tag=data(stack);
        if(tag.getBoolean("Measuring")) {
            lines.add(Component.literal(CbcGcDiagnosticReports.temperature(tag.getInt("Current"))));
            lines.add(Component.translatable("diagnostic.cbc_gc.preliminary"));
        } else if(tag.contains("Result"))lines.addAll(CbcGcDiagnosticReports.lines(tag.getCompound("Result")));
        else if(tag.contains("Reading")) {
            lines.add(Component.literal(CbcGcDiagnosticReports.temperature(tag.getInt("Reading"))));
            if(tag.getBoolean("Preliminary"))lines.add(Component.translatable("diagnostic.cbc_gc.preliminary"));
        }
    }
    @Override public boolean shouldCauseReequipAnimation(ItemStack before,ItemStack after,boolean changedSlot) {
        return changedSlot || !ItemStack.isSameItem(before,after);
    }
}
