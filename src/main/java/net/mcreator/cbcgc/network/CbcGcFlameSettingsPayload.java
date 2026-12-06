package net.mcreator.cbcgc.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** S2C: клиент включает расширенную отправку только с разрешения сервера. */
public record CbcGcFlameSettingsPayload(boolean extended,int rate) implements CustomPacketPayload {
    public static final Type<CbcGcFlameSettingsPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","flame_settings"));
    public static final StreamCodec<RegistryFriendlyByteBuf,CbcGcFlameSettingsPayload> STREAM_CODEC=new StreamCodec<>() {
        @Override public CbcGcFlameSettingsPayload decode(RegistryFriendlyByteBuf b) { return new CbcGcFlameSettingsPayload(b.readBoolean(),b.readVarInt()); }
        @Override public void encode(RegistryFriendlyByteBuf b,CbcGcFlameSettingsPayload p) { b.writeBoolean(p.extended); b.writeVarInt(p.rate); }
    };
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
