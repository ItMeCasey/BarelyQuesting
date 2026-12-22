package com.itmecasey.barelyquesting.dev;

import com.itmecasey.barelycore.api.compat.BarelyCoreEnergyStorage;
import com.itmecasey.barelycore.api.compat.BarelyCoreFluidStack;
import com.itmecasey.barelycore.api.compat.BarelyCoreFluidStorage;
import com.itmecasey.barelycore.api.compat.BarelyCoreTransfers;
import com.itmecasey.barelyquesting.compat.Mc;
import com.itmecasey.barelyquesting.compat.ServerHooks;
import com.itmecasey.barelyquesting.core.progress.QuestEngine;
import com.itmecasey.barelyquesting.core.script.QuestApi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The delivery box in a real level, reached the way pipes, cables and players reach it. */
final class DeliveryCheck {
    private DeliveryCheck() {
    }

    static void run(ServerLevel level, ServerPlayer player) {
        QuestEngine engine = ServerHooks.quests().engine();
        QuestApi api = new QuestApi();
        api.chapter("bqbox", "Box", "minecraft:chest");
        api.quest("bqbox", "{'id':'bqbox_a','title':'Box','tasks':[{'id':'water','type':'fluid','fluid':'minecraft:water','amount':3000},{'id':'power','type':'energy','amount':500},{'id':'stone','type':'item','item':'10x minecraft:stone','consume':true}]}".replace('\'', '"'));
        String team = engine.teams().teamOf(player.getUUID()).id;

        BlockPos pos = new BlockPos(0, 120, 0);
        level.getChunk(pos);
        ItemStack boxItem = new ItemStack(Mc.item("barelyquesting:delivery_box"));
        SelfTest.check("delivery box item places a block", boxItem.getItem() instanceof BlockItem);
        BlockState state = ((BlockItem) boxItem.getItem()).getBlock().defaultBlockState();
        level.setBlockAndUpdate(pos, state);
        BarelyCoreFluidStorage early = BarelyCoreTransfers.fluids(level, pos, Direction.UP);
        SelfTest.check("delivery box without an owner takes nothing", early == null || early.insert(new BarelyCoreFluidStack(Fluids.WATER, 1000), true) == 0);
        state.getBlock().setPlacedBy(level, pos, state, player, boxItem);

        BarelyCoreFluidStorage fluids = BarelyCoreTransfers.fluids(level, pos, Direction.UP);
        SelfTest.check("pipes see the delivery box", fluids != null);
        SelfTest.check("lava is refused", fluids.insert(new BarelyCoreFluidStack(Fluids.LAVA, 1000), false) == 0);
        SelfTest.check("a pipe delivers 2000 mB", fluids.insert(new BarelyCoreFluidStack(Fluids.WATER, 2000), false) == 2000);
        SelfTest.check("a full pipe gets only what is left in", fluids.insert(new BarelyCoreFluidStack(Fluids.WATER, 5000), true) == 1000);
        tick(level, pos);
        SelfTest.check("the tick hands the fluid over", engine.taskProgress(team, "bqbox_a", "water") == 2000);

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        click(level, pos, player);
        SelfTest.check("a bucket is handed in and comes back empty", engine.taskProgress(team, "bqbox_a", "water") == 3000
                && player.getMainHandItem().is(Items.BUCKET));

        BarelyCoreEnergyStorage energy = BarelyCoreTransfers.energy(level, pos, Direction.NORTH);
        SelfTest.check("cables see the delivery box", energy != null);
        SelfTest.check("a cable delivers what is needed", energy.insert(800, false) == 500);
        tick(level, pos);
        SelfTest.check("the tick hands the energy over", engine.taskProgress(team, "bqbox_a", "power") == 500);

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 4));
        click(level, pos, player);
        SelfTest.check("held items are handed in", engine.taskProgress(team, "bqbox_a", "stone") == 4 && player.getMainHandItem().isEmpty());
        var items = BarelyCoreTransfers.items(level, pos, Direction.UP);
        SelfTest.check("hoppers and item pipes see the delivery box", items != null);
        SelfTest.check("dirt is refused", items.insert(new ItemStack(Items.DIRT, 5), true).getCount() == 5);
        SelfTest.check("an item pipe delivers", items.insert(new ItemStack(Items.STONE, 6), false).isEmpty());
        tick(level, pos);
        SelfTest.check("everything delivered completes the quest", engine.isComplete(team, "bqbox_a"));
        SelfTest.check("a finished quest takes nothing more", energy.insert(100, true) == 0);
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        api.removeChapter("bqbox");
    }

    private static void click(ServerLevel level, BlockPos pos, ServerPlayer player) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        level.getBlockState(pos).useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, hit);
    }

    @SuppressWarnings("unchecked")
    private static void tick(ServerLevel level, BlockPos pos) {
        BlockEntity box = level.getBlockEntity(pos);
        BlockState state = level.getBlockState(pos);
        ((BlockEntityTicker<BlockEntity>) state.getTicker(level, (BlockEntityType<BlockEntity>) box.getType())).tick(level, pos, state, box);
    }
}
