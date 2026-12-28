package judetraps;

import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class Traps implements ModInitializer {
    static final String[][] LIST = {
        {"drop", "Piston Drop", "Floor pulls away one block ahead. Dripstone waits below."},
        {"chase", "Chase Pit", "A long stretch of floor pulls away past the plate."},
        {"crusher", "Piston Crusher", "Pistons slam blocks into the victim."},
        {"launch", "Slime Launcher", "A hidden slime piston throws them up."}
    };

    static class Trap {
        ServerLevel level;
        BlockPos plate;
        boolean armed;
        int timer;
        int delay;
        final List<BlockPos> power = new ArrayList<>();
        boolean poweredWhenIdle;
        final LinkedHashMap<BlockPos, BlockState> before = new LinkedHashMap<>();

        void set(BlockPos p, BlockState s) {
            before.putIfAbsent(p, level.getBlockState(p));
            level.setBlockAndUpdate(p, s);
        }

        void power(boolean on) {
            for (BlockPos p : power) set(p, (on ? Blocks.REDSTONE_BLOCK : Blocks.STONE).defaultBlockState());
        }

        void piston(BlockPos p, Direction facing) {
            set(p, Blocks.STICKY_PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, facing));
            power.add(p.relative(facing.getOpposite()));
        }
    }

    static final List<Trap> ACTIVE = new ArrayList<>();

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((d, registry, env) -> {
            var root = Commands.literal("judetrap");
            for (String[] t : LIST) {
                root.then(Commands.literal(t[0]).executes(c -> build(c.getSource().getPlayerOrException(), t[0])));
            }
            root.then(Commands.literal("undo").executes(c -> undo(c.getSource().getPlayerOrException())));
            d.register(root);
        });
        ServerTickEvents.END_SERVER_TICK.register(s -> ACTIVE.forEach(Traps::tick));
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> ACTIVE.clear());
    }

    static int build(ServerPlayer p, String type) {
        if (!p.isCreative()) return say(p, "Switch to creative mode first");
        Trap t = new Trap();
        t.level = p.level();
        t.plate = p.blockPosition();
        if (!t.level.getBlockState(t.plate).isAir() || t.level.getBlockState(t.plate.below()).isAir())
            return say(p, "Stand on flat, solid ground");
        Direction f = p.getDirection(), r = f.getClockWise(), l = r.getOpposite();
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        switch (type) {
            case "drop", "chase" -> {
                t.poweredWhenIdle = true;
                int length = type.equals("drop") ? 1 : 4;
                for (int i = 1; i <= length; i++) {
                    BlockPos floor = t.plate.relative(f, i).below();
                    for (int y = 1; y <= 12; y++) t.set(floor.below(y), air);
                    t.set(floor.below(13), stone);
                    t.set(floor.below(12), Blocks.POINTED_DRIPSTONE.defaultBlockState());
                    t.set(floor, air);
                    t.set(floor.relative(r), stone);
                    t.piston(floor.relative(r, 2), l);
                }
            }
            case "crusher" -> {
                BlockPos head = t.plate.above();
                t.set(head, air);
                t.set(head.relative(l), stone);
                t.set(head.relative(r), stone);
                t.piston(head.relative(r, 2), l);
            }
            case "launch" -> {
                BlockPos floor = t.plate.relative(f).below();
                t.delay = 5;
                t.set(floor, Blocks.SLIME_BLOCK.defaultBlockState());
                t.piston(floor.below(), Direction.UP);
            }
        }
        t.set(t.plate, Blocks.STONE_PRESSURE_PLATE.defaultBlockState());
        t.power(t.poweredWhenIdle);
        ACTIVE.add(t);
        return say(p, "Trap built. Step off the plate to arm it");
    }

    static void tick(Trap t) {
        boolean occupied = !t.level.getEntitiesOfClass(LivingEntity.class, new AABB(t.plate),
                e -> e.isAlive() && !e.isSpectator()).isEmpty();
        if (t.timer > 0) {
            if (--t.timer == 60) t.power(!t.poweredWhenIdle);
            if (t.timer == 0) {
                t.power(t.poweredWhenIdle);
                t.armed = false;
            }
        } else if (!t.armed) {
            t.armed = !occupied;
        } else if (occupied && t.level.getBlockState(t.plate).is(Blocks.STONE_PRESSURE_PLATE)) {
            if (t.delay == 0) t.power(!t.poweredWhenIdle);
            t.timer = 60 + t.delay;
        }
    }

    static int undo(ServerPlayer p) {
        if (!p.isCreative()) return say(p, "Switch to creative mode first");
        if (ACTIVE.isEmpty()) return say(p, "Nothing to undo");
        Trap t = ACTIVE.remove(ACTIVE.size() - 1);
        List<BlockPos> changed = new ArrayList<>(t.before.keySet());
        Collections.reverse(changed);
        for (BlockPos q : changed) t.level.setBlock(q, t.before.get(q), 2);
        return say(p, "Last trap removed");
    }

    static int say(ServerPlayer p, String msg) {
        p.displayClientMessage(Component.literal(msg), true);
        return 1;
    }
}
