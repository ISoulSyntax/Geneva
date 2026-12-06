package net.mcreator.cbcgc.network;

import net.mcreator.cbcgc.CbcGcMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Сервер → клиент: игрок дышит из баллона, вот сколько в нём осталось.
 *
 * <p>Отправляется раз в полсекунды, пока игрок недавно тратил воздух баллона (в облаке
 * вещества в противогазе с баллоном, водолазном шлеме или S.E.V.A.). {@code active =
 * false} — один пакет при прекращении: плашку нужно убрать.
 *
 * <p>Стек баллона пишется только при {@code active = true}: он нужен клиенту как
 * иконка плашки, а в выключенном состоянии иконки нет.
 */
public record CbcGcBacktankAirPayload(boolean active, int air, ItemStack tank)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<CbcGcBacktankAirPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(
                    CbcGcMod.MODID, "backtank_air"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CbcGcBacktankAirPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public CbcGcBacktankAirPayload decode(RegistryFriendlyByteBuf buffer) {
                    boolean active = buffer.readBoolean();
                    int air = buffer.readVarInt();
                    ItemStack tank = active
                            ? ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer)
                            : ItemStack.EMPTY;
                    return new CbcGcBacktankAirPayload(active, air, tank);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buffer, CbcGcBacktankAirPayload payload) {
                    buffer.writeBoolean(payload.active());
                    buffer.writeVarInt(payload.air());
                    if (payload.active()) {
                        ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, payload.tank());
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
