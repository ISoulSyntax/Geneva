package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.CbcGcAnimatedSymptoms;
import net.mcreator.cbcgc.bio.CbcGcSymptomAnimation;
import net.mcreator.cbcgc.network.CbcGcAnimatedSymptomPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Per-entity animations/sound for both the affected player and everyone tracking them. */
@EventBusSubscriber(modid=CbcGcMod.MODID,value=Dist.CLIENT)
public final class CbcGcAnimatedSymptomClient {
    private static final java.util.Map<java.util.UUID,java.util.Map<String,Attack>> ACTIVE=new java.util.HashMap<>();
    private static net.minecraft.client.multiplayer.ClientLevel world;
    public static final class Attack {
        final CbcGcAnimatedSymptomPayload state;
        int remaining;
        VomitSound sound;
        Attack(CbcGcAnimatedSymptomPayload state){this.state=state; remaining=state.remaining();}
        public float yaw(){return state.yaw();}
        public float pitch(){return state.pitch();}
        public float intro(float partial){return CbcGcSymptomAnimation.intro(state.symptom(),state.total()-remaining+partial);}
        public CbcGcSymptomAnimation.Pose pose(float partial){return CbcGcSymptomAnimation.pose(state.symptom(),state.level(),state.total()-remaining+partial);}
    }
    private static final class VomitSound extends AbstractTickableSoundInstance {
        final LivingEntity owner;
        VomitSound(LivingEntity owner) {
            super(net.mcreator.cbcgc.init.CbcGcModSounds.SYMPTOM_VOMITING.get(),net.minecraft.sounds.SoundSource.PLAYERS,SoundInstance.createUnseededRandom());
            this.owner=owner; looping=true; delay=0; volume=.7F; pitch=1;
            x=owner.getX(); y=owner.getEyeY(); z=owner.getZ();
        }
        @Override public void tick() {
            if(!owner.isAlive() || owner.isRemoved() || attack(owner,"vomiting")==null) {stop(); return;}
            x=owner.getX(); y=owner.getEyeY(); z=owner.getZ();
        }
    }
    private static void stop(Attack a){if(a.sound!=null) Minecraft.getInstance().getSoundManager().stop(a.sound);}
    private static void clear() {
        for(var states:ACTIVE.values()) for(var a:states.values()) stop(a);
        ACTIVE.clear(); world=Minecraft.getInstance().level;
    }
    public static void accept(CbcGcAnimatedSymptomPayload p) {
        var mc=Minecraft.getInstance();
        if(world!=mc.level) clear();
        if(mc.level==null || !CbcGcAnimatedSymptoms.IDS.contains(p.symptom()) || p.level()<1 || p.level()>5
                || p.total()!=CbcGcAnimatedSymptoms.duration(p.symptom(),p.level()) || p.remaining()<0 || p.remaining()>p.total()
                || !Float.isFinite(p.yaw()) || !Float.isFinite(p.pitch())) return;
        var states=ACTIVE.computeIfAbsent(p.entityUuid(),key->new java.util.HashMap<>());
        var previous=states.remove(p.symptom()); if(previous!=null) stop(previous);
        if(p.remaining()>0) states.put(p.symptom(),new Attack(p));
        if(states.isEmpty()) ACTIVE.remove(p.entityUuid());
    }
    public static Attack attack(LivingEntity entity,String id) {
        if(entity==null || !entity.isAlive() || entity.level()!=world) return null;
        var states=ACTIVE.get(entity.getUUID());
        var a=states==null?null:states.get(id);
        return a!=null && a.remaining>0 && a.state.entityId()==entity.getId()?a:null;
    }
    public static Attack lock() {
        var p=Minecraft.getInstance().player;
        var a=attack(p,"unconsciousness"); return a!=null?a:attack(p,"vomiting");
    }
    public static boolean locked(){return lock()!=null;}
    public static Attack primary(LivingEntity entity) {
        for(String id:new String[]{"unconsciousness","vomiting","convulsions"}) {
            var a=attack(entity,id); if(a!=null) return a;
        }
        return null;
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        var mc=Minecraft.getInstance();
        if(mc.level!=world || mc.player==null) {clear(); return;}
        if(mc.isPaused()) return;
        var entities=ACTIVE.values().iterator();
        while(entities.hasNext()) {
            var states=entities.next(); var iterator=states.values().iterator();
            while(iterator.hasNext()) {
                var a=iterator.next();
                var found=world.getEntity(a.state.entityId());
                if(!(found instanceof LivingEntity entity) || !entity.isAlive() || !entity.getUUID().equals(a.state.entityUuid()) || a.remaining<=1) {
                    stop(a); iterator.remove(); continue;
                }
                a.remaining--;
                if(a.state.symptom().equals("vomiting")) {
                    if(a.sound==null) {a.sound=new VomitSound(entity); mc.getSoundManager().play(a.sound);}
                    if(a.intro(0)>=1 && a.remaining%2==0) {
                        var direction=net.minecraft.world.phys.Vec3.directionFromRotation(35,entity.getYRot());
                        var mouth=entity.position().add(0,entity.getBbHeight()*.65,0).add(direction.scale(.35));
                        for(int n=0;n<3;n++) world.addParticle(new net.minecraft.core.particles.DustParticleOptions(
                                new org.joml.Vector3f(.45F,.52F,.12F),.7F),mouth.x+(Math.random()-.5)*.08,mouth.y,mouth.z,
                                direction.x*.2,-.12,direction.z*.2);
                    }
                }
            }
            if(states.isEmpty()) entities.remove();
        }
        var lock=lock();
        if(lock!=null) {
            mc.player.setYRot(lock.yaw()); mc.player.setXRot(lock.pitch());
            mc.player.yRotO=lock.yaw(); mc.player.xRotO=lock.pitch();
        }
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST) public static void camera(ViewportEvent.ComputeCameraAngles e) {
        var p=Minecraft.getInstance().player; var a=primary(p);
        if(a==null || CbcGcSymptomClient.paralyzed()) return;
        var pose=a.pose((float)e.getPartialTick());
        if(attack(p,"unconsciousness")!=null) {e.setYaw(a.yaw()); e.setPitch(a.pitch()); e.setRoll(0);}
        else {
            if(a.state.symptom().equals("vomiting")) e.setPitch(e.getPitch()+pose.bodyPitch());
            e.setRoll(e.getRoll()+pose.cameraRoll());
        }
    }
    private CbcGcAnimatedSymptomClient() { }
}
