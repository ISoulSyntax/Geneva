package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.CbcGcSyringeItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Contents and outside needle contamination are separate. Emptying/analyzing never sterilizes a needle. */
public final class CbcGcSyringePathogens {
    public static java.util.List<CbcGcBioTrace> contents(ItemStack syringe){return syringe.getOrDefault(CbcGcModDataComponents.SYRINGE_CONTENTS,java.util.List.of());}
    public static java.util.List<CbcGcBioTrace> needle(ItemStack syringe){return syringe.getOrDefault(CbcGcModDataComponents.DIRTY_NEEDLE,java.util.List.of());}
    public static boolean filled(ItemStack syringe){return CbcGcInjection.loaded(syringe) || CbcGcSyringeItem.sample(syringe)!=null || !contents(syringe).isEmpty();}
    public static void empty(ItemStack syringe) {
        syringe.remove(CbcGcModDataComponents.INJECTION);
        syringe.remove(CbcGcModDataComponents.IMMUNE_DOSE);
        syringe.remove(CbcGcModDataComponents.BLOOD_SAMPLE);syringe.remove(CbcGcModDataComponents.SYRINGE_CONTENTS);
        syringe.set(DataComponents.MAX_STACK_SIZE,1);
    }
    public static void draw(Player collector,LivingEntity donor,ItemStack result,long now) {
        var oldNeedle=needle(result);
        var blood=new java.util.ArrayList<CbcGcBioTrace>();var newNeedle=new java.util.ArrayList<CbcGcBioTrace>();
        // Snapshot the donor BEFORE any infection from this needle can be added.
        for(var infection:CbcGcInfections.list(donor,now)) if(CbcGcTransmission.contagious(infection,now)) {
            var trace=CbcGcBioTrace.from(infection,Long.MAX_VALUE);blood.add(trace);
            if(infection.blueprint().level("blood_transmission")>0)newNeedle.add(trace);
        }
        if(!blood.isEmpty())result.set(CbcGcModDataComponents.SYRINGE_CONTENTS,java.util.List.copyOf(blood));
        var dirty=CbcGcBioTrace.merge(oldNeedle,newNeedle,now);
        if(!dirty.isEmpty())result.set(CbcGcModDataComponents.DIRTY_NEEDLE,dirty);
        for(var trace:oldNeedle) {
            int level=trace.blueprint().level("blood_transmission");
            if(level>0)CbcGcTransmission.immediate(donor,trace,.4+.1*level,now,donor.getRandom().nextDouble());
        }
    }
    public static InteractionResult inject(Player user,LivingEntity target,InteractionHand hand) {
        var syringe=user.getItemInHand(hand);
        if(CbcGcInjection.loaded(syringe) || !filled(syringe) || target.level()!=user.level() || !target.isAlive() || target.isSpectator() || !user.isAlive() || user.isSpectator()
                || target!=user && !user.canInteractWithEntity(target,0) || user.getCooldowns().isOnCooldown(syringe.getItem()))return InteractionResult.FAIL;
        if(user.level() instanceof ServerLevel world) {
            if(!CbcGcTransmission.recipient(target) || !world.mayInteract(user,target.blockPosition())
                    || target instanceof Player p && p!=user && (!world.getServer().isPvpAllowed() || !user.canHarmPlayer(p))
                    || !CbcGcBloodDrawDamage.painlessAllowed(user,target))return InteractionResult.FAIL;
            long now=System.currentTimeMillis();
            for(var trace:contents(syringe)) CbcGcTransmission.immediate(target,trace,.95,now,target.getRandom().nextDouble());
            empty(syringe);user.getCooldowns().addCooldown(syringe.getItem(),20);user.getInventory().setChanged();
            user.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.cbc_gc.syringe.injected"),true);
        }
        return InteractionResult.sidedSuccess(user.level().isClientSide);
    }
    public static boolean fillFromTube(Player user,InteractionHand hand) {
        var syringe=user.getItemInHand(hand);var other=hand==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND;
        var tube=user.getItemInHand(other);
        if(!syringe.is(CbcGcModItems.SYRINGE) || filled(syringe) || !tube.is(CbcGcModItems.TEST_TUBE) || tube.getCount()!=1
                || !CbcGcTubePathogens.sample(tube) || !CbcGcTubePathogens.validContents(tube) || !net.mcreator.cbcgc.item.CbcGcTestTubeItem.fluid(tube).isEmpty()
                || !user.isAlive() || user.isSpectator() || user.getCooldowns().isOnCooldown(syringe.getItem()))return false;
        var contents=CbcGcTubePathogens.contents(tube);var blood=CbcGcTubePathogens.blood(tube);
        if(contents.isEmpty() && blood==null)return false;
        if(!CbcGcTubePathogens.compatible(needle(syringe),CbcGcTubePathogens.bloodTraces(contents)))return false;
        if(!user.level().isClientSide) {
            var filled=syringe.copyWithCount(1);
            if(!contents.isEmpty())filled.set(CbcGcModDataComponents.SYRINGE_CONTENTS,contents);
            if(blood!=null)filled.set(CbcGcModDataComponents.BLOOD_SAMPLE,blood);
            var dirty=CbcGcBioTrace.merge(needle(filled),CbcGcTubePathogens.bloodTraces(contents),System.currentTimeMillis());
            if(!dirty.isEmpty())filled.set(CbcGcModDataComponents.DIRTY_NEEDLE,dirty);
            filled.set(DataComponents.MAX_STACK_SIZE,1);syringe.shrink(1);
            if(syringe.isEmpty())user.setItemInHand(hand,filled);else if(!user.getInventory().add(filled))user.drop(filled,false);
            CbcGcTubePathogens.empty(tube);user.getCooldowns().addCooldown(filled.getItem(),20);user.getInventory().setChanged();
        }
        return true;
    }
    public static boolean pourIntoTube(Player user,InteractionHand hand) {
        var syringe=user.getItemInHand(hand);var other=hand==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND;
        var tube=user.getItemInHand(other);
        if(!syringe.is(CbcGcModItems.SYRINGE) || CbcGcInjection.loaded(syringe) || !filled(syringe) || syringe.getCount()!=1 || !tube.is(CbcGcModItems.TEST_TUBE)
                || CbcGcTubePathogens.filled(tube) || !user.isAlive() || user.isSpectator() || user.getCooldowns().isOnCooldown(syringe.getItem()))return false;
        if(!CbcGcTubePathogens.compatible(contents(syringe),CbcGcTubePathogens.residue(tube)))return false;
        if(!user.level().isClientSide) {
            var full=tube.copyWithCount(1);var blood=CbcGcSyringeItem.sample(syringe);
            var contents=CbcGcBioTrace.merge(contents(syringe),CbcGcTubePathogens.residue(full),System.currentTimeMillis());
            if(blood!=null)full.set(CbcGcModDataComponents.BLOOD_SAMPLE,blood);
            if(!contents.isEmpty())full.set(CbcGcModDataComponents.TUBE_CONTENTS,contents);
            if(blood==null && contents.size()==1) {
                full.set(CbcGcModDataComponents.STRAIN_ID,contents.getFirst().strain().toString());
                full.set(CbcGcModDataComponents.PATHOGEN_CONFIG,contents.getFirst().config());
            }
            CbcGcTubePathogens.stain(full,contents);CbcGcTubePathogens.updateStackSize(full);
            tube.shrink(1);if(tube.isEmpty())user.setItemInHand(other,full);else if(!user.getInventory().add(full))user.drop(full,false);
            empty(syringe);user.getCooldowns().addCooldown(syringe.getItem(),20);user.getInventory().setChanged();
        }
        return true;
    }
    private CbcGcSyringePathogens() { }
}
