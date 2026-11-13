package com.vortechsinc.client;

import com.vortechsinc.VortechsInc;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@Mod(value = VortechsInc.ID, dist = Dist.CLIENT)
public final class ClientEvents {
    public ClientEvents(IEventBus bus) { bus.addListener(ClientEvents::screens); }
    private static void screens(RegisterMenuScreensEvent event) {
        event.register(VortechsInc.FURNACE_MENU.get(), ElectricFurnaceScreen::new);
        event.register(VortechsInc.GENERATOR_MENU.get(), FuelGeneratorScreen::new);
    }
}
