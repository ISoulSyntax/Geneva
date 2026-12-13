package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.bio.CbcGcBloodColors;
import net.mcreator.cbcgc.bio.CbcGcBloodSample;
import net.mcreator.cbcgc.bio.CbcGcBloodDrawDamage;
import net.mcreator.cbcgc.bio.CbcGcBloodSampling;
import net.mcreator.cbcgc.bio.CbcGcSyringeSkill;
import net.mcreator.cbcgc.bio.CbcGcInjection;
import net.mcreator.cbcgc.bio.CbcGcImmuneDose;
import net.mcreator.cbcgc.bio.CbcGcSyringePathogens;
import net.minecraft.server.level.ServerPlayer;
import net.mcreator.cbcgc.init.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import java.util.List;

/** Blood, sample contents and an ampoule dose are mutually exclusive. */
public final class CbcGcSyringeItem extends Item {
    public static final int USE_COOLDOWN=20;
    public CbcGcSyringeItem() { super(new Properties().stacksTo(1)); }
    @Override public int getMaxStackSize(ItemStack stack) { return 1; }
    public static CbcGcBloodSample sample(ItemStack stack) { return stack.get(CbcGcModDataComponents.BLOOD_SAMPLE.get()); }
    public static int bloodColor(LivingEntity donor) {
        if(donor instanceof net.minecraft.world.entity.animal.Sheep sheep) return sheep.getColor().getTextureDiffuseColor() & 0xFFFFFF;
        if(donor instanceof net.minecraft.world.entity.animal.TropicalFish fish) return fish.getBaseColor().getTextureDiffuseColor() & 0xFFFFFF;
        if(donor instanceof net.minecraft.world.entity.monster.Shulker shulker && shulker.getColor()!=null)
            return shulker.getColor().getTextureDiffuseColor() & 0xFFFFFF;
        return CbcGcBloodColors.color(BuiltInRegistries.ENTITY_TYPE.getKey(donor.getType()).toString());
    }
    public static LivingEntity donor(Entity target) {
        if(target instanceof LivingEntity living) return living;
        if(target instanceof net.neoforged.neoforge.entity.PartEntity<?> part && part.getParent() instanceof LivingEntity living) return living;
        return null;
    }
    public InteractionResult draw(Player user,Entity target,InteractionHand hand) {
        ItemStack held=user.getItemInHand(hand);
        if(!held.is(this))return reject(user,"invalid");
        if(CbcGcInjection.loaded(held))return injectMedicine(user,target,held);
        if(net.mcreator.cbcgc.bio.CbcGcSyringePathogens.filled(held)) {
            var living=donor(target);return living==null?reject(user,"invalid"):net.mcreator.cbcgc.bio.CbcGcSyringePathogens.inject(user,living,hand);
        }
        LivingEntity donor=donor(target);
        if(donor==null || !(donor instanceof Mob || donor instanceof Player) || !donor.isAlive() || donor.isRemoved()
                || donor.isSpectator() || !user.isAlive() || user.isSpectator() || user.level()!=donor.level()) return reject(user,"invalid");
        if(target!=user && !user.canInteractWithEntity(target,0)) return reject(user,"reach");
        if(user.getCooldowns().isOnCooldown(this)) return reject(user,"cooldown");
        if(user.level() instanceof ServerLevel world) {
            if(!world.mayInteract(user,donor.blockPosition())) return reject(user,"protected");
            if(donor instanceof Player other && other!=user
                    && (!world.getServer().isPvpAllowed() || !user.canHarmPlayer(other))) return reject(user,"protected");
            long now=world.getGameTime();
            if(CbcGcBloodSampling.mobSampled(donor)) return reject(user,"used");
            if(donor instanceof Player player && CbcGcBloodSampling.nextPlayerDraw(player)>now) return reject(user,"player_cooldown");
            boolean creativeDonor=CbcGcBloodDrawDamage.creativeDonorAllowed(donor);
            if(!creativeDonor) {
                if(donor.getHealth()<=CbcGcBloodDrawDamage.MIN_HEALTH) return reject(user,"health");
                boolean damage=CbcGcSyringeSkill.shouldDamage(CbcGcSyringeSkill.count(user),world.random);
                if(damage ? !CbcGcBloodDrawDamage.apply(user,target,donor) : !CbcGcBloodDrawDamage.painlessAllowed(user,donor))
                    return reject(user,"damage_denied");
            }
            var type=BuiltInRegistries.ENTITY_TYPE.getKey(donor.getType());
            String name=donor.getName().getString(); if(name.length()>256) name=name.substring(0,256);
            long wallTime=System.currentTimeMillis();
            var infections=net.mcreator.cbcgc.bio.CbcGcInfections.list(donor,wallTime);
            var genomeTypes=new java.util.HashMap<java.util.UUID,String>();
            for(var infection:infections) {
                String config=infection.blueprint().config();
                int start="chassis=genome:".length(),end=config.indexOf(',',start);
                if(config.startsWith("chassis=genome:") && end>start)genomeTypes.put(infection.strainId(),config.substring(start,end));
            }
            var snapshot=donor instanceof net.minecraft.server.level.ServerPlayer
                    ? java.util.Optional.of(net.mcreator.cbcgc.bio.CbcGcImmuneData.get(world).captureQuantified(donor.getUUID(),
                        infections,genomeTypes,Math.max(0,wallTime),Math.max(0,world.getServer().overworld().getDayTime())))
                    : java.util.Optional.<java.util.UUID>empty();
            var blood=new CbcGcBloodSample(type,donor.getUUID(),name,bloodColor(donor),Math.max(0,now),snapshot);
            ItemStack filled=held.copyWithCount(1);
            filled.set(CbcGcModDataComponents.BLOOD_SAMPLE,blood); filled.set(DataComponents.MAX_STACK_SIZE,1);
            net.mcreator.cbcgc.bio.CbcGcSyringePathogens.draw(user,donor,filled,wallTime);
            // Transfer a real syringe in creative too. Never duplicate the remaining empty stack.
            held.shrink(1);
            if(held.isEmpty()) user.setItemInHand(hand,filled);
            else if(!user.getInventory().add(filled)) user.drop(filled,false);
            CbcGcBloodSampling.mark(donor);
            CbcGcSyringeSkill.completed(user,donor);
            user.getCooldowns().addCooldown(this,USE_COOLDOWN); user.getInventory().setChanged();
            world.playSound(null,donor.getX(),donor.getY(),donor.getZ(),SoundEvents.BOTTLE_FILL,SoundSource.PLAYERS,.6F,1.3F);
        }
        return InteractionResult.sidedSuccess(user.level().isClientSide);
    }
    private InteractionResult injectMedicine(Player user,Entity target,ItemStack held) {
        var medicine=CbcGcInjection.get(held);
        var dose=CbcGcImmuneDose.get(held);
        if((medicine==null)==(dose==null))return InteractionResult.FAIL;
        if(!(target instanceof Player patient) || !patient.isAlive() || patient.isSpectator() || patient.isRemoved()
                || !user.isAlive() || user.isSpectator() || user.level()!=target.level() || held.getCount()!=1
                || user.getCooldowns().isOnCooldown(this) || sample(held)!=null || !CbcGcSyringePathogens.contents(held).isEmpty()
                || patient!=user && (!user.canInteractWithEntity(patient,0) || !user.hasLineOfSight(patient)))return InteractionResult.FAIL;
        if(patient instanceof ServerPlayer server) {
            var world=server.serverLevel();
            if(patient!=user && (!world.mayInteract(user,patient.blockPosition()) || !world.getServer().isPvpAllowed()
                    || !user.canHarmPlayer(patient) || !CbcGcBloodDrawDamage.painlessAllowed(user,patient)))return InteractionResult.FAIL;
            // Same action and cost even when the patient has no matching symptoms.
            held.remove(CbcGcModDataComponents.INJECTION);
            held.remove(CbcGcModDataComponents.IMMUNE_DOSE);
            user.getCooldowns().addCooldown(this,USE_COOLDOWN);
            user.getInventory().setChanged();
            if(dose!=null)dose.apply(server);else medicine.apply(server);
        }
        return InteractionResult.sidedSuccess(user.level().isClientSide);
    }
    private InteractionResult reject(Player player,String reason) {
        if(!player.level().isClientSide) player.displayClientMessage(Component.translatable("message.cbc_gc.syringe."+reason),true);
        return InteractionResult.FAIL;
    }
    @Override public InteractionResult interactLivingEntity(ItemStack stack,Player user,LivingEntity target,InteractionHand hand) { return draw(user,target,hand); }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        var held=player.getItemInHand(hand);
        if(CbcGcInjection.loaded(held)) {
            if(!player.isShiftKeyDown())return InteractionResultHolder.pass(held);
            return new InteractionResultHolder<>(draw(player,player,hand),held);
        }
        var other=player.getItemInHand(hand==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND);
        if(other.getItem() instanceof CbcGcAmpouleItem || other.getItem() instanceof CbcGcImmuneAmpouleItem) {
            if(!held.is(this) || held.getCount()!=1 || CbcGcSyringePathogens.filled(held) || player.isSpectator()
                    || !player.isAlive() || player.getCooldowns().isOnCooldown(this))return InteractionResultHolder.fail(held);
            var dose=CbcGcImmuneDose.get(other);
            if(other.getItem() instanceof CbcGcImmuneAmpouleItem && (dose==null ||
                    dose.vaccine()!=other.is(CbcGcModItems.VACCINE_AMPOULE)))return InteractionResultHolder.fail(held);
            if(!level.isClientSide) {
                if(other.getItem() instanceof CbcGcAmpouleItem ampoule)held.set(CbcGcModDataComponents.INJECTION,ampoule.medicine);
                else held.set(CbcGcModDataComponents.IMMUNE_DOSE,dose);
                if(!player.isCreative() || dose!=null)other.shrink(1);
                player.getInventory().setChanged();
                level.playSound(null,player.blockPosition(),SoundEvents.BOTTLE_FILL,SoundSource.PLAYERS,.6F,1.3F);
            }
            return InteractionResultHolder.sidedSuccess(held,level.isClientSide);
        }
        if(net.mcreator.cbcgc.bio.CbcGcSyringePathogens.pourIntoTube(player,hand))return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
        if(net.mcreator.cbcgc.bio.CbcGcSyringePathogens.fillFromTube(player,hand))return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
        if(!player.isShiftKeyDown()) return InteractionResultHolder.pass(player.getItemInHand(hand));
        var result=draw(player,player,hand);
        return new InteractionResultHolder<>(result,player.getItemInHand(hand));
    }
    @Override public Component getName(ItemStack stack) {
        var dose=CbcGcImmuneDose.get(stack);
        if(dose!=null)return Component.translatable("item.cbc_gc.syringe.medicine",
                Component.translatable(dose.vaccine()?"lab.cbc_gc.vaccine":"lab.cbc_gc.serum"));
        var medicine=CbcGcInjection.get(stack);
        if(medicine!=null)return Component.translatable("item.cbc_gc.syringe.medicine",Component.translatable("item.cbc_gc."+medicine.id));
        if(sample(stack)!=null)return Component.translatable("item.cbc_gc.syringe.filled");
        return !net.mcreator.cbcgc.bio.CbcGcSyringePathogens.contents(stack).isEmpty()?Component.translatable("item.cbc_gc.syringe.pathogen"):super.getName(stack);
    }
    @Override public InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        if(CbcGcInjection.loaded(context.getItemInHand()))return InteractionResult.PASS;
        var player=context.getPlayer();if(player!=null && player.isShiftKeyDown() && net.mcreator.cbcgc.bio.CbcGcSyringePathogens.filled(context.getItemInHand())) {
            if(!context.getLevel().isClientSide)net.mcreator.cbcgc.bio.CbcGcSyringePathogens.empty(context.getItemInHand());
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        }
        return InteractionResult.PASS;
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> tooltip,TooltipFlag flag) {
        var dose=CbcGcImmuneDose.get(stack);
        if(dose!=null) {
            tooltip.add(dose.label());
            tooltip.add(Component.translatable("tooltip.cbc_gc.syringe.inject_medicine").withStyle(ChatFormatting.GRAY));
            return;
        }
        var medicine=CbcGcInjection.get(stack);
        if(medicine!=null) {
            tooltip.add(Component.translatable("treatment.cbc_gc.injection."+medicine.id));
            tooltip.add(Component.translatable("tooltip.cbc_gc.syringe.inject_medicine").withStyle(ChatFormatting.GRAY));
            return;
        }
        var blood=sample(stack);
        tooltip.add(Component.translatable("tooltip.cbc_gc.syringe.pathogens"));
        if(blood==null && !net.mcreator.cbcgc.bio.CbcGcSyringePathogens.filled(stack)) {
            tooltip.add(Component.translatable("tooltip.cbc_gc.syringe.draw").withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.cbc_gc.syringe.load_medicine").withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.cbc_gc.syringe.damage").withStyle(ChatFormatting.DARK_RED));
            tooltip.add(Component.translatable("tooltip.cbc_gc.syringe.limits").withStyle(ChatFormatting.DARK_GRAY));
        }
        else if(blood!=null) {
            tooltip.add(Component.translatable("tooltip.cbc_gc.syringe.donor",Component.literal(blood.donorName())).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.cbc_gc.syringe.type",Component.translatable("entity."+blood.donorType().getNamespace()+"."+blood.donorType().getPath().replace('/','.'))).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.cbc_gc.syringe.sealed").withStyle(ChatFormatting.DARK_GRAY));
            if(flag.isAdvanced()) tooltip.add(Component.literal(blood.donorType()+" / "+blood.donor()).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
