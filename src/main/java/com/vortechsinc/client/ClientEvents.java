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
        event.<com.vortechsinc.power.ChargingStationMenu, CellScreen<com.vortechsinc.power.ChargingStationMenu>>register(VortechsInc.CHARGER_MENU.get(), (menu, inv, title) -> new CellScreen<>(menu, inv, title,
                () -> menu.data.get(0), () -> menu.data.get(1), "screen.vortechsinc.charger."));
        event.<com.vortechsinc.equipment.DrillMenu, CellScreen<com.vortechsinc.equipment.DrillMenu>>register(VortechsInc.DRILL_MENU.get(), (menu, inv, title) -> new CellScreen<>(menu, inv, title,
                () -> com.vortechsinc.equipment.PowerCells.charge(menu.cell.getItem(0)),
                () -> menu.cell.getItem(0).isEmpty() ? 0 : com.vortechsinc.equipment.PowerCells.charge(menu.cell.getItem(0)) < 25 ? 2 : 1,
                "screen.vortechsinc.drill."));
        event.register(VortechsInc.MACHINING_TABLE_MENU.get(), MachiningTableScreen::new);
        event.register(VortechsInc.FURNACE_MENU.get(), ElectricFurnaceScreen::new);
        event.register(VortechsInc.GRINDER_MENU.get(), com.vortechsinc.client.GrinderScreen::new);
        event.register(VortechsInc.GENERATOR_MENU.get(), FuelGeneratorScreen::new);
    }
}
