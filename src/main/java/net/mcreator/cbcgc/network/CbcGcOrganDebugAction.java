package net.mcreator.cbcgc.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CbcGcOrganDebugAction(int targetId,String organ,int preset) implements CustomPacketPayload {
    public static final Type<CbcGcOrganDebugAction> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","organ_debug_action"));
    public static final StreamCodec<ByteBuf,CbcGcOrganDebugAction> STREAM_CODEC=StreamCodec.composite(
            ByteBufCodecs.VAR_INT,CbcGcOrganDebugAction::targetId,ByteBufCodecs.stringUtf8(32),CbcGcOrganDebugAction::organ,
            ByteBufCodecs.VAR_INT,CbcGcOrganDebugAction::preset,CbcGcOrganDebugAction::new);
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
