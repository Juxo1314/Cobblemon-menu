package com.cobbleversemenu.captures;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public final class CaptureNet {
    private CaptureNet() {}

    public record State(String json) implements CustomPayload {
        public static final CustomPayload.Id<State> ID = new CustomPayload.Id<>(Identifier.of("cobbleverse_menu", "captures"));
        public static final PacketCodec<RegistryByteBuf, State> CODEC = PacketCodec.tuple(PacketCodecs.STRING, State::json, State::new);

        @Override
        public CustomPayload.Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public static void registerTypes() {
        PayloadTypeRegistry.playS2C().register(State.ID, State.CODEC);
    }
}
