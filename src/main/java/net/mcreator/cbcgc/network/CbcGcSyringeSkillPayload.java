package net.mcreator.cbcgc.network;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server -> own client only. There is no client request that can grant skill. */
public record CbcGcSyringeSkillPayload(int count) implements CustomPacketPayload {
    public static final Type<CbcGcSyringeSkillPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","syringe_skill"));
    public static final StreamCodec<io.netty.buffer.ByteBuf,CbcGcSyringeSkillPayload> STREAM_CODEC=
            StreamCodec.composite(ByteBufCodecs.VAR_INT,CbcGcSyringeSkillPayload::count,CbcGcSyringeSkillPayload::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
