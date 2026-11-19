package com.vortechsinc.client;

import com.vortechsinc.equipment.WallClimberControl;
import com.vortechsinc.equipment.WallClimberEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Input;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

final class WallClimberClient {
    private WallClimberEntity mount;
    private byte lastSent;
    private int ticksSinceSend;
    private boolean sneakHeld;
    private boolean useHeld;
    private boolean needsRelease;

    void movementInput(MovementInputUpdateEvent event) {
        if (!(event.getEntity().getVehicle() instanceof WallClimberEntity)) return;
        // Route the normal dismount key through the climber's grounded-exit check.
        Input input = event.getInput().keyPresses;
        if (input.shift()) {
            event.getInput().keyPresses = new Input(input.forward(), input.backward(), input.left(), input.right(),
                    input.jump(), false, input.sprint());
        }
    }

    void tick(ClientTickEvent.Post event) {
        Minecraft game = Minecraft.getInstance();
        boolean active = game.gui.screen() == null && game.gui.overlay() == null && game.isWindowActive();
        boolean sneak = game.options.keyShift.isDown();
        boolean use = game.options.keyUse.isDown();
        if (game.player == null || !(game.player.getVehicle() instanceof WallClimberEntity climber)) {
            mount = null;
        } else if (mount != climber) {
            mount = climber;
            lastSent = WallClimberControl.NEUTRAL;
            ticksSinceSend = 0;
            needsRelease = true;
        } else if (active && sneak && !sneakHeld) {
            send(WallClimberControl.EXIT);
        } else if (active && use && !useHeld) {
            send(WallClimberControl.OPEN_CELL_MENU);
        } else {
            boolean up = game.options.keyUp.isDown();
            boolean down = game.options.keyDown.isDown();
            if (!active || sneak) needsRelease = true;
            else if (!up && !down) needsRelease = false;
            if (needsRelease) up = down = false;
            byte action = up == down ? WallClimberControl.NEUTRAL : up ? WallClimberControl.UP : WallClimberControl.DOWN;
            if (++ticksSinceSend >= 2 || action != lastSent) send(action);
        }
        sneakHeld = sneak;
        useHeld = use;
    }

    private void send(byte action) {
        ClientPacketDistributor.sendToServer(new WallClimberControl(mount.getId(), action));
        lastSent = action;
        ticksSinceSend = 0;
    }
}
