package com.itmecasey.barelyquesting.compat;

import com.itmecasey.barelycore.api.compat.BarelyCoreEnergyStorage;
import com.itmecasey.barelycore.api.compat.BarelyCoreFluidStack;
import com.itmecasey.barelycore.api.compat.BarelyCoreFluidStorage;
import com.itmecasey.barelycore.api.compat.BarelyCoreTransfers;
import com.itmecasey.barelycore.api.storage.BarelyCoreBattery;
import com.itmecasey.barelycore.api.storage.BarelyCoreTank;
import com.itmecasey.barelyquesting.core.progress.QuestEngine;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Holds what pipes, hoppers and cables brought until the next tick hands it to the quests. Only what an open quest still needs is let
 * in, so nothing is lost and nothing gets stuck.
 */
public final class DeliveryBoxBlockEntity extends BlockEntity {
    private static final int TANK = 64_000;
    private static final int BATTERY = 1_000_000;

    private UUID owner;
    private final BarelyCoreTank tank = new BarelyCoreTank(TANK, this::setChanged);
    private final BarelyCoreBattery battery = new BarelyCoreBattery(BATTERY, BATTERY, 0, this::setChanged);
    private final SimpleContainer items = new SimpleContainer(1) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return deliverItems(stack, 1, true) > 0;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            DeliveryBoxBlockEntity.this.setChanged();
        }
    };

    /** The tank as pipes see it. */
    final BarelyCoreFluidStorage fluidIntake = new BarelyCoreFluidStorage() {
        @Override
        public int size() {
            return 1;
        }

        @Override
        public int capacity(int index) {
            return TANK;
        }

        @Override
        public BarelyCoreFluidStack getStack(int index) {
            return tank.getStack(0);
        }

        @Override
        public int insert(BarelyCoreFluidStack stack, boolean simulate) {
            int held = tank.getStack(0).amount();
            int room = (int) Math.min(stack.amount(), deliverFluid(stack.fluid(), (long) held + stack.amount(), true) - held);
            return room <= 0 ? 0 : tank.insert(withAmount(stack, room), simulate);
        }

        @Override
        public BarelyCoreFluidStack extract(int index, int amount, boolean simulate) {
            return BarelyCoreFluidStack.EMPTY;
        }
    };

    /** The battery as cables see it. */
    final BarelyCoreEnergyStorage energyIntake = new BarelyCoreEnergyStorage() {
        @Override
        public int amount() {
            return battery.amount();
        }

        @Override
        public int capacity() {
            return BATTERY;
        }

        @Override
        public int insert(int amount, boolean simulate) {
            int held = battery.amount();
            int room = (int) Math.min(amount, deliver("energy", "", (long) held + amount, true) - held);
            return room <= 0 ? 0 : battery.insert(room, simulate);
        }

        @Override
        public int extract(int amount, boolean simulate) {
            return 0;
        }
    };

    public DeliveryBoxBlockEntity(BlockPos pos, BlockState state) {
        super(QuestSetup.deliveryBox(), pos, state);
    }

    void owner(UUID player) {
        owner = player;
        setChanged();
    }

    SimpleContainer items() {
        return items;
    }

    private NonNullList<ItemStack> stacks() {
        return NonNullList.of(ItemStack.EMPTY, items.getItem(0));
    }

    private void readOwner(String text) {
        try {
            owner = text.isEmpty() ? null : UUID.fromString(text);
        } catch (IllegalArgumentException e) {
            owner = null;
        }
    }

    private static BarelyCoreFluidStack withAmount(BarelyCoreFluidStack stack, int amount) {
        return new BarelyCoreFluidStack(stack.fluid(), stack.components(), amount);
    }

    // ---- handing over ----

    private QuestEngine engine() {
        return owner == null || level == null || level.isClientSide() || ServerHooks.quests() == null ? null : ServerHooks.quests().engine();
    }

    private long deliver(String kind, String what, long amount, boolean simulate) {
        QuestEngine engine = engine();
        return engine == null ? 0 : engine.deliver(engine.teams().teamOf(owner).id, kind, what, amount, simulate);
    }

    private long deliverFluid(Fluid fluid, long amount, boolean simulate) {
        return deliver("fluid", BuiltInRegistries.FLUID.getKey(fluid).toString(), amount, simulate);
    }

    private long deliverItems(ItemStack stack, long amount, boolean simulate) {
        QuestEngine engine = engine();
        return engine == null || stack.isEmpty() ? 0 : engine.deliverItems(engine.teams().teamOf(owner).id,
                spec -> Mc.matches(spec, stack, level.registryAccess()), amount, simulate);
    }

    void tick() {
        ItemStack stack = items.getItem(0);
        if (!stack.isEmpty()) {
            stack.shrink((int) deliverItems(stack, stack.getCount(), false));
            if (!stack.isEmpty()) {
                // More came in than was needed: the rest comes back out on top.
                Block.popResource(level, worldPosition.above(), stack.copy());
            }
            items.setItem(0, ItemStack.EMPTY);
        }
        BarelyCoreFluidStack fluid = tank.getStack(0);
        if (!fluid.isEmpty()) {
            deliverFluid(fluid.fluid(), fluid.amount(), false);
            tank.set(BarelyCoreFluidStack.EMPTY);
        }
        if (battery.amount() > 0) {
            deliver("energy", "", battery.amount(), false);
            battery.set(0);
        }
    }

    /** A player's click: hands in what they hold, or opens the book when nothing of it is needed. */
    void use(ServerPlayer player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        int taken = (int) deliverItems(held, held.getCount(), false);
        if (taken > 0) {
            held.shrink(taken);
            return;
        }
        BarelyCoreFluidStorage carried = held.isEmpty() ? null : BarelyCoreTransfers.fluids(player, hand);
        if (carried != null) {
            for (int i = 0; i < carried.size(); i++) {
                BarelyCoreFluidStack in = carried.getStack(i);
                int wanted = in.isEmpty() ? 0 : (int) deliverFluid(in.fluid(), in.amount(), true);
                if (wanted <= 0) {
                    continue;
                }
                // A bucket gives everything or nothing.
                int ask = carried.extract(i, wanted, true).amount() > 0 ? wanted : in.amount();
                BarelyCoreFluidStack out = carried.extract(i, ask, false);
                if (!out.isEmpty()) {
                    deliverFluid(out.fluid(), out.amount(), false);
                    return;
                }
            }
        }
        if (ServerHooks.quests() != null) {
            ServerHooks.quests().open(new McPlayer(player), null);
        }
    }

    // ---- saving ----

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("Owner", owner == null ? "" : owner.toString());
        tank.save(output, "Fluid");
        battery.save(output, "Energy");
        ContainerHelper.saveAllItems(output, stacks());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        readOwner(input.getStringOr("Owner", ""));
        tank.load(input, "Fluid");
        battery.load(input, "Energy");
        NonNullList<ItemStack> loaded = NonNullList.withSize(1, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, loaded);
        items.setItem(0, loaded.get(0));
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) {
            Containers.dropContents(level, pos, items);
        }
    }
}
