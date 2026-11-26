package com.vortechsinc.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;

/** Distinguishes native keyboard repeats from presses when Use is rebound from the mouse. */
public final class FlashlightUseInput {
    private static final Deque<Boolean> KEYBOARD_CLICKS = new ArrayDeque<>();

    private FlashlightUseInput() {}

    static void key(InputEvent.Key event) {
        if (event.getAction() == InputConstants.RELEASE) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui.screen() == null && minecraft.options.keyUse.matches(event.getKeyEvent())
                && minecraft.options.keyUse.isDown()) {
            KEYBOARD_CLICKS.addLast(event.getAction() == InputConstants.PRESS);
        }
    }

    public static boolean queuedPress() {
        // Mouse buttons do not enqueue native repeats. Preserve synthetic clicks from input mods too.
        return !Boolean.FALSE.equals(KEYBOARD_CLICKS.pollFirst());
    }

    static void endTick(ClientTickEvent.Post event) {
        KEYBOARD_CLICKS.clear();
    }
}
