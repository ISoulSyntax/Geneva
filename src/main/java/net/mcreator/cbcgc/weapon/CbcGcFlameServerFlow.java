package net.mcreator.cbcgc.weapon;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.config.CbcGcFlamethrowerConfig;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.item.CbcGcFlamethrowerItem;
import net.mcreator.cbcgc.network.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

/** Направление приходит с клиента, позиции/стены/сегменты/попадания — только с сервера. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcFlameServerFlow {
    private static final Map<UUID,State> STATES=new HashMap<>();
    private static final class State {
        final ServerLevel level;
        final ItemStack weapon;
        final CbcGcFlameFlow.History history=new CbcGcFlameFlow.History();
        long lastPacket=Long.MIN_VALUE;
        final RateLimiter limiter=new RateLimiter();
        State(ServerPlayer player) { level=player.serverLevel(); weapon=player.getUseItem(); }
    }
    public static final class RateLimiter {
        private long tick=Long.MIN_VALUE,window=Long.MIN_VALUE,sequence=-1;
        private int perTick,perWindow;
        public boolean accept(long incoming,long now,int rate) {
            if(incoming<=0 || incoming<=sequence) return false;
            if(tick!=now) { tick=now; perTick=0; }
            if(window==Long.MIN_VALUE || now<window || now-window>=20) { window=now; perWindow=0; }
            if(perTick>=(rate+19)/20 || perWindow>=rate) return false;
            sequence=incoming; perTick++; perWindow++;
            return true;
        }
        public int acceptedThisTick() { return perTick; }
    }
    public static boolean active(Player player) {
        return !player.isRemoved() && player.isAlive() && !player.isSpectator() && player.isUsingItem()
                && player.getUsedItemHand()==net.minecraft.world.InteractionHand.MAIN_HAND
                && player.getUseItem().is(CbcGcModItems.FLAMETHROWER.get())
                && player.getOffhandItem().isEmpty() && !player.isInWaterOrBubble()
                && player.getTicksUsingItem()>=CbcGcFlamethrowerItem.WARMUP
                && CbcGcFlamethrowerItem.heat(player.getUseItem())<CbcGcFlamethrowerItem.MAX_HEAT
                && (player.isCreative() || CbcGcFlamethrowerItem.fuel(player.getUseItem())>=CbcGcFlamethrowerItem.COST_PER_TICK);
    }
    public static boolean valid(CbcGcFlameAimPayload p) {
        return p.sequence()>0 && Float.isFinite(p.yaw()) && Float.isFinite(p.pitch())
                && p.yaw()>=-180 && p.yaw()<=180 && p.pitch()>=-90 && p.pitch()<=90;
    }
    public static boolean accept(ServerPlayer player,CbcGcFlameAimPayload payload) {
        if(!CbcGcFlamethrowerConfig.extended() || !valid(payload) || !active(player)) return false;
        State state=STATES.get(player.getUUID());
        if(state==null || state.level!=player.level() || state.weapon!=player.getUseItem()) {
            state=new State(player); STATES.put(player.getUUID(),state);
        }
        long now=player.level().getGameTime();
        int perTick=(CbcGcFlamethrowerConfig.rate()+19)/20;
        if(!state.limiter.accept(payload.sequence(),now,CbcGcFlamethrowerConfig.rate())) return false;
        state.lastPacket=now;
        Vec3 direction=Vec3.directionFromRotation(payload.pitch(),payload.yaw());
        double pressure=Math.min(1,(player.getTicksUsingItem()-CbcGcFlamethrowerItem.WARMUP+1)/12D);
        var pose=CbcGcFlameFlow.worldPose(player.level(),now-1+state.limiter.acceptedThisTick()/(double)perTick,
                player.getEyePosition(),direction,2+(CbcGcFlamethrower.RANGE-2)*pressure);
        if(state.history.size()>0 && state.history.sample(now).eye().distanceToSqr(pose.eye())>64) state.history.clear();
        state.history.add(pose);
        return true;
    }

    public record Segment(Vec3 start,Vec3 end,Vec3 origin,double radius) {
        public boolean touches(AABB box) {
            AABB expanded=box.inflate(radius);
            return expanded.contains(start) || expanded.contains(end) || expanded.clip(start,end).isPresent();
        }
        public Vec3 contact(AABB box) {
            Vec3 delta=end.subtract(start);
            double t=delta.lengthSqr()<1e-8 ? 0 : Math.max(0,Math.min(1,box.getCenter().subtract(start).dot(delta)/delta.lengthSqr()));
            Vec3 closest=start.add(delta.scale(t));
            return new Vec3(Math.max(box.minX,Math.min(box.maxX,closest.x)),Math.max(box.minY,Math.min(box.maxY,closest.y)),
                    Math.max(box.minZ,Math.min(box.maxZ,closest.z)));
        }
    }
    public record Path(List<Vec3> points,List<Segment> segments,List<BlockHitResult> hits) {
        public Path { points=List.copyOf(points); segments=List.copyOf(segments); hits=List.copyOf(hits); }
        /** Reject broken or mixed-frame trajectories before any world query or block interaction. */
        public boolean bounded(Vec3 anchor) {
            if(anchor==null || !finite(anchor) || points.isEmpty() || points.size()>129 || segments.size()>128 || hits.size()>128)return false;
            double max=2*CbcGcFlamethrower.RANGE+12;
            for(var p:points)if(!near(anchor,p,max))return false;
            for(var segment:segments)if(!near(anchor,segment.start,max) || !near(anchor,segment.end,max)
                    || !near(anchor,segment.origin,max) || !Double.isFinite(segment.radius) || segment.radius<0 || segment.radius>max)return false;
            return true;
        }
        private static boolean finite(Vec3 p) { return p!=null && Double.isFinite(p.x) && Double.isFinite(p.y) && Double.isFinite(p.z); }
        private static boolean near(Vec3 anchor,Vec3 p,double max) { return finite(p) && anchor.distanceToSqr(p)<=max*max; }
        public AABB bounds() {
            AABB bounds=new AABB(points.get(0),points.get(0));
            for(Vec3 point:points) bounds=bounds.minmax(new AABB(point,point));
            return bounds.inflate(.25+CbcGcFlamethrower.RANGE*.095);
        }
        public boolean touches(Player player,AABB box) {
            for(Segment s:segments) if(s.touches(box) && player.level().clip(new ClipContext(s.origin,s.contact(box),
                    ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,player)).getType()==HitResult.Type.MISS) return true;
            return false;
        }
    }
    public static Path path(Player player,float pressure) {
        State state=STATES.get(player.getUUID());
        long now=player.level().getGameTime();
        if(!CbcGcFlamethrowerConfig.extended() || state==null || state.level!=player.level()
                || state.weapon!=player.getUseItem() || now-state.lastPacket>4 || !player.isUsingItem()) return null;
        var points=new ArrayList<Vec3>(); var segments=new ArrayList<Segment>(); var hits=new ArrayList<BlockHitResult>();
        var current=state.history.sample(now);
        Vec3 previous=muzzle(player,current);
        points.add(previous);
        int count=CbcGcFlamethrowerConfig.segments();
        for(int i=1;i<=count;i++) {
            double along=i/(double)count;
            var pose=state.history.sample(now-CbcGcFlameFlow.travelDelay(along));
            Vec3 origin=muzzle(player,pose);
            Vec3 point=origin.lerp(pose.eye().add(pose.direction().scale(pose.length())),along);
            var sight=player.level().clip(new ClipContext(pose.eye(),point,ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,player));
            boolean blocked=sight.getType()==HitResult.Type.BLOCK;
            if(blocked) { point=worldHit(player,sight).subtract(pose.direction().scale(.015)); hits.add(sight); }
            var connection=player.level().clip(new ClipContext(previous,point,ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,player));
            if(connection.getType()==HitResult.Type.BLOCK) {
                point=worldHit(player,connection).subtract(point.subtract(previous).normalize().scale(.015));
                hits.add(connection); blocked=true;
            }
            segments.add(new Segment(previous,point,pose.eye(),.25+pose.eye().distanceTo(point)*.095));
            points.add(point); previous=point;
            if(blocked) break;
        }
        return new Path(points,segments,hits);
    }
    /** Sable may report the hit location in plot coordinates; keep the block position/face untouched. */
    public static Vec3 worldHit(Player player,BlockHitResult hit) {
        return net.mcreator.cbcgc.bio.CbcGcBioSpace.physics()
                ?net.mcreator.cbcgc.compat.CbcGcSableBioCompat.hitWorld(player.level(),hit):hit.getLocation();
    }
    private static Vec3 muzzle(Player player,CbcGcFlameFlow.Pose pose) {
        Vec3 right=pose.direction().cross(new Vec3(0,1,0)).normalize();
        double side=player.getMainArm()==net.minecraft.world.entity.HumanoidArm.LEFT ? -1 : 1;
        Vec3 muzzle=pose.eye().add(pose.direction().scale(1.4)).add(right.scale(.23*side)).add(0,-.24,0);
        return player.level().clip(new ClipContext(pose.eye(),muzzle,ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,player))
                .getType()==HitResult.Type.MISS ? muzzle : pose.eye();
    }
    public static void clear(Player player) { STATES.remove(player.getUUID()); }
    public static void syncAll(MinecraftServer server) {
        STATES.clear();
        for(ServerPlayer player:server.getPlayerList().getPlayers()) sync(player);
    }
    private static void sync(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player,new CbcGcFlameSettingsPayload(CbcGcFlamethrowerConfig.extended(),CbcGcFlamethrowerConfig.rate()));
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) { if(event.getEntity() instanceof ServerPlayer p) sync(p); }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { clear(event.getEntity()); }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if(event.getEntity() instanceof ServerPlayer p && !active(p)) clear(p);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { STATES.clear(); }
    private CbcGcFlameServerFlow() { }
}
