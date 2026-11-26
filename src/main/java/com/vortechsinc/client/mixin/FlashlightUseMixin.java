package com.vortechsinc.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.vortechsinc.VortechsInc;
import com.vortechsinc.client.FlashlightUseInput;
import com.vortechsinc.equipment.FlashlightItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class FlashlightUseMixin {
    @Shadow public MultiPlayerGameMode gameMode;
    @Shadow public LocalPlayer player;

    @Unique private boolean vortechsinc$queuedUse;
    @Unique private InteractionHand vortechsinc$pendingFlashlight;
    @Unique private boolean vortechsinc$swingFlashlight;

    // The first call consumes a queued press. The second repeats use while held.
    @WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Minecraft;startUseItem()V", ordinal = 0))
    private void vortechsinc$onUsePress(Minecraft minecraft, Operation<Void> original) {
        vortechsinc$queuedUse = FlashlightUseInput.queuedPress();
        try {
            original.call(minecraft);
        } finally {
            vortechsinc$queuedUse = false;
            vortechsinc$pendingFlashlight = null;
        }
    }

    @WrapOperation(method = "startUseItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;useItem("
                    + "Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)"
                    + "Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult vortechsinc$offerFlashlightAfterRegularUse(MultiPlayerGameMode gameMode, Player player,
            InteractionHand hand, Operation<InteractionResult> original,
            @Local InteractionKeyMappingTriggered inputEvent) {
        var stack = player.getItemInHand(hand);
        if (!stack.is(VortechsInc.FLASHLIGHT.get()) || player.isSecondaryUseActive()) {
            return original.call(gameMode, player, hand);
        }
        if (vortechsinc$queuedUse && vortechsinc$pendingFlashlight == null && FlashlightItem.canToggle(stack)) {
            vortechsinc$pendingFlashlight = hand;
            vortechsinc$swingFlashlight = inputEvent.shouldSwingHand();
        }
        // Calling vanilla useItem here would send a packet even if local prediction returned PASS.
        return InteractionResult.PASS;
    }

    @Inject(method = "startUseItem", at = @At("TAIL"))
    private void vortechsinc$toggleIfRegularUsePassed(CallbackInfo callback) {
        InteractionHand hand = vortechsinc$pendingFlashlight;
        vortechsinc$pendingFlashlight = null;
        if (hand == null || player == null || gameMode == null) return;
        var stack = player.getItemInHand(hand);
        if (!FlashlightItem.canToggle(stack)) return;
        if (gameMode.useItem(player, hand) instanceof InteractionResult.Success success) {
            if (success.swingSource() == InteractionResult.SwingSource.PREDICTED && vortechsinc$swingFlashlight) {
                player.swing(hand, stack.getInteractAnimation(), false);
            }
            player.itemUsed(hand);
        }
    }
}
