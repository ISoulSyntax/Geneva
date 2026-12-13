package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.config.CbcGcConfig;
import net.mcreator.cbcgc.fluid.CbcGcGasField;
import net.mcreator.cbcgc.particle.CbcGcVaporParticleOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder("cbc_gc")
@net.neoforged.neoforge.gametest.PrefixGameTestTemplate(false)
public final class CbcGcGasVisualGameTests {
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=40)
    public static void vaporPacketsReachEightyBlocksButRespectConfiguredRadius(GameTestHelper h) {
        String oldReach=CbcGcConfig.gasValue("particleReachBlocks");
        String oldDensity=CbcGcConfig.gasValue("particleDensity");
        var p=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"fog-distance-test"));
        var packets=new java.util.ArrayList<net.minecraft.network.protocol.Packet<?>>();
        p.connection=new net.minecraft.server.network.ServerGamePacketListenerImpl(h.getLevel().getServer(),
                new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND),p,
                net.minecraft.server.network.CommonListenerCookie.createInitial(p.getGameProfile(),false)) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { packets.add(packet); }
        };
        try {
            CbcGcConfig.setGas("particleReachBlocks","128");
            CbcGcConfig.setGas("particleDensity","1");
            var source=h.absolutePos(new BlockPos(80,8,0));
            var center=source.getCenter();
            p.setPos(center.x-80,center.y,center.z);
            CbcGcGasField.emitForTest(h.getLevel(),source,"chlorine",1);
            java.util.function.Predicate<net.minecraft.network.protocol.Packet<?>> matches=packet->
                    packet instanceof ClientboundLevelParticlesPacket particle
                            && particle.getParticle() instanceof CbcGcVaporParticleOptions
                            && new net.minecraft.world.phys.Vec3(particle.getX(),particle.getY(),particle.getZ())
                                    .distanceToSqr(center)<16;
            CbcGcGasField.particlesForTest(h.getLevel(),p);
            h.assertTrue(packets.stream().anyMatch(matches),"real vapor packet reaches observer 80 blocks away");
            h.assertTrue(packets.stream().filter(matches).allMatch(packet->
                    ((ClientboundLevelParticlesPacket)packet).isOverrideLimiter()),"packet bypasses vanilla 32-block cutoff");
            packets.clear();
            CbcGcConfig.setGas("particleReachBlocks","32");
            CbcGcGasField.particlesForTest(h.getLevel(),p);
            h.assertTrue(packets.stream().noneMatch(matches),"configured visual radius still excludes distant source");
        } finally {
            CbcGcConfig.setGas("particleReachBlocks",oldReach);
            CbcGcConfig.setGas("particleDensity",oldDensity);
            p.discard();
        }
        h.succeed();
    }
}
