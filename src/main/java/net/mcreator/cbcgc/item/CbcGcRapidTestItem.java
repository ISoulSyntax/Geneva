package net.mcreator.cbcgc.item;

import java.util.List;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.diagnostic.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/** One-use assay; the reference and specimen stay intact. Printing consumes one sheet, once. */
public final class CbcGcRapidTestItem extends Item {
    private static final String KEY="cbc_gc_rapid_test";
    public CbcGcRapidTestItem(){super(new Properties().stacksTo(1));}
    public static CompoundTag data(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getCompound(KEY);
    }
    private static void write(ItemStack stack,CompoundTag data) {
        CustomData.update(DataComponents.CUSTOM_DATA,stack,root->root.put(KEY,data.copy()));
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        var kit=player.getItemInHand(hand);
        if(player.isSpectator())return InteractionResultHolder.fail(kit);
        if(!(player instanceof ServerPlayer server))return InteractionResultHolder.sidedSuccess(kit,true);
        var other=player.getItemInHand(hand==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND);
        var state=data(kit);
        String message;
        if(state.contains("Result")) {
            var report=state.getCompound("Result");
            if(!CbcGcDiagnosticReports.get(server.serverLevel()).validRapid(report))message="rapid.cbc_gc.invalid";
            else if(state.getBoolean("Printed"))message="rapid.cbc_gc.printed";
            else if(!net.mcreator.cbcgc.diagnostic.CbcGcDiagnosticReports.blankPaper(other))message="rapid.cbc_gc.paper";
            else {
                var paper=CbcGcDiagnosticReports.paper(report);
                other.shrink(1);state.putBoolean("Printed",true);write(kit,state);
                if(!player.getInventory().add(paper))player.drop(paper,false);
                message="rapid.cbc_gc.print_success";
            }
        } else if(!state.hasUUID("Target")) {
            var target=CbcGcRapidTests.reference(other);
            if(!player.isShiftKeyDown() || target.isEmpty()
                    || !CbcGcSafeReferences.get(server.serverLevel()).known(target.get()))message="rapid.cbc_gc.reference";
            else {state.putUUID("Target",target.get());write(kit,state);message="rapid.cbc_gc.ready";}
        } else {
            var result=CbcGcRapidTests.detect(server.serverLevel(),other,state.getUUID("Target"));
            if(result.isEmpty())message="rapid.cbc_gc.specimen";
            else {
                var blood=CbcGcTubePathogens.blood(other);
                var report=CbcGcDiagnosticReports.get(server.serverLevel()).issueRapid(blood,server,state.getUUID("Target"),result.get());
                state.put("Result",report);write(kit,state);
                message=result.get()?"rapid.cbc_gc.positive":"rapid.cbc_gc.negative";
            }
        }
        player.displayClientMessage(Component.translatable(message),false);
        player.getInventory().setChanged();
        return InteractionResultHolder.success(kit);
    }
    @Override public Component getName(ItemStack stack) {
        var state=data(stack);
        return Component.translatable(state.contains("Result")?"rapid.cbc_gc.used":state.hasUUID("Target")?"rapid.cbc_gc.configured":"item.cbc_gc.rapid_test");
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag) {
        var state=data(stack);
        if(state.contains("Result"))lines.addAll(CbcGcRapidTests.lines(state.getCompound("Result")));
        else if(state.hasUUID("Target"))lines.add(Component.translatable("rapid.cbc_gc.target",state.getUUID("Target").toString()));
        lines.add(Component.translatable("rapid.cbc_gc.hint"));
    }
}
