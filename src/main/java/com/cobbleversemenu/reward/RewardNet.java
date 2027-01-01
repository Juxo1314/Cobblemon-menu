package com.cobbleversemenu.reward;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public final class RewardNet {
    private RewardNet() {}

    /** Servidor -> cliente: {"r":{clave:tier_de_bolsa},"c":[claves ya recogidas]}. */
    public record State(String json) implements CustomPayload {
        public static final CustomPayload.Id<State> ID = new CustomPayload.Id<>(Identifier.of("cobbleverse_menu", "rewards"));
        public static final PacketCodec<RegistryByteBuf, State> CODEC = PacketCodec.tuple(PacketCodecs.string(900000), State::json, State::new);

        @Override
        public CustomPayload.Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** Cliente -> servidor: recoger la recompensa de una mision (clave "ruta|titulo"). */
    public record Claim(String key) implements CustomPayload {
        public static final CustomPayload.Id<Claim> ID = new CustomPayload.Id<>(Identifier.of("cobbleverse_menu", "reward_claim"));
        public static final PacketCodec<RegistryByteBuf, Claim> CODEC = PacketCodec.tuple(PacketCodecs.string(1000), Claim::key, Claim::new);

        @Override
        public CustomPayload.Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public static void registerTypes() {
        PayloadTypeRegistry.playS2C().register(State.ID, State.CODEC);
        PayloadTypeRegistry.playC2S().register(Claim.ID, Claim.CODEC);
    }
}
