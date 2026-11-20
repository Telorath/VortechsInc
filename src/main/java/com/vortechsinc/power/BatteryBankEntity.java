package com.vortechsinc.power;

import com.vortechsinc.VortechsInc;
import com.vortechsinc.transfer.EnergyTransfers;
import com.vortechsinc.transfer.TrackedEnergyHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

public final class BatteryBankEntity extends BlockEntity implements MenuProvider {
    public static final int CAPACITY = 256_000;
    private static final int TRANSFER = RedCopperCableEntity.TRANSFER;

    private final TrackedEnergyHandler storage = new TrackedEnergyHandler(
            CAPACITY, TRANSFER, TRANSFER, TRANSFER, TRANSFER,
            () -> level == null ? 0 : level.getGameTime(), this::setChanged);
    private final EnergyHandler input = new Port(false);
    private final EnergyHandler output = new Port(true);

    public BatteryBankEntity(BlockPos pos, BlockState state) {
        super(VortechsInc.BATTERY_BANK_ENTITY.get(), pos, state);
    }

    public EnergyHandler energy(Direction side) {
        if (side == null || isRemoved()) return null;
        return side == getBlockState().getValue(BatteryBankBlock.FACING) ? output : input;
    }

    int storedEnergy() {
        return storage.getAmountAsInt();
    }

    static void tick(Level level, BlockPos pos, BlockState state, BatteryBankEntity bank) {
        if (bank.storedEnergy() == 0) return;

        Direction front = state.getValue(BatteryBankBlock.FACING);
        BlockPos target = pos.relative(front);
        if (!level.hasChunkAt(target)) return;
        EnergyHandler receiver = level.getCapability(Capabilities.Energy.BLOCK, target, front.getOpposite());
        if (receiver == null || receiver.getAmountAsLong() >= receiver.getCapacityAsLong()) return;

        // Include power already extracted by neighboring consumers in this tick's output budget.
        int offered = EnergyTransfers.extract(bank.output, TRANSFER, true);
        if (offered == 0) return;
        try (Transaction transaction = Transaction.openRoot()) {
            int accepted = receiver.insert(offered, transaction);
            if (accepted > 0 && bank.output.extract(accepted, transaction) == accepted) {
                transaction.commit();
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("energy", storedEnergy());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        storage.set(Mth.clamp(input.getIntOr("energy", 0), 0, CAPACITY));
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.vortechsinc.battery_bank");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new BatteryBankMenu(id, inventory, this);
    }

    private final class Port implements EnergyHandler {
        private final boolean extraction;

        private Port(boolean extraction) {
            this.extraction = extraction;
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            return !extraction && !isRemoved() ? storage.insert(amount, transaction) : 0;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            return extraction && !isRemoved() ? storage.extract(amount, transaction) : 0;
        }

        @Override
        public long getAmountAsLong() {
            return storedEnergy();
        }

        @Override
        public long getCapacityAsLong() {
            return CAPACITY;
        }
    }
}
