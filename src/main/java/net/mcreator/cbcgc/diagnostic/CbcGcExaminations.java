package net.mcreator.cbcgc.diagnostic;

import java.util.*;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.CbcGcInfections;
import net.mcreator.cbcgc.bio.CbcGcTreatment;
import net.mcreator.cbcgc.item.CbcGcDiagnosticItem;
import net.mcreator.cbcgc.network.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Consent-bound, transient server examinations. No changes to syringes or disease progression. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcExaminations {
    private static final Map<MinecraftServer,Map<UUID,Session>> SERVERS=new WeakHashMap<>();
    private static final String TEMPERATURE="cbc_gc_temperature",FEVER_UNTIL="cbc_gc_fever_remaining",FEVER_TARGET="cbc_gc_fever_target";
    public static final class Session {
        final UUID id=UUID.randomUUID(),doctor,patient,tool;
        final ServerPlayer doctorPlayer,patientPlayer;
        final int kind;final InteractionHand hand;
        final long requestedAt;
        boolean active;int elapsed;long doctorSeen,patientSeen,lastTap=-100,lastPrint=-100;
        Vec3 doctorPos,patientPos;
        Session(ServerPlayer d,ServerPlayer p,InteractionHand hand,int kind,UUID tool) {
            doctor=d.getUUID();patient=p.getUUID();this.hand=hand;this.kind=kind;this.tool=tool;
            doctorPlayer=d;patientPlayer=p;
            requestedAt=d.server.getTickCount();
            doctorPos=d.position();patientPos=p.position();doctorSeen=patientSeen=requestedAt;
        }
        public UUID id(){return id;}
        public boolean active(){return active;}
    }
    private static Map<UUID,Session> sessions(MinecraftServer server){return SERVERS.computeIfAbsent(server,s->new HashMap<>());}
    public static Session current(ServerPlayer player) {
        for(var s:sessions(player.server).values())if(s.doctor.equals(player.getUUID()) || s.patient.equals(player.getUUID()))return s;
        return null;
    }
    private static boolean usable(ServerPlayer p){return p!=null && p.isAlive() && !p.isSpectator() && !p.isSleeping();}
    private static boolean nearby(ServerPlayer d,ServerPlayer p){return usable(d) && usable(p) && d.level()==p.level() && d.distanceToSqr(p)<=25 && d.hasLineOfSight(p);}
    private static boolean stationary(ServerPlayer p){return p.onGround() && !p.isPassenger() && !p.isSprinting() && !p.onClimbable();}
    private static ItemStack held(Session s,ServerPlayer doctor) {
        var stack=doctor.getItemInHand(s.hand);var tag=CbcGcDiagnosticItem.data(stack);
        return stack.getItem() instanceof CbcGcDiagnosticItem item && item.kind()==s.kind
                && tag.hasUUID("Id") && tag.getUUID("Id").equals(s.tool)?stack:ItemStack.EMPTY;
    }
    public static void request(ServerPlayer doctor,ServerPlayer patient,InteractionHand hand,int kind) {
        if(!doctor.server.isSameThread() || !DiagnosticRules.validKind(kind) || !nearby(doctor,patient))return;
        if(kind==0 && CbcGcUnderarmThermometer.wearing(patient)) {
            if(doctor==patient)CbcGcUnderarmThermometer.retrieve(patient);
            return;
        }
        var existing=current(doctor);
        if(existing!=null) {
            send(existing,doctor,existing.active?1:0,
                    existing.active && existing.kind==1 && existing.doctor.equals(doctor.getUUID())
                            ?breathing(existing.patientPlayer):0,-1);
            return;
        }
        if(current(patient)!=null){message(doctor,"busy");return;}
        var stack=doctor.getItemInHand(hand);
        if(!(stack.getItem() instanceof CbcGcDiagnosticItem item) || item.kind()!=kind)return;
        if(kind!=0 && (!stationary(doctor) || !stationary(patient))){message(doctor,"stand");return;}
        var data=CbcGcDiagnosticItem.data(stack);
        if(!data.hasUUID("Id")){data.putUUID("Id",UUID.randomUUID());CbcGcDiagnosticItem.write(stack,data);}
        var s=new Session(doctor,patient,hand,kind,data.getUUID("Id"));sessions(doctor.server).put(s.id,s);
        if(doctor==patient)start(s,doctor,patient);
        else {send(s,doctor,0,0,-1);send(s,patient,0,0,-1);}
    }
    private static void start(Session s,ServerPlayer doctor,ServerPlayer patient) {
        if(!nearby(doctor,patient) || (s.kind!=0 && (!stationary(doctor)||!stationary(patient))) || held(s,doctor).isEmpty()) {
            finish(doctor.server,s,false);return;
        }
        if(s.kind==0) {
            CbcGcUnderarmThermometer.place(doctor,patient,s.hand);
            // Only the consent dialog is a session. Wearing never occupies a hand or locks either player's activities.
            finish(doctor.server,s,false);return;
        }
        s.active=true;s.elapsed=0;s.doctorPos=doctor.position();s.patientPos=patient.position();
        s.doctorSeen=s.patientSeen=doctor.server.getTickCount();
        send(s,doctor,1,breathing(patient),-1);if(doctor!=patient)send(s,patient,1,0,-1);
    }
    public static void action(ServerPlayer player,CbcGcExaminationActionPayload p) {
        var s=sessions(player.server).get(p.session());
        if(s==null || (!s.doctor.equals(player.getUUID()) && !s.patient.equals(player.getUUID())))return;
        long now=player.server.getTickCount();
        var doctor=s.doctorPlayer;var patient=s.patientPlayer;
        if(p.action()==CbcGcExaminationActionPayload.CANCEL){finish(player.server,s,false);return;}
        if(!s.active) {
            if(now-s.requestedAt>=600){finish(player.server,s,false);return;}
            if(p.action()==CbcGcExaminationActionPayload.ACCEPT && player.getUUID().equals(s.patient)) {
                if(!nearby(doctor,patient))finish(player.server,s,false);
                else start(s,doctor,patient);
            }
            return;
        }
        if(player.getUUID().equals(s.doctor))s.doctorSeen=now;
        if(player.getUUID().equals(s.patient))s.patientSeen=now;
        if(p.action()==5)return; // UI keepalive, not an observation or permission to create output.
        if(!player.getUUID().equals(s.doctor) || !validActive(s,doctor,patient))return;
        if(p.action()==CbcGcExaminationActionPayload.PRINT && s.kind!=0 && now-s.lastPrint>=10) {
            s.lastPrint=now;
            for(int i=0;i<doctor.getInventory().getContainerSize();i++) {
                var paper=doctor.getInventory().getItem(i);
                // Never consume an existing report or a paper carrying drawings.
                if(CbcGcDiagnosticReports.blankPaper(paper)) {
                    paper.shrink(1);
                    var report=CbcGcDiagnosticReports.get(doctor.serverLevel()).issue(patient,doctor,s.kind,0);
                    var result=CbcGcDiagnosticReports.paper(report);
                    if(!doctor.getInventory().add(result))doctor.drop(result,false);
                    doctor.getInventory().setChanged();return;
                }
            }
            message(doctor,"need_paper");
        }
        if(s.kind==2 && (p.action()==3 || p.action()==4) && now-s.lastTap>=16) {
            s.lastTap=now;int side=p.action()-3;
            send(s,doctor,3,reflex(patient,side),side);
        }
    }
    private static boolean validActive(Session s,ServerPlayer doctor,ServerPlayer patient) {
        if(!usable(doctor) || !usable(patient))return false;
        return nearby(doctor,patient) && stationary(doctor) && stationary(patient) && !held(s,doctor).isEmpty()
                && doctor.position().distanceToSqr(s.doctorPos)<.000004 && patient.position().distanceToSqr(s.patientPos)<.000004;
    }
    public static void finish(MinecraftServer server,Session s,boolean completed) {
        if(sessions(server).remove(s.id)==null)return;
        var doctor=s.doctorPlayer;var patient=s.patientPlayer;
        if(doctor!=null)send(s,doctor,2,0,-1);
        if(patient!=null && patient!=doctor)send(s,patient,2,0,-1);
        if(completed && patient!=null)message(patient,"complete");
    }
    private static void send(Session s,ServerPlayer p,int stage,int observation,int side) {
        var doctor=s.doctorPlayer;var patient=s.patientPlayer;
        boolean examiner=p.getUUID().equals(s.doctor);
        PacketDistributor.sendToPlayer(p,new CbcGcExaminationStatePayload(s.id,s.kind,stage,examiner,
                patient==null?"":patient.getGameProfile().getName(),doctor==null?"":doctor.getGameProfile().getName(),
                s.elapsed,examiner?observation:0,examiner?side:-1));
    }
    private static void message(ServerPlayer p,String key){p.displayClientMessage(Component.translatable("diagnostic.cbc_gc."+key),true);}
    /** Observe the host-local developed symptom, not a concealed installed module or a lucky attack roll. */
    private static int module(ServerPlayer p,String id) {
        return CbcGcInfections.list(p,System.currentTimeMillis()).stream()
                .filter(i->!net.mcreator.cbcgc.bio.CbcGcImmuneData.symptomsSuppressed(p,i.strainId()))
                .mapToInt(i->i.symptomLevel(id,net.mcreator.cbcgc.bio.CbcGcImmuneData.protection(p,i.strainId()))).max().orElse(0);
    }
    private static int breathing(ServerPlayer p) {
        int respiratory=module(p,"respiratory_distress");
        return DiagnosticRules.breathingObservation(module(p,"cough"),respiratory);
    }
    private static int reflex(ServerPlayer p,int side) {
        int neuro=module(p,"neurological_syndrome");
        if(module(p,"paralysis")>0)return 5;
        if(neuro>0)return side==0?34:neuro>=3?9:34;
        if(module(p,"convulsions")>0)return 32;
        if(module(p,"coordination_loss")>0)return 9;
        return 20;
    }
    public static void fever(net.minecraft.world.entity.LivingEntity entity,int level,int ticks) {
        if(entity.level().isClientSide)return;
        entity.getPersistentData().putInt(FEVER_UNTIL,ticks);
        entity.getPersistentData().putDouble(FEVER_TARGET,37.5+level*.35);
    }
    private static void advanceTemperature(ServerPlayer p) {
        var tag=p.getPersistentData();
        int remaining=tag.getInt(FEVER_UNTIL);
        double target=temperatureTarget(p,remaining>0?tag.getDouble(FEVER_TARGET):36.6);
        if(remaining>0)tag.putInt(FEVER_UNTIL,Math.max(0,remaining-20));
        double old=tag.contains(TEMPERATURE)?tag.getDouble(TEMPERATURE):36.6;
        tag.putDouble(TEMPERATURE,DiagnosticRules.approachTemperature(old,target));
    }
    public static double temperatureTarget(ServerPlayer p,double target) {
        if(CbcGcTreatment.active(p,CbcGcTreatment.Aid.PARACETAMOL))return Math.max(36.6,target-1.5);
        if(CbcGcTreatment.active(p,CbcGcTreatment.Aid.ASPIRIN))
            target=Math.max(36.6,target-1);
        return target;
    }
    public static int temperatureReading(ServerPlayer p) {
        return (int)Math.round((p.getPersistentData().contains(TEMPERATURE)?p.getPersistentData().getDouble(TEMPERATURE):36.6)*10);
    }
    public static void reduceCurrentFever(ServerPlayer p) {
        var tag=p.getPersistentData();
        double current=tag.getDouble(TEMPERATURE);
        if(current>36.6)tag.putDouble(TEMPERATURE,Math.max(36.6,current-1.5));
    }
    @SubscribeEvent public static void jump(net.neoforged.neoforge.event.entity.living.LivingEvent.LivingJumpEvent event) {
        if(event.getEntity() instanceof ServerPlayer p && !p.isPassenger() && CbcGcUnderarmThermometer.wearing(p))
            CbcGcUnderarmThermometer.drop(p);
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        tickServer(event.getServer());
    }
    public static void tickServer(MinecraftServer server) {
        long now=server.getTickCount();
        if(now%20==0)for(var p:server.getPlayerList().getPlayers())advanceTemperature(p);
        for(var s:new ArrayList<>(sessions(server).values())) {
            var d=s.doctorPlayer;var p=s.patientPlayer;
            if(!usable(d)||!usable(p)){finish(server,s,false);continue;}
            if(!s.active) {if(now-s.requestedAt>=600 || !nearby(d,p)||held(s,d).isEmpty())finish(server,s,false);continue;}
            if(!validActive(s,d,p) || (s.kind!=0 && (now-s.doctorSeen>100 || now-s.patientSeen>100))) {finish(server,s,false);continue;}
            if(s.kind==1 && now%20==0)send(s,d,4,breathing(p),-1);
            s.doctorPos=d.position();s.patientPos=p.position();
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if(event.getEntity() instanceof ServerPlayer p) {var s=current(p);if(s!=null)finish(p.server,s,false);}
    }
    @SubscribeEvent public static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event){SERVERS.remove(event.getServer());}
    private CbcGcExaminations(){}
}
