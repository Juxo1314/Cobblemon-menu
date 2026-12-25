package com.cobbleversemenu.tournament;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Paquetes del torneo: el servidor envia el estado en JSON; el cliente pide el estado, inscribirse o salir. */
public final class TournamentNet {
    private TournamentNet() {}

    public record State(String json) implements CustomPayload {
        public static final CustomPayload.Id<State> ID = new CustomPayload.Id<>(Identifier.of("cobbleverse_menu", "tournament_state"));
        public static final PacketCodec<RegistryByteBuf, State> CODEC = PacketCodec.tuple(PacketCodecs.STRING, State::json, State::new);

        @Override
        public CustomPayload.Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** action: "state", "join" o "leave". */
    public record Action(String action) implements CustomPayload {
        public static final CustomPayload.Id<Action> ID = new CustomPayload.Id<>(Identifier.of("cobbleverse_menu", "tournament_action"));
        public static final PacketCodec<RegistryByteBuf, Action> CODEC = PacketCodec.tuple(PacketCodecs.STRING, Action::action, Action::new);

        @Override
        public CustomPayload.Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public static void registerTypes() {
        PayloadTypeRegistry.playS2C().register(State.ID, State.CODEC);
        PayloadTypeRegistry.playC2S().register(Action.ID, Action.CODEC);
    }
}
