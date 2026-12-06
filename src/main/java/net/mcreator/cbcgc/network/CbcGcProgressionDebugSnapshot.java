package net.mcreator.cbcgc.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CbcGcProgressionDebugSnapshot(boolean open,CompoundTag data) implements CustomPacketPayload {
    public static final Type<CbcGcProgressionDebugSnapshot> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","progression_debug_snapshot"));
    public static final StreamCodec<ByteBuf,CbcGcProgressionDebugSnapshot> STREAM_CODEC=StreamCodec.composite(
            ByteBufCodecs.BOOL,CbcGcProgressionDebugSnapshot::open,ByteBufCodecs.COMPOUND_TAG,CbcGcProgressionDebugSnapshot::data,
            CbcGcProgressionDebugSnapshot::new);
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
