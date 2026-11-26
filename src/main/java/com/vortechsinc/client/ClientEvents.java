package com.vortechsinc.client;

import com.vortechsinc.VortechsInc;
import com.vortechsinc.equipment.FlashlightMenu;
import com.vortechsinc.equipment.PowerCells;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = VortechsInc.ID, dist = Dist.CLIENT)
public final class ClientEvents {
    public ClientEvents(IEventBus bus) {
        bus.addListener(ClientEvents::screens);
        bus.addListener(ClientEvents::renderers);
        var climber = new WallClimberClient();
        NeoForge.EVENT_BUS.addListener(climber::movementInput);
        NeoForge.EVENT_BUS.addListener(climber::tick);
        NeoForge.EVENT_BUS.addListener(FlashlightUseInput::key);
        NeoForge.EVENT_BUS.addListener(FlashlightUseInput::endTick);
        bus.addListener(WorldSpotlight::registerPipelines);
        bus.addListener(WorldSpotlight::registerModifier);
        var flashlights = new FlashlightVisuals();
        NeoForge.EVENT_BUS.addListener(flashlights::extract);
        NeoForge.EVENT_BUS.addListener(flashlights::submit);
    }

    private static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(VortechsInc.WALL_CLIMBER_ENTITY.get(), WallClimberRenderer::new);
        event.registerEntityRenderer(VortechsInc.REVOLVER_PROJECTILE.get(), RevolverProjectileRenderer::new);
    }
    private static void screens(RegisterMenuScreensEvent event) {
        event.<com.vortechsinc.power.ChargingStationMenu, CellScreen<com.vortechsinc.power.ChargingStationMenu>>register(VortechsInc.CHARGER_MENU.get(), (menu, inv, title) -> new CellScreen<>(menu, inv, title,
                () -> menu.data.get(0), () -> menu.data.get(1), () -> 0,
                () -> Math.max(1, com.vortechsinc.equipment.PowerCells.capacity(menu.slots.get(0).getItem())), "screen.vortechsinc.charger."));
        event.register(VortechsInc.BLUE_IRON_CHARGER_MENU.get(), BlueIronChargingStationScreen::new);
        event.register(VortechsInc.DRILL_MENU.get(), DrillScreen::new);
        event.<FlashlightMenu, CellScreen<FlashlightMenu>>register(VortechsInc.FLASHLIGHT_MENU.get(), (menu, inv, title) ->
                new CellScreen<>(menu, inv, title, () -> PowerCells.charge(menu.cell.getItem(0)),
                        menu::status, () -> 0, () -> PowerCells.capacity(menu.cell.getItem(0)), "screen.vortechsinc.flashlight."));
        event.<com.vortechsinc.equipment.ChainsawMenu, CellScreen<com.vortechsinc.equipment.ChainsawMenu>>register(VortechsInc.CHAINSAW_MENU.get(), (menu, inv, title) -> new CellScreen<>(menu, inv, title,
                () -> com.vortechsinc.equipment.PowerCells.charge(menu.cell.getItem(0)),
                () -> menu.cell.getItem(0).isEmpty() ? 0 : com.vortechsinc.equipment.PowerCells.charge(menu.cell.getItem(0)) < menu.currentPowerCost() ? 2 : 1,
                menu::currentPowerCost,
                () -> Math.max(1, com.vortechsinc.equipment.PowerCells.capacity(menu.cell.getItem(0))),
                "screen.vortechsinc.chainsaw."));
        event.<com.vortechsinc.equipment.WallClimberMenu, CellScreen<com.vortechsinc.equipment.WallClimberMenu>>register(VortechsInc.WALL_CLIMBER_MENU.get(), (menu, inv, title) -> new CellScreen<>(menu, inv, title,
                () -> com.vortechsinc.equipment.PowerCells.charge(menu.cell.getItem(0)),
                () -> menu.cell.getItem(0).isEmpty() ? 0 : com.vortechsinc.equipment.PowerCells.charge(menu.cell.getItem(0)) < menu.currentPowerCost() ? 2 : 1,
                menu::currentPowerCost,
                () -> Math.max(1, com.vortechsinc.equipment.PowerCells.capacity(menu.cell.getItem(0))),
                "screen.vortechsinc.wall_climber."));
        event.register(VortechsInc.MACHINING_TABLE_MENU.get(), MachiningTableScreen::new);
        event.register(VortechsInc.CRUCIBLE_MENU.get(), CrucibleScreen::new);
        event.register(VortechsInc.FURNACE_MENU.get(), ElectricFurnaceScreen::new);
        event.register(VortechsInc.GRINDER_MENU.get(), com.vortechsinc.client.GrinderScreen::new);
        event.register(VortechsInc.GENERATOR_MENU.get(), FuelGeneratorScreen::new);
        event.register(VortechsInc.BATTERY_BANK_MENU.get(), BatteryBankScreen::new);
    }
}
