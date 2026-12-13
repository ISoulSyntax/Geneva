package net.mcreator.cbcgc.client;

import com.mojang.math.Axis;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.config.CbcGcFlameClientConfig;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.network.CbcGcFlameJetPayload;
import net.mcreator.cbcgc.network.CbcGcFlameAimPayload;
import net.mcreator.cbcgc.network.CbcGcFlamePathPayload;
import net.mcreator.cbcgc.network.CbcGcFlameSettingsPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import net.mcreator.cbcgc.weapon.CbcGcFlameVisualProfile;
import net.mcreator.cbcgc.weapon.CbcGcFlamethrower;
import net.mcreator.cbcgc.weapon.CbcGcFlameFlow;
import net.mcreator.cbcgc.particle.CbcGcFlameParticle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

@EventBusSubscriber(modid=CbcGcMod.MODID,value=Dist.CLIENT)
public final class CbcGcFlameClient {
    private static final java.util.Map<Integer,JetSound> SOUNDS=new java.util.HashMap<>();
    private static final java.util.Map<Integer,Emitter> EMITTERS=new java.util.HashMap<>();
    private static final java.util.Map<net.minecraft.core.BlockPos,Emitter> STANDS=new java.util.HashMap<>();
    private static final java.util.Map<net.minecraft.core.BlockPos,JetSound> STAND_SOUNDS=new java.util.HashMap<>();
    private static java.util.Collection<Emitter> emitters() {
        var result=new java.util.ArrayList<Emitter>(EMITTERS.values()); result.addAll(STANDS.values()); return result;
    }
    private static Emitter preview;
    static void clearPreview() { preview=null; }
    private static boolean extendedPackets;
    private static int aimRate=40;
    private static double nextAim=Double.NaN;
    private static long aimSequence;
    public static void settings(CbcGcFlameSettingsPayload settings) {
        extendedPackets=settings.extended(); aimRate=Math.max(20,Math.min(80,settings.rate()));
        nextAim=Double.NaN; EMITTERS.clear();
    }
    public static void acceptStand(net.mcreator.cbcgc.network.CbcGcFlameStandPayload packet) {
        var mc=Minecraft.getInstance();
        if(!packet.active()) {
            STANDS.remove(packet.pos()); var sound=STAND_SOUNDS.remove(packet.pos()); if(sound!=null) sound.cancel(); return;
        }
        if(mc.level==null || mc.player==null || !Float.isFinite(packet.pressure()) || packet.pressure()<0 || packet.pressure()>1
                || !Double.isFinite(packet.start().lengthSqr()) || !Double.isFinite(packet.end().lengthSqr())
                || packet.start().distanceToSqr(packet.end())>CbcGcFlamethrower.RANGE*CbcGcFlamethrower.RANGE+.1
                || packet.start().distanceToSqr(net.mcreator.cbcgc.bio.CbcGcBioSpace.world(mc.level,mc.player.position()))>40*40
                || !(mc.level.getBlockEntity(packet.pos()) instanceof net.mcreator.cbcgc.block.entity.CbcGcFlameStandBlockEntity stand)
                || packet.start().distanceToSqr(stand.muzzle())>5) return;
        Emitter emitter=STANDS.computeIfAbsent(packet.pos(),pos->new Emitter(pos));
        emitter.last=mc.level.getGameTime(); emitter.pressure=packet.pressure(); emitter.standOrigin=packet.start();
        emitter.standDirection=packet.end().subtract(packet.start()).normalize();
        emitter.serverPath=java.util.List.of(packet.start(),packet.end()); emitter.serverPathLength=packet.start().distanceTo(packet.end());
        JetSound sound=STAND_SOUNDS.get(packet.pos());
        if(sound==null || sound.isStopped()) {
            sound=new JetSound(packet.pos(),packet.start()); STAND_SOUNDS.put(packet.pos(),sound); mc.getSoundManager().play(sound);
        }
        sound.last=mc.level.getGameTime(); sound.pressure=packet.pressure();
    }
    public static void accept(CbcGcFlameJetPayload packet) {
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null || !Float.isFinite(packet.pressure())) return;
        var owner=mc.level.getEntity(packet.owner());
        if(owner==null || packet.start().distanceToSqr(packet.end())>Math.pow(CbcGcFlamethrower.RANGE+.5,2)
                || net.mcreator.cbcgc.bio.CbcGcBioSpace.distanceSquared(mc.player,owner)>40*40) return;
        Emitter emitter=touch(packet.owner(),packet.pressure());
        if(emitter!=null) emitter.serverPath=null;
    }
    public static void acceptPath(CbcGcFlamePathPayload packet) {
        var mc=Minecraft.getInstance();
        if(!extendedPackets || mc.level==null || mc.player==null || !Float.isFinite(packet.pressure())) return;
        for(Vec3 point:packet.points()) if(!Double.isFinite(point.x) || !Double.isFinite(point.y) || !Double.isFinite(point.z)) return;
        Emitter emitter=touch(packet.owner(),packet.pressure());
        if(emitter!=null) {
            emitter.serverPath=packet.points(); emitter.serverPathLength=0;
            for(int i=1;i<packet.points().size();i++) emitter.serverPathLength+=packet.points().get(i).distanceTo(packet.points().get(i-1));
        }
    }
    private static Emitter touch(int owner,float pressure) {
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null || mc.level.getEntity(owner)==null
                || net.mcreator.cbcgc.bio.CbcGcBioSpace.distanceSquared(mc.player,mc.level.getEntity(owner))>40*40) return null;
        JetSound sound=SOUNDS.get(owner);
        if(sound==null || sound.isStopped()) {
            sound=new JetSound(owner); SOUNDS.put(owner,sound);
            mc.getSoundManager().play(sound);
        }
        sound.last=mc.level.getGameTime(); sound.pressure=pressure;
        Emitter emitter=EMITTERS.computeIfAbsent(owner,Emitter::new);
        emitter.last=mc.level.getGameTime(); emitter.pressure=pressure;
        return emitter;
    }
    private static void sendAim(double now) {
        var mc=Minecraft.getInstance();
        if(!extendedPackets || !mc.player.isUsingItem() || !mc.player.getUseItem().is(CbcGcModItems.FLAMETHROWER.get())
                || mc.player.getTicksUsingItem()<net.mcreator.cbcgc.item.CbcGcFlamethrowerItem.WARMUP) {
            nextAim=Double.NaN; return;
        }
        double interval=20D/aimRate;
        if(Double.isNaN(nextAim) || nextAim-now>2 || now-nextAim>2) nextAim=now;
        if(now+1e-6<nextAim) return;
        PacketDistributor.sendToServer(new CbcGcFlameAimPayload(++aimSequence,
                net.minecraft.util.Mth.wrapDegrees(mc.player.getYRot()),mc.player.getXRot()));
        nextAim=Math.max(nextAim+interval,now+.001);
    }

    // Simulation belongs to a frame, not a world-render pass. Iris may repeat or
    // omit world stages for shadows/particle scheduling; neither may stop firing.
    @SubscribeEvent public static void renderFlow(RenderFrameEvent.Pre event) {
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null || mc.isPaused()) return;
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(true);
        double now=mc.level.getGameTime()+partial;
        if(CbcGcFlameTest.active()!=null) {
            // Local particle-only scene. No touch(), sounds, aim payloads or fire().
            if(preview==null || preview.level!=mc.level) preview=new Emitter(mc.player.getId(),true);
            preview.pressure=1; preview.last=mc.level.getGameTime(); preview.frame(now,partial);
        } else { clearPreview(); sendAim(now); }
        EMITTERS.values().removeIf(emitter->!emitter.frame(now,partial));
        STANDS.values().removeIf(emitter->!emitter.frame(now,partial));
    }

    @SubscribeEvent public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null || preview!=null && preview.level!=mc.level) clearPreview();
        if(mc.getConnection()==null) { extendedPackets=false; nextAim=Double.NaN; aimSequence=0; }
        SOUNDS.values().removeIf(sound->{
            if(mc.level==null || mc.level!=sound.level) { sound.cancel(); return true; }
            return sound.isStopped();
        });
        STAND_SOUNDS.values().removeIf(sound->{
            if(mc.level==null || mc.level!=sound.level) { sound.cancel(); return true; }
            return sound.isStopped();
        });
        EMITTERS.values().removeIf(emitter->mc.level==null || emitter.level!=mc.level
                || mc.level.getGameTime()-emitter.last>4);
        STANDS.entrySet().removeIf(entry->mc.level==null || entry.getValue().level!=mc.level
                || mc.level.getGameTime()-entry.getValue().last>4
                || !(mc.level.getBlockEntity(entry.getKey()) instanceof net.mcreator.cbcgc.block.entity.CbcGcFlameStandBlockEntity));
        var lights=new java.util.ArrayList<Vec3>();
        if(CbcGcFlameClientConfig.DYNAMIC_LIGHT.get() && mc.level!=null) {
            if(preview!=null && CbcGcFlameTest.active()!=null) {
                for(double along:new double[]{.05,.3,.6,.9}) {
                    var point=preview.previous==null ? null : preview.point(along,mc.level.getGameTime(),mc.player);
                    if(point!=null) lights.add(point.center);
                }
            }
            for(var emitter:emitters()) {
                var owner=emitter.context();
                if(owner==null || emitter.previous==null) continue;
                for(double along:new double[]{.05,.3,.6,.9}) {
                    var point=emitter.point(along,mc.level.getGameTime(),owner);
                    if(point!=null) lights.add(point.center);
                }
                if(lights.size()>=32) break;
            }
        }
        CbcGcFlameLight.update(mc.level,lights);
    }
    /** Bounded world-space samples shared with the heat post effect. */
    static java.util.List<Vec3> heatPoints() {
        var points=new java.util.ArrayList<Vec3>();
        var mc=Minecraft.getInstance();
        if(mc.level==null) return points;
        if(preview!=null && preview.previous!=null && CbcGcFlameTest.active()!=null) {
            for(double along:new double[]{.15,.4,.65,.9}) {
                var point=preview.point(along,preview.previous.time(),mc.player);
                if(point!=null) points.add(point.center.add(0,.22,0));
            }
        }
        for(var emitter:emitters()) {
            var owner=emitter.context();
            if(owner==null || emitter.previous==null) continue;
            for(double along:new double[]{.15,.4,.65,.9}) {
                var point=emitter.point(along,emitter.previous.time(),owner);
                if(point!=null) points.add(point.center.add(0,.22,0));
                if(points.size()>=8) return points;
            }
        }
        return points;
    }
    private static float firing() {
        var mc=Minecraft.getInstance();
        if(mc.player==null) return 0;
        JetSound sound=SOUNDS.get(mc.player.getId());
        return sound==null || sound.isStopped() ? 0 : sound.gain;
    }
    @SubscribeEvent public static void hand(RenderHandEvent event) {
        var mc=Minecraft.getInstance();
        if(mc.player==null) return;
        if(event.getHand()==InteractionHand.OFF_HAND && mc.player.getMainHandItem().is(CbcGcModItems.FLAMETHROWER.get())) {
            event.setCanceled(true); return;
        }
        if(!event.getItemStack().is(CbcGcModItems.FLAMETHROWER.get())) return;
        double time=mc.player.tickCount+event.getPartialTick();
        float power=firing();
        event.getPoseStack().translate(Math.sin(time*.12)*.006,Math.cos(time*.17)*.006-power*.025,
                power*(.035+.006*Math.sin(time*2.8)));
        event.getPoseStack().mulPose(Axis.XP.rotationDegrees(power*(1.2F+(float)Math.sin(time*2.1)*.35F)));
        event.getPoseStack().mulPose(Axis.ZP.rotationDegrees((float)Math.sin(time*.1)*.35F));
    }
    @SubscribeEvent public static void camera(ViewportEvent.ComputeCameraAngles event) {
        if(!CbcGcFlameClientConfig.CAMERA_SHAKE.get()) return;
        float power=firing();
        double time=Minecraft.getInstance().level==null ? 0 : Minecraft.getInstance().level.getGameTime()+event.getPartialTick();
        event.setPitch(event.getPitch()+(float)Math.sin(time*2.6)*.1F*power);
        event.setRoll(event.getRoll()+(float)Math.sin(time*2.2)*.12F*power);
    }

    private static final class Emitter {
        final int ownerId;
        final boolean previewOnly;
        net.minecraft.core.BlockPos stand;
        Vec3 standOrigin=Vec3.ZERO,standDirection=new Vec3(0,0,-1);
        final net.minecraft.client.multiplayer.ClientLevel level;
        final CbcGcFlameFlow.History history=new CbcGcFlameFlow.History();
        final CbcGcFlameFlow.Budget flames=new CbcGcFlameFlow.Budget();
        final CbcGcFlameFlow.Budget smoke=new CbcGcFlameFlow.Budget();
        final CbcGcFlameFlow.Budget embers=new CbcGcFlameFlow.Budget();
        CbcGcFlameFlow.Pose previous;
        double next;
        long last,sequence;
        float pressure;
        java.util.List<Vec3> serverPath;
        double serverPathLength;
        Emitter(int owner) { this(owner,false); }
        Emitter(int owner,boolean previewOnly) { ownerId=owner; this.previewOnly=previewOnly; level=Minecraft.getInstance().level; }
        Emitter(net.minecraft.core.BlockPos pos) { this(-1,false); stand=pos.immutable(); }
        net.minecraft.world.entity.Entity context() { return stand==null ? level.getEntity(ownerId) : Minecraft.getInstance().player; }

        boolean frame(double now,float partial) {
            var mc=Minecraft.getInstance();
            var owner=context();
            if(mc.level!=level || owner==null || !owner.isAlive() || !previewOnly && level.getGameTime()-last>4) return false;
            if(stand==null && !previewOnly && owner==mc.player && (!mc.player.isUsingItem()
                    || !mc.player.getUseItem().is(CbcGcModItems.FLAMETHROWER.get()))) return false;
            // Высокий FPS не добавляет ни частиц, ни лишних трассировок направления.
            if(previous!=null && now>=previous.time() && next>now+1e-6) return true;
            Vec3 eye=stand==null ? owner.getEyePosition(partial) : standOrigin;
            Vec3 direction=stand==null ? owner==mc.player ? owner.getLookAngle() : owner.getViewVector(partial) : standDirection;
            if(stand==null && net.mcreator.cbcgc.bio.CbcGcBioSpace.physics()) {
                var pose=CbcGcFlameFlow.worldPose(level,now,eye,direction,0);
                eye=pose.eye();direction=pose.direction();
            }
            double reach=previewOnly ? 8 : 2+(CbcGcFlamethrower.RANGE-2)*Math.max(0,Math.min(1,pressure));
            double length=serverPathLength;
            if(serverPath==null) {
                var hit=level.clip(new ClipContext(eye,eye.add(direction.scale(reach)),ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,owner));
                length=eye.distanceTo(net.mcreator.cbcgc.bio.CbcGcBioSpace.physics()
                        ?net.mcreator.cbcgc.compat.CbcGcSableBioCompat.hitWorld(level,hit):hit.getLocation());
            }
            var current=new CbcGcFlameFlow.Pose(now,eye,direction,length);
            if(previous==null || now<previous.time() || now-previous.time()>8 || eye.distanceToSqr(previous.eye())>64) {
                history.clear(); previous=current; next=now;
            }
            double density=CbcGcFlameClientConfig.PARTICLES.get();
            if(mc.options.particles().get()==net.minecraft.client.ParticleStatus.MINIMAL) density*=.4;
            int steps=0;
            while(next<=now+1e-6 && steps++<CbcGcFlameFlow.MAX_STEPS_PER_FRAME) {
                var sample=CbcGcFlameFlow.interpolate(previous,current,next);
                history.add(sample);
                emit(sample,owner,density);
                next+=CbcGcFlameFlow.STEP_TICKS;
            }
            // После лага не воспроизводим накопленные секунды струй одним кадром.
            if(next<=now) { next=now+CbcGcFlameFlow.STEP_TICKS; history.add(current); }
            previous=current;
            return true;
        }

        private record Point(Vec3 center,Vec3 direction,double length) { }
        private Point point(double along,double time,net.minecraft.world.entity.Entity owner) {
            if(serverPath!=null) {
                double index=Math.max(0,Math.min(1,along))*(serverPath.size()-1);
                int i=Math.min(serverPath.size()-2,(int)index);
                Vec3 a=serverPath.get(i), b=serverPath.get(i+1);
                Vec3 center=a.lerp(b,index-i);
                if(level.clip(new ClipContext(a,center,ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,owner))
                        .getType()!=HitResult.Type.MISS) return null;
                return new Point(center,b.subtract(a).normalize(),serverPathLength);
            }
            var pose=history.sample(time-CbcGcFlameFlow.travelDelay(along));
            Vec3 direction=pose.direction();
            Vec3 right=direction.cross(new Vec3(0,1,0)).normalize();
            double side=owner instanceof net.minecraft.world.entity.LivingEntity living
                    && living.getMainArm()==net.minecraft.world.entity.HumanoidArm.LEFT ? -1 : 1;
            Vec3 origin=pose.eye().add(direction.scale(1.4)).add(right.scale(.23*side)).add(0,-.24,0);
            if(level.clip(new ClipContext(pose.eye(),origin,ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,owner))
                    .getType()!=HitResult.Type.MISS) origin=pose.eye();
            Vec3 end=pose.eye().add(direction.scale(pose.length()));
            Vec3 center=origin.lerp(end,along);
            // История направления не даёт огню пройти сквозь закрывшуюся дверь/стену.
            if(level.clip(new ClipContext(pose.eye(),center,ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,owner))
                    .getType()!=HitResult.Type.MISS) return null;
            return new Point(center,direction,origin.distanceTo(end));
        }

        private void emit(CbcGcFlameFlow.Pose current,net.minecraft.world.entity.Entity owner,double density) {
            var mc=Minecraft.getInstance();
            boolean vanilla=CbcGcFlameTest.vanillaParticles();
            var random=level.random;
            double share=CbcGcFlameFlow.STEP_TICKS/2;
            int count=flames.take(CbcGcFlameVisualProfile.flameCount(density)*share);
            for(int i=0;i<count;i++) {
                // Низкодисперсная последовательность распределяет малые порции по
                // длине, вместо очередной полной прямой "спицы" на каждом пакете.
                long number=sequence++;
                double along=(number*.6180339887498949+random.nextDouble()*.07)%1;
                Point point=point(along,current.time(),owner);
                if(point==null) continue;
                boolean core=(number&1)==0;
                double spread=CbcGcFlameVisualProfile.spread(along,point.length)*(core ? .35 : 1);
                Vec3 position=point.center.add(random.nextGaussian()*spread,random.nextGaussian()*spread,random.nextGaussian()*spread);
                if(level.clip(new ClipContext(point.center,position,ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,owner))
                        .getType()!=HitResult.Type.MISS) position=point.center;
                Vec3 velocity=point.direction.scale(.18+pressure*.12);
                net.minecraft.core.particles.ParticleOptions type=vanilla ? net.minecraft.core.particles.ParticleTypes.FLAME
                        : core ? CbcGcModParticles.FIRE_CORE.get() : CbcGcModParticles.FIRE_WISP.get();
                var particle=mc.particleEngine.createParticle(type,
                        position.x,position.y,position.z,velocity.x,velocity.y+.018,velocity.z);
                if(particle instanceof CbcGcFlameParticle flame) flame.streamPosition(along);
                else if(particle!=null && vanilla) {
                    particle.setLifetime(CbcGcFlameFlow.flameLifetime(along,core));
                    particle.scale(core ? .7F : 1.1F);
                }
            }
            int soot=smoke.take(CbcGcFlameVisualProfile.smokeCount(density)*share);
            for(int i=0;i<soot;i++) {
                Point point=point(.78+random.nextDouble()*.2,current.time(),owner);
                if(point==null || point.length<2.5) continue;
                Vec3 at=point.center.add(random.nextGaussian()*.15,.3+random.nextDouble()*.18,random.nextGaussian()*.15);
                if(level.clip(new ClipContext(point.center,at,ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,owner))
                        .getType()!=HitResult.Type.MISS) at=point.center;
                level.addParticle(vanilla ? net.minecraft.core.particles.ParticleTypes.SMOKE : CbcGcModParticles.FIRE_SMOKE.get(),at.x,at.y,at.z,
                        point.direction.x*.09,.045+point.direction.y*.09,point.direction.z*.09);
            }
            int sparks=embers.take(CbcGcFlameVisualProfile.emberCount(density)*share);
            if(sparks>0) {
                Vec3 start=current.eye(), direction=current.direction(); double reach=current.length()+.03;
                if(serverPath!=null) {
                    start=serverPath.get(serverPath.size()-2);
                    Vec3 end=serverPath.get(serverPath.size()-1);
                    direction=end.subtract(start).normalize(); reach=start.distanceTo(end)+.03;
                }
                var hit=level.clip(new ClipContext(start,start.add(direction.scale(reach)),
                        ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,owner));
                if(hit.getType()==HitResult.Type.BLOCK) for(int i=0;i<sparks;i++) {
                    Vec3 at=(net.mcreator.cbcgc.bio.CbcGcBioSpace.physics()
                            ?net.mcreator.cbcgc.compat.CbcGcSableBioCompat.hitWorld(level,hit):hit.getLocation()).subtract(direction.scale(.07));
                    level.addParticle(vanilla ? net.minecraft.core.particles.ParticleTypes.SMALL_FLAME : CbcGcModParticles.FIRE_EMBER.get(),at.x,at.y,at.z,
                            random.nextGaussian()*.13,.08+random.nextDouble()*.1,random.nextGaussian()*.13);
                    // Visual splash only: travel sideways along the struck surface,
                    // while the server's blocked path and damage remain unchanged.
                    Vec3 localNormal=Vec3.atLowerCornerOf(hit.getDirection().getNormal());
                    Vec3 normal=localNormal;
                    if(net.mcreator.cbcgc.bio.CbcGcBioSpace.physics()) {
                        var shifted=new net.minecraft.world.phys.BlockHitResult(hit.getLocation().add(localNormal),hit.getDirection(),hit.getBlockPos(),hit.isInside());
                        normal=net.mcreator.cbcgc.compat.CbcGcSableBioCompat.hitWorld(level,shifted)
                                .subtract(net.mcreator.cbcgc.compat.CbcGcSableBioCompat.hitWorld(level,hit)).normalize();
                    }
                    Vec3 tangent=direction.subtract(normal.scale(direction.dot(normal))).normalize();
                    if(tangent.lengthSqr()<.01)tangent=normal.cross(new Vec3(0,1,0)).normalize();
                    if(tangent.lengthSqr()<.01)tangent=new Vec3(1,0,0);
                    double sign=(i&1)==0?1:-1;
                    Vec3 velocity=tangent.scale(sign*.12).add(normal.scale(.05));
                    level.addParticle(vanilla?net.minecraft.core.particles.ParticleTypes.FLAME:CbcGcModParticles.FIRE_WISP.get(),
                            at.x,at.y,at.z,velocity.x,velocity.y,velocity.z);
                }
            }
        }
    }

    private static final class JetSound extends AbstractTickableSoundInstance {
        final int owner;
        final net.minecraft.core.BlockPos stand;
        final net.minecraft.client.multiplayer.ClientLevel level;
        long last;
        float gain,pressure;
        JetSound(int owner) { this(owner,null); }
        JetSound(net.minecraft.core.BlockPos pos,Vec3 origin) { this(-1,pos); x=origin.x; y=origin.y; z=origin.z; }
        private JetSound(int owner,net.minecraft.core.BlockPos stand) {
            super(CbcGcModSounds.FT_ROAR.get(),stand==null ? SoundSource.PLAYERS : SoundSource.BLOCKS,RandomSource.create());
            this.owner=owner; this.stand=stand; level=Minecraft.getInstance().level; last=level.getGameTime();
            looping=true; volume=.01F; delay=0;
        }
        void cancel() { stop(); }
        @Override public void tick() {
            var entity=level.getEntity(owner);
            boolean source=stand==null ? entity!=null && entity.isAlive()
                    : level.getBlockEntity(stand) instanceof net.mcreator.cbcgc.block.entity.CbcGcFlameStandBlockEntity;
            boolean running=Minecraft.getInstance().level==level && source && level.getGameTime()-last<=4;
            gain=running ? Math.min(1,gain+.2F) : gain*.65F;
            volume=gain*.9F; pitch=.72F+pressure*.14F;
            if(stand==null && entity!=null) { x=entity.getX(); y=entity.getEyeY(); z=entity.getZ(); }
            if(stand!=null && running && STANDS.get(stand) instanceof Emitter emitter) {
                var at=emitter.standOrigin;
                x=at.x; y=at.y; z=at.z;
            }
            if(!running && gain<.015F) stop();
        }
    }
    private CbcGcFlameClient() { }
}
