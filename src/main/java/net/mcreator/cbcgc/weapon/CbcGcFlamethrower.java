package net.mcreator.cbcgc.weapon;

import net.mcreator.cbcgc.fluid.CbcGcCwaFluids;
import net.mcreator.cbcgc.fluid.CbcGcIgnitionReactions;
import net.mcreator.cbcgc.damage.CbcGcDamageTypes;
import net.mcreator.cbcgc.init.CbcGcModSounds;
import net.mcreator.cbcgc.network.CbcGcFlameJetPayload;
import net.mcreator.cbcgc.network.CbcGcFlamePathPayload;
import net.mcreator.cbcgc.config.CbcGcFlamethrowerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CbcGcFlamethrower {
    public static final double RANGE=16;
    public static BlockHitResult trace(Player player,float pressure) {
        var pose=CbcGcFlameFlow.worldPose(player.level(),0,player.getEyePosition(),player.getLookAngle(),2+(RANGE-2)*pressure);
        return player.level().clip(new ClipContext(pose.eye(),pose.eye().add(pose.direction().scale(pose.length())),
                ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,player));
    }
    public static boolean inside(Vec3 point,Vec3 start,Vec3 end) {
        Vec3 delta=end.subtract(start);
        double length=delta.length();
        if(length<.01) return false;
        double along=point.subtract(start).dot(delta.scale(1/length));
        if(along<0 || along>length+.3) return false;
        return point.distanceToSqr(start.add(delta.scale(Math.min(1,along/length))))<Math.pow(.25+along*.095,2);
    }
    public static void fire(Player player,ItemStack stack,float pressure) {
        if(!(player.level() instanceof ServerLevel level)) return;
        Vec3 start=net.mcreator.cbcgc.bio.CbcGcBioSpace.world(level,player.getEyePosition());
        var path=CbcGcFlameServerFlow.path(player,pressure);
        // Never leave clients displaying the previous path when a mixed-frame history is rejected.
        if(path!=null && !path.bounded(start))path=null;
        if(path!=null) {
            PacketDistributor.sendToPlayersNear(level,null,start.x,start.y,start.z,40,
                    new CbcGcFlamePathPayload(player.getId(),pressure,path.points()));
        } else {
            BlockHitResult hit=trace(player,pressure);
            Vec3 end=CbcGcFlameServerFlow.worldHit(player,hit);
            path=straightPath(start,end,hit);
            if(!path.bounded(start)) {
                // Fail closed geometrically, but refresh the client instead of freezing the old jet.
                end=start;
                hit=BlockHitResult.miss(start,player.getDirection(),BlockPos.containing(start));
                path=straightPath(start,end,hit);
            }
            if(player.tickCount%2==0) PacketDistributor.sendToPlayersNear(level,null,start.x,start.y,start.z,40,
                    new CbcGcFlameJetPayload(player.getId(),start,end,pressure,hit.getType()==HitResult.Type.BLOCK));
        }
        firePath(player,stack,pressure,path);
    }
    public static CbcGcFlameServerFlow.Path straightPath(Vec3 start,Vec3 end,BlockHitResult hit) {
        var points=new java.util.ArrayList<Vec3>(); var segments=new java.util.ArrayList<CbcGcFlameServerFlow.Segment>();
        points.add(start);
        for(int i=1;i<=8;i++) {
            Vec3 a=start.lerp(end,(i-1)/8D), b=start.lerp(end,i/8D);
            points.add(b); segments.add(new CbcGcFlameServerFlow.Segment(a,b,start,.25+start.distanceTo(b)*.095));
        }
        return new CbcGcFlameServerFlow.Path(points,segments,java.util.List.of(hit));
    }
    /** Shared authoritative impact/damage rules for handheld and mounted weapons. No visual packets here. */
    public static void firePath(Player player,ItemStack stack,float pressure,CbcGcFlameServerFlow.Path path) {
        if(!(player.level() instanceof ServerLevel level)) return;
        if(path==null || !path.bounded(net.mcreator.cbcgc.bio.CbcGcBioSpace.world(level,player.getEyePosition())))return;
        var ignited=new java.util.HashSet<BlockPos>();
        for(var hit:path.hits()) if(hit.getType()==HitResult.Type.BLOCK && ignited.add(hit.getBlockPos())) {
            CbcGcFlameCharring.contact(player,stack,hit);
            igniteImpact(player,stack,hit);
        }
        if(player.tickCount%CbcGcFlamethrowerConfig.interval()!=0 && player.tickCount%5!=0) return;
        for(LivingEntity target:level.getEntitiesOfClass(LivingEntity.class,path.bounds(),
                e->e!=player && e.isAlive() && !e.isSpectator())) {
            if(target instanceof Player other) {
                boolean ownStand=player instanceof CbcGcFlameStandActor actor && actor.isOwner(other);
                // Standing in your own machine is a self-hazard, not PvP or team friendly fire.
                if(!ownStand && (!level.getServer().isPvpAllowed() || !player.canHarmPlayer(other))) continue;
            }
            if(!path.touches(player,target.getBoundingBox())) continue;
            CbcGcCwaFluids.apply(target,CbcGcCwaFluids.agent("napalm"),true,CbcGcCwaFluids.Exposure.CONTACT,5);
            applyDirectDamage(player,target,pressure);
        }
    }

    /** Один урон на цель за интервал, независимо от числа сегментов/пакетов. */
    public static boolean applyDirectDamage(Player player,LivingEntity target,float pressure) {
        if(!(player.level() instanceof ServerLevel level) || target.level()!=level
                || player.tickCount%CbcGcFlamethrowerConfig.interval()!=0 || CbcGcFlamethrowerConfig.damage()<=0) return false;
        if(target.hasEffect(MobEffects.FIRE_RESISTANCE) && level.random.nextFloat()>=.3F) return false;
        float damage=CbcGcFlamethrowerConfig.damage()*Math.max(0,Math.min(1,pressure));
        float before=target.getHealth()+target.getAbsorptionAmount();
        var type=level.registryAccess()
                .registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                .getHolderOrThrow(CbcGcDamageTypes.FLAME_JET);
        boolean ownStand=player instanceof CbcGcFlameStandActor actor && target instanceof Player other && actor.isOwner(other);
        // ServerPlayer.hurt applies a second PvP/team gate for player sources. An
        // owner's own trap uses environmental damage, without bypassing invulnerability.
        var source=ownStand ? new net.minecraft.world.damagesource.DamageSource(type)
                : new net.minecraft.world.damagesource.DamageSource(type,player);
        if(damage<=0 || !target.hurt(source,damage)) return false;
        if(target.getHealth()+target.getAbsorptionAmount()>=before) return false;
        int wear=CbcGcFlamethrowerConfig.armorDamage();
        if(wear>0) for(var slot:new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD,
                net.minecraft.world.entity.EquipmentSlot.CHEST,net.minecraft.world.entity.EquipmentSlot.LEGS,net.minecraft.world.entity.EquipmentSlot.FEET}) {
            ItemStack armor=target.getItemBySlot(slot);
            if(armor.isDamageableItem()) armor.hurtAndBreak(wear,target,slot);
        }
        return true;
    }

    /** Горючий блок загорается в первый рабочий тик попадания, не раз в полсекунды. */
    public static boolean igniteImpact(Player player,ItemStack stack,BlockHitResult hit) {
        if(!(player.level() instanceof ServerLevel level)) return false;
        if(hit.getType()==HitResult.Type.BLOCK && level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)
                && level.mayInteract(player,hit.getBlockPos()) && player.mayUseItemAt(hit.getBlockPos(),hit.getDirection(),stack)) {
            CbcGcIgnitionReactions.igniteIfSelfIgniting(level,hit.getBlockPos());
            BlockPos pos=hit.getBlockPos().relative(hit.getDirection());
            boolean flammable=level.getBlockState(hit.getBlockPos()).isFlammable(level,hit.getBlockPos(),hit.getDirection());
            if((flammable || player.tickCount%10==0) && level.isEmptyBlock(pos) && level.mayInteract(player,pos)
                    && player.mayUseItemAt(pos,hit.getDirection(),stack)) {
                var fire=Blocks.FIRE.defaultBlockState();
                if(fire.canSurvive(level,pos)) {
                    var snapshot=net.neoforged.neoforge.common.util.BlockSnapshot.create(level.dimension(),level,pos);
                    level.setBlock(pos,fire,3);
                    if(net.neoforged.neoforge.event.EventHooks.onBlockPlace(player,snapshot,hit.getDirection())) snapshot.restore();
                    else {
                        level.playSound(null,pos,CbcGcModSounds.FT_IMPACT.get(),net.minecraft.sounds.SoundSource.BLOCKS,.5F,1);
                        return true;
                    }
                }
            }
        }
        return false;
    }
    private CbcGcFlamethrower() { }
}
