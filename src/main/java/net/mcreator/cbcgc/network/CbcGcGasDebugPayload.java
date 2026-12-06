package net.mcreator.cbcgc.network;

import net.mcreator.cbcgc.CbcGcMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Сервер → клиент: ячейки газа для постоянной отрисовки.
 *
 * <p>Пакет уходит всем игрокам: газ виден всегда, отдельного режима отладки больше нет.
 * Ячейка — это один полупрозрачный куб: координаты угла, размер, вещество и концентрация.
 * Цвет приходит с сервера, чтобы клиенту не нужно было лезть в реестр эффектов.
 */
public record CbcGcGasDebugPayload(List<Cell> cells) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<CbcGcGasDebugPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(
                    CbcGcMod.MODID, "gas_debug"));

    public record Cell(int x, int y, int z, int size, String agent, float concentration,
                       int color) {
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, CbcGcGasDebugPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buffer, payload) -> {
                        buffer.writeVarInt(payload.cells().size());
                        for (Cell cell : payload.cells()) {
                            buffer.writeInt(cell.x());
                            buffer.writeInt(cell.y());
                            buffer.writeInt(cell.z());
                            buffer.writeVarInt(cell.size());
                            buffer.writeUtf(cell.agent(), 64);
                            buffer.writeFloat(cell.concentration());
                            buffer.writeInt(cell.color());
                        }
                    },
                    buffer -> {
                        int count = buffer.readVarInt();
                        List<Cell> cells = new ArrayList<>(count);
                        for (int i = 0; i < count; i++) {
                            cells.add(new Cell(
                                    buffer.readInt(),
                                    buffer.readInt(),
                                    buffer.readInt(),
                                    buffer.readVarInt(),
                                    buffer.readUtf(64),
                                    buffer.readFloat(),
                                    buffer.readInt()));
                        }
                        return new CbcGcGasDebugPayload(cells);
                    });

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
