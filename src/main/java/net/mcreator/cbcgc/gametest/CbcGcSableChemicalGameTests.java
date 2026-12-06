package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.bio.CbcGcBioSpace;
import net.mcreator.cbcgc.fluid.*;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.gametest.CbcGcSableBioGameTests.Ship;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class CbcGcSableChemicalGameTests {
    private static Vec3 origin(GameTestHelper h){return CbcGcSableBioGameTests.origin(h);}
    private static LivingEntity cow(GameTestHelper h,Vec3 pos){return CbcGcSableBioGameTests.cowAt(h.getLevel(),pos);}
    private static void pool(Ship ship,net.minecraft.world.level.block.state.BlockState state) {
        for(int x=0;x<=1;x++)for(int y=1;y<=3;y++)for(int z=0;z<=1;z++)ship.level.setBlock(ship.base.offset(x,y,z),state,3);
        ship.refresh();
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void acidContactOnShipPoisonsAndDamagesWorldAndOtherShipEntities(GameTestHelper h) {
        try(var a=new Ship(h,origin(h));var b=new Ship(h,origin(h))) {
            pool(a,CbcGcModBlocks.SULFURIC_ACID.get().defaultBlockState());
            var ground=cow(h,a.global(.5,1.1,.5));var other=b.cow(.5,1.1,.5);
            try {
                for(var e:java.util.List.of(ground,other)) {
                    h.assertTrue(h.getLevel().getFluidState(BlockPos.containing(CbcGcBioSpace.world(h.getLevel(),e.position()))).isEmpty(),"main world contains no acid; the pool is really in ship storage");
                    e.tickCount=10;net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.EntityTickEvent.Post(e));
                    h.assertTrue(e.hasEffect(CbcGcModMobEffects.SULFURIC_ACID_SOAKED),"actual contact handler finds sulfuric acid across coordinate frames");
                    float health=e.getHealth();e.invulnerableTime=0;net.mcreator.cbcgc.procedures.SulfuricAcidEffectProcedure.execute(h.getLevel(),e);
                    h.assertTrue(e.getHealth()<health,"sulfuric acid does real health damage on physical object");
                }
            } finally {ground.discard();}
        }
        h.succeed();
    }
    private static final class Swimmer extends Cow {
        Swimmer(ServerLevel level){super(EntityType.COW,level);setNoAi(true);getNavigation().setCanFloat(true);}
        @Override public boolean isControlledByLocalInstance(){return true;}
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void realTravelKeepsUpwardFluidJumpInsteadOfApplyingGroundGravity(GameTestHelper h) {
        try(var a=new Ship(h,origin(h))) {
            pool(a,CbcGcModBlocks.SULFURIC_ACID.get().defaultBlockState());var p=a.global(.5,1.1,.5);var e=new Swimmer(h.getLevel());e.setPos(p.x,p.y,p.z);h.getLevel().addFreshEntity(e);
            try {
                e.updateFluidHeightAndDoFluidPushing();var type=CbcGcModFluids.SULFURIC_ACID.get().getFluidType();
                h.assertTrue(e.getFluidTypeHeight(type)>1,"native Sable fluid calculation recognizes deep acid");
                var empty=h.getLevel().getFluidState(e.blockPosition());h.assertTrue(empty.isEmpty(),"vanilla feet lookup alone sees air");
                h.assertTrue(CbcGcFluidSpace.travelFluid(e,empty).getFluidType()==type,"travel resolves actual ship fluid rather than merely eye immersion");
                e.setDeltaMovement(Vec3.ZERO);e.jumpInFluid(type);e.travel(Vec3.ZERO);
                h.assertTrue(e.getDeltaMovement().y>0,"real mixed-in travel preserves upward swimming impulse instead of canceling it with land gravity");
            } finally {e.discard();}
        }
        h.succeed();
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void chlorineSourceInPlotEmitsIntoPhysicalWorldAndPoisonsBothFrames(GameTestHelper h) {
        try(var a=new Ship(h,origin(h));var b=new Ship(h,origin(h))) {
            var source=a.base.above();h.getLevel().setBlock(source,CbcGcModBlocks.CHLORINE.get().defaultBlockState(),3);a.refresh();
            CbcGcGasField.discoverAndEmitForTest(h.getLevel(),source);var global=BlockPos.containing(a.global(.5,1.5,.5));
            h.assertTrue(CbcGcGasField.concentrationForTest(h.getLevel(),global,"chlorine")>0,"actual loaded plot discovery emits chlorine at world position");
            h.assertTrue(CbcGcGasField.concentrationForTest(h.getLevel(),source,"chlorine")==0,"no phantom gas stored millions of blocks away at technical coordinates");
            var ground=cow(h,a.global(.5,1.1,.5));var other=b.cow(.5,1.1,.5);
            try {
                CbcGcGasField.exposeForTest(h.getLevel(),ground,10);CbcGcGasField.exposeForTest(h.getLevel(),other,10);
                h.assertTrue(ground.hasEffect(CbcGcModMobEffects.CHLORINE_GAS_POISON) && other.hasEffect(CbcGcModMobEffects.CHLORINE_GAS_POISON),"same physical chlorine field reaches world and second ship entities");
            } finally {ground.discard();}
        }
        h.succeed();
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void movingSourceEmitsAtNewPoseWithoutIncreasingOldSourceCell(GameTestHelper h) {
        try(var a=new Ship(h,origin(h))) {
            var source=a.base.above();h.getLevel().setBlock(source,CbcGcModBlocks.CHLORINE.get().defaultBlockState(),3);a.refresh();
            CbcGcGasField.discoverAndEmitForTest(h.getLevel(),source);var old=BlockPos.containing(a.global(.5,1.5,.5));float before=CbcGcGasField.concentrationForTest(h.getLevel(),old,"chlorine");
            a.move(32,0,0,Math.PI/2);CbcGcGasField.discoverAndEmitForTest(h.getLevel(),source);
            h.assertTrue(CbcGcGasField.concentrationForTest(h.getLevel(),BlockPos.containing(a.global(.5,1.5,.5)),"chlorine")>0,"new emission follows translated rotated source");
            h.assertTrue(CbcGcGasField.concentrationForTest(h.getLevel(),old,"chlorine")<=before+.00001,"old gas may linger, but source no longer emits at old location");
        }
        h.succeed();
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void rotatedShipWallBlocksChemicalGasDiffusion(GameTestHelper h) {
        try(var a=new Ship(h,origin(h))) {
            for(int y=1;y<=3;y++)for(int z=-1;z<=1;z++)h.getLevel().setBlock(a.base.offset(1,y,z),Blocks.STONE.defaultBlockState(),3);
            a.move(0,0,0,Math.PI/2);var source=BlockPos.containing(a.global(.5,1.5,.5));var beyond=source.north();
            CbcGcGasField.emitForTest(h.getLevel(),source,"chlorine",.9F);CbcGcGasField.diffuseForTest(h.getLevel(),source);
            h.assertTrue(CbcGcGasField.concentrationForTest(h.getLevel(),beyond,"chlorine")==0,"rotated physical hull blocks chemical diffusion even when main world block is air");
            for(int y=1;y<=3;y++)for(int z=-1;z<=1;z++)h.getLevel().setBlock(a.base.offset(1,y,z),Blocks.AIR.defaultBlockState(),3);
            a.refresh();CbcGcGasField.emitForTest(h.getLevel(),source,"chlorine",.9F);CbcGcGasField.diffuseForTest(h.getLevel(),source);
            h.assertTrue(CbcGcGasField.concentrationForTest(h.getLevel(),beyond,"chlorine")>0,"removing actual hull lets chemical gas through");
        }
        h.succeed();
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void realServerTicksDiscoverShipChlorineAndSendVisibleWorldParticlePackets(GameTestHelper h) {
        var a=new Ship(h,origin(h));var source=a.base.above();h.getLevel().setBlock(source,CbcGcModBlocks.CHLORINE.get().defaultBlockState(),3);a.refresh();
        var p=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"ship-gas-observer"));
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);p.setInvulnerable(true);var point=a.global(.5,1.1,.5);p.setPos(point.x,point.y,point.z);
        var packets=new java.util.ArrayList<net.minecraft.network.protocol.Packet<?>>();
        p.connection=new net.minecraft.server.network.ServerGamePacketListenerImpl(h.getLevel().getServer(),
                new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND),p,
                net.minecraft.server.network.CommonListenerCookie.createInitial(p.getGameProfile(),false)) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet){packets.add(packet);}
        };
        h.getLevel().addFreshEntity(p);
        h.runAfterDelay(45,()->{
            try {
                h.assertTrue(packets.stream().anyMatch(packet->packet instanceof net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket particle
                        && particle.getParticle() instanceof net.mcreator.cbcgc.particle.CbcGcVaporParticleOptions
                        && new Vec3(particle.getX(),particle.getY(),particle.getZ()).distanceToSqr(point)<32*32),
                        "actual server tick discovers nearby loaded plot sources and sends chemical vapor particles at visible world coordinates");
            } finally {p.discard();a.close();}
            h.succeed();
        });
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void actualContactDetonatesPeroxideAtMovingObjectNotStorageCoordinates(GameTestHelper h) {
        var a=new Ship(h,origin(h));var source=a.base.above();h.getLevel().setBlock(source,CbcGcModBlocks.ACETONE_PEROXIDE.get().defaultBlockState(),3);a.refresh();
        var e=cow(h,a.global(.5,1.1,.5));var explosions=new java.util.ArrayList<Vec3>();var seen=new java.util.ArrayList<String>();
        java.util.function.Consumer<net.neoforged.neoforge.event.level.ExplosionEvent.Start> listener=event->{
            var center=event.getExplosion().center();var expected=CbcGcBioSpace.world(h.getLevel(),source.getCenter());
            seen.add(center+" expected "+expected);
            if(center.distanceToSqr(expected)<.01)explosions.add(center);
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(listener);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.EntityTickEvent.Post(e));a.move(0,20,0,Math.PI/2);
        h.runAfterDelay(4,()->{
            try {
                h.assertFalse("acetone_peroxide".equals(CbcGcCwaFluids.agentKeyOf(h.getLevel().getFluidState(source))),"real scheduled detonation consumes physical peroxide block");
                h.assertFalse(explosions.isEmpty(),"actual explosion starts at current moved/rotated physical position, not remote storage coordinates; events="+seen);
            } finally {net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(listener);e.discard();a.close();}
            h.succeed();
        });
    }
}
