package com.vortechsinc.equipment;

import com.vortechsinc.VortechsInc;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record WallClimberControl(int vehicleId, byte action) implements CustomPacketPayload {
    public static final byte NEUTRAL = 0;
    public static final byte UP = 1;
    public static final byte DOWN = -1;
    public static final byte EXIT = 2;
    public static final byte OPEN_CELL_MENU = 3;

    private static final Type<WallClimberControl> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(VortechsInc.ID, "wall_climber_control"));

    @Override
    public Type<WallClimberControl> type() {
        return TYPE;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE,
                StreamCodec.composite(ByteBufCodecs.VAR_INT, WallClimberControl::vehicleId,
                        ByteBufCodecs.BYTE, WallClimberControl::action, WallClimberControl::new),
                (payload, context) -> {
                    var player = context.player();
                    if (player.getVehicle() instanceof WallClimberEntity climber && climber.getId() == payload.vehicleId()) {
                        if (payload.action() == OPEN_CELL_MENU && player instanceof net.minecraft.server.level.ServerPlayer server) {
                            climber.openCellMenu(server);
                        } else climber.control(player, payload.action());
                    }
                });
    }
}
