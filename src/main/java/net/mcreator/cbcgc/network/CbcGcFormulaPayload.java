package net.mcreator.cbcgc.network;

import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** One atomic selection, rechecked against the current physical sheet on the server. */
public record CbcGcFormulaPayload(int menu,UUID target,int mask) implements CustomPacketPayload {
    public static final Type<CbcGcFormulaPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","formula"));
    public static final StreamCodec<ByteBuf,CbcGcFormulaPayload> STREAM_CODEC=StreamCodec.composite(
            ByteBufCodecs.VAR_INT,CbcGcFormulaPayload::menu,UUIDUtil.STREAM_CODEC,CbcGcFormulaPayload::target,
            ByteBufCodecs.INT,CbcGcFormulaPayload::mask,CbcGcFormulaPayload::new);
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
