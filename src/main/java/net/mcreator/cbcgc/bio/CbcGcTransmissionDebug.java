package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.config.CbcGcBioConfig;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Observation only, except the explicitly requested, permission-gated incubation skip. No rolls/timers are simulated. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcTransmissionDebug {
    public static final String TARGET="cbc_gc_transmission_debug_target";
    public static boolean holding(LivingEntity entity) {
        return entity.getMainHandItem().is(CbcGcModItems.TRANSMISSION_DEBUG) || entity.getOffhandItem().is(CbcGcModItems.TRANSMISSION_DEBUG);
    }
    public static LivingEntity watched(ServerPlayer viewer) {
        var data=viewer.getPersistentData();
        if(data.hasUUID(TARGET) && viewer.serverLevel().getEntity(data.getUUID(TARGET)) instanceof LivingEntity living && living.isAlive())return living;
        return viewer;
    }
    public static net.minecraft.network.chat.MutableComponent text(String key,Object... args){return Component.translatable("debug.cbc_gc.transmission."+key,args);}
    private static String number(double value){return String.format(java.util.Locale.ROOT,"%.1f",value);}
    private static String shortId(java.util.UUID id){return id.toString().substring(0,8);}
    public static Component eligibility(LivingEntity target) {
        if(!target.isAlive())return text("dead");
        if(target.isSpectator())return text("spectator");
        if(target instanceof ServerPlayer p && p.isCreative())return text("creative");
        if(target instanceof ServerPlayer && !CbcGcBioConfig.transmitPlayers())return text("disabled");
        return text("eligible");
    }
    /** Read the lazy-decayed dose without modifying exposure or triggering a chance roll. */
    public static double dose(LivingEntity target,java.util.UUID strain,long tick) {
        var state=target.getPersistentData().getCompound(CbcGcTransmission.KEY).getCompound(strain.toString());
        return Math.max(0,Math.min(100,state.getDouble("dose"))-Math.max(0,tick-state.getLong("time"))/20.0);
    }
    public static long cooldown(LivingEntity target,java.util.UUID strain,CbcGcTransmission.Route route,long tick) {
        var state=target.getPersistentData().getCompound(CbcGcTransmission.KEY).getCompound(strain.toString());
        return Math.max(state.contains("route_"+route.name())?Math.max(0,state.getLong("route_"+route.name())+CbcGcTransmission.cooldownTicks(route)-tick):0,
                state.contains("any")?Math.max(0,state.getLong("any")+300-tick):0);
    }
    public static Component symptomTimer(CbcGcInfection infection,long now) {
        var phase=infection.snapshot(now).phase();
        if(phase!=CbcGcDiseaseCourse.Phase.ACTIVE)return text("paused",phase(infection,now));
        return text("seconds",number(infection.onlineTicksUntilCheck()/20.0));
    }
    private static Component phase(CbcGcInfection infection,long now) {
        return Component.translatable("bio.cbc_gc.phase."+infection.snapshot(now).phase().name().toLowerCase(java.util.Locale.ROOT));
    }
    /** Estimate only: assumes the current exposure conditions persist. */
    public static double airEta(double exposure,long cooldownTicks,int viewerTickCount,double multiplier) {
        long nextSample=20-Math.floorMod(viewerTickCount,20);
        double incoming=10*multiplier;
        double firstDose=Math.min(100,Math.max(0,exposure-nextSample/20.0)+incoming);
        long thresholdTick=nextSample+Math.max(0,(long)Math.ceil((100-firstDose)/(incoming-1)))*20;
        long cooldownTick=nextSample+Math.max(0,(long)Math.ceil((cooldownTicks-nextSample)/20.0))*20;
        return Math.max(thresholdTick,cooldownTick)/20.0;
    }
    public static Component airStatus(ServerPlayer viewer,LivingEntity source,CbcGcInfection infection,long tick,long now) {
        if(!CbcGcTransmission.recipient(viewer))return eligibility(viewer);
        if(CbcGcTransmission.has(viewer,infection.strainId(),now))return text("already");
        int rank=infection.blueprint().level("air_transmission");if(rank==0)return text("no_air");
        if(!CbcGcTransmission.contagious(infection,now))return text("not_contagious");
        if(source==viewer)return text("self_source");
        int radius=CbcGcTransmission.airRadius(rank);
        if(CbcGcBioSpace.distanceSquared(source,viewer)>radius*radius)return text("out_of_range",radius);
        if(!CbcGcBioEnvironment.visible(viewer.serverLevel(),source.getEyePosition(),viewer.getEyePosition(),viewer))return text("wall");
        double protection=CbcGcBioProtection.multiplier(viewer,CbcGcTransmission.Route.AIR);
        if(protection==0)return text("protected");
        double exposure=dose(viewer,infection.strainId(),tick);long cd=cooldown(viewer,infection.strainId(),CbcGcTransmission.Route.AIR,tick);
        // Ambient cadence uses the recipient's real tickCount. Estimate assumes continued unobstructed exposure.
        double eta=airEta(exposure,cd,viewer.tickCount,CbcGcUvLight.airMultiplier(viewer,tick,now));
        return text("air_ready",number(exposure),number(CbcGcTransmission.chance(CbcGcTransmission.Route.AIR,rank)*100*protection
                *CbcGcImmuneData.infectionMultiplier(viewer,infection.strainId())),number(cd/20.0),number(eta),radius);
    }
    public static void report(ServerPlayer viewer,LivingEntity target) {
        long now=System.currentTimeMillis(),tick=CbcGcTransmission.clock(viewer);
        viewer.sendSystemMessage(text("header",target.getDisplayName(),eligibility(viewer)).withStyle(ChatFormatting.AQUA));
        viewer.sendSystemMessage(text("environment",number(Math.sqrt(CbcGcBioSpace.distanceSquared(target,viewer))),CbcGcBioConfig.airRadius(),
                CbcGcBioEnvironment.visible(viewer.serverLevel(),target.getEyePosition(),viewer.getEyePosition(),viewer),
                number(CbcGcBioProtection.multiplier(viewer,CbcGcTransmission.Route.AIR)),CbcGcBioConfig.transmitPlayers()));
        var infections=CbcGcInfections.list(target,now);
        if(infections.isEmpty())viewer.sendSystemMessage(text("empty"));
        for(var infection:infections) {
            long elapsed=infection.onlineAgeMillis();
            viewer.sendSystemMessage(text("strain",shortId(infection.strainId()),phase(infection,now),
                    number(Math.max(0,infection.incubationMillis()-elapsed)/1000.0),
                    number(Math.max(0,infection.incubationMillis()+infection.latencyMillis()-elapsed)/1000.0),symptomTimer(infection,now)));
            viewer.sendSystemMessage(text("air_line",airStatus(viewer,target,infection,tick,now)));
            var modules=Component.empty();
            for(var module:CbcGcPathogenModules.MVP) {
                int rank=infection.blueprint().level(module.id());if(rank>0)modules.append(Component.translatable(module.translationKey())).append(" "+rank+"; ");
            }
            viewer.sendSystemMessage(text("modules",modules));
            for(var route:CbcGcTransmission.Route.values())viewer.sendSystemMessage(text("route",Component.translatable("module.cbc_gc."+route.module),
                    infection.blueprint().level(route.module),number(dose(viewer,infection.strainId(),tick)),
                    number(cooldown(viewer,infection.strainId(),route,tick)/20.0),number(CbcGcBioProtection.multiplier(viewer,route))));
        }
        viewer.sendSystemMessage(text("self",CbcGcInfections.list(viewer,now).size()));
    }
    private static void interact(PlayerInteractEvent.EntityInteract event) {
        if(!event.getItemStack().is(CbcGcModItems.TRANSMISSION_DEBUG) || !(event.getTarget() instanceof LivingEntity target))return;
        if(event.getEntity() instanceof ServerPlayer viewer)select(viewer,target,event.getHand());
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));event.setCanceled(true);
    }
    public static void select(ServerPlayer viewer,LivingEntity target,InteractionHand hand) {
        if(!viewer.getItemInHand(hand).is(CbcGcModItems.TRANSMISSION_DEBUG) || !viewer.isAlive() || viewer.isSpectator()
                || target.level()!=viewer.level() || !target.isAlive() || !viewer.canInteractWithEntity(target,0))return;
        // Specific + generic interaction packets must not replay the same selection/report.
        long tick=CbcGcTransmission.clock(viewer);var data=viewer.getPersistentData();
        if(data.contains("cbc_gc_debug_select_tick") && data.getLong("cbc_gc_debug_select_tick")==tick)return;
        data.putLong("cbc_gc_debug_select_tick",tick);data.putUUID(TARGET,target.getUUID());
        if(viewer.hasPermissions(2) || viewer.isCreative())
            viewer.sendSystemMessage(text("skipped",CbcGcInfections.debugFinishIncubation(target,System.currentTimeMillis()),target.getDisplayName()));
        else viewer.sendSystemMessage(text("permission"));
        report(viewer,target);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void entity(PlayerInteractEvent.EntityInteract e){interact(e);}
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void specific(PlayerInteractEvent.EntityInteractSpecific e) {
        if(!e.getItemStack().is(CbcGcModItems.TRANSMISSION_DEBUG) || !(e.getTarget() instanceof LivingEntity target))return;
        if(e.getEntity() instanceof ServerPlayer viewer)select(viewer,target,e.getHand());
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));e.setCanceled(true);
    }
    @SubscribeEvent public static void tick(net.neoforged.neoforge.event.tick.EntityTickEvent.Post e) {
        if(!(e.getEntity() instanceof ServerPlayer viewer) || !holding(viewer) || viewer.tickCount%10!=0)return;
        var target=watched(viewer);long now=System.currentTimeMillis(),tick=CbcGcTransmission.clock(viewer);
        var infections=CbcGcInfections.list(target,now);
        Component detail=infections.isEmpty()?text("empty"):text("hud_strain",shortId(infections.getFirst().strainId()),
                symptomTimer(infections.getFirst(),now),airStatus(viewer,target,infections.getFirst(),tick,now),infections.size());
        viewer.displayClientMessage(text("hud",target.getDisplayName(),detail,eligibility(viewer)),true);
    }
    public static boolean observes(ServerPlayer viewer,LivingEntity subject) {
        return holding(viewer) && (viewer==subject || watched(viewer)==subject);
    }
    private static void notify(ServerPlayer viewer,Component message,boolean success) {
        viewer.sendSystemMessage(message.copy().withStyle(success?ChatFormatting.GREEN:ChatFormatting.YELLOW));
        viewer.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP,SoundSource.PLAYERS,.45F,success?1.5F:.65F);
    }
    public static void roll(LivingEntity target,CbcGcBioTrace trace,String route,double chance,double roll,CbcGcTransmission.Result result) {
        if(!(target.level() instanceof ServerLevel level))return;
        for(var viewer:level.players())if(observes(viewer,target))notify(viewer,text("roll",target.getDisplayName(),shortId(trace.strain()),
                Component.translatable(route.equals("direct")?"debug.cbc_gc.transmission.direct":"module.cbc_gc."+route),number(roll*100),number(chance*100),
                text("result."+result.name().toLowerCase(java.util.Locale.ROOT))),result==CbcGcTransmission.Result.ADDED);
    }
    @SubscribeEvent public static void symptoms(CbcGcSymptomCheckEvent e) {
        if(!(e.entity().level() instanceof ServerLevel level))return;
        for(var viewer:level.players())if(observes(viewer,e.entity()))notify(viewer,text("symptom_check",e.entity().getDisplayName(),shortId(e.infection().strainId()),CbcGcInfection.CHECK_INTERVAL_TICKS/20),false);
    }
    private CbcGcTransmissionDebug() { }
}
