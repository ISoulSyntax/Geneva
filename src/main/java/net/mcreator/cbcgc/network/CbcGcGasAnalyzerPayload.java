package net.mcreator.cbcgc.network;

import net.mcreator.cbcgc.CbcGcMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Сервер → клиент: газоанализатор лежит в инвентаре и сообщает, какие вещества рядом.
 *
 * <p>Передаётся только наличие, без количества: клиент рисует маленькую плашку.
 * {@code active = false} означает, что анализатора в инвентаре больше нет и плашку
 * нужно убрать.
 */
public record CbcGcGasAnalyzerPayload(boolean active, int radius, List<String> agents)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<CbcGcGasAnalyzerPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(
                    CbcGcMod.MODID, "gas_analyzer"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CbcGcGasAnalyzerPayload>
            STREAM_CODEC = StreamCodec.of(
                    (buffer, payload) -> {
                        buffer.writeBoolean(payload.active());
                        buffer.writeVarInt(payload.radius());
                        buffer.writeVarInt(payload.agents().size());
                        for (String agent : payload.agents()) {
                            buffer.writeUtf(agent, 64);
                        }
                    },
                    buffer -> {
                        boolean active = buffer.readBoolean();
                        int radius = buffer.readVarInt();
                        int count = buffer.readVarInt();
                        List<String> agents = new ArrayList<>(count);
                        for (int i = 0; i < count; i++) {
                            agents.add(buffer.readUtf(64));
                        }
                        return new CbcGcGasAnalyzerPayload(active, radius, agents);
                    });

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
