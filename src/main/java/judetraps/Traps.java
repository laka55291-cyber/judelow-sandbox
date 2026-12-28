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
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

public class Traps implements ModInitializer {
    static final String[][] LIST = {
        {"kb", "Pop-Up Knockback", "Launches whoever steps on it"},
        {"chase", "Chase Pit 5x1", "A long trench opens ahead of you"},
        {"drop", "1x1 Drop", "A deep narrow hole"},
        {"web", "Web Cage", "Bars and cobwebs close in"},
        {"tnt", "TNT Surprise", "Primed TNT appears"}
    };

    static class Trap {
        ServerLevel level; BlockPos pos; String type; Direction dir; boolean armed;
    }

    static final List<Trap> ACTIVE = new ArrayList<>();

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((d, registry, env) -> {
            var root = Commands.literal("judetrap");
            for (String[] t : LIST) {
                root.then(Commands.literal(t[0]).executes(c -> place(c.getSource().getPlayerOrException(), t[0])));
            }
            root.then(Commands.literal("clear").executes(c -> clear(c.getSource().getPlayerOrException())));
            d.register(root);
        });
        ServerTickEvents.END_SERVER_TICK.register(s -> tick());
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> ACTIVE.clear());
    }

    static int place(ServerPlayer p, String type) {
        if (!p.isCreative()) return say(p, "Switch to creative mode first");
        ServerLevel level = p.level();
        BlockPos pos = p.blockPosition();
        if (!level.getBlockState(pos).isAir() || level.getBlockState(pos.below()).isAir())
            return say(p, "Stand on flat, solid ground");
        level.setBlockAndUpdate(pos, Blocks.STONE_PRESSURE_PLATE.defaultBlockState());
        Trap t = new Trap();
        t.level = level; t.pos = pos; t.type = type; t.dir = p.getDirection();
        ACTIVE.add(t);
        return say(p, "Trap placed. Step off to arm it");
    }

    static int clear(ServerPlayer p) {
        if (!p.isCreative()) return say(p, "Switch to creative mode first");
        for (Trap t : ACTIVE) {
            if (t.level.getBlockState(t.pos).is(Blocks.STONE_PRESSURE_PLATE))
                t.level.setBlockAndUpdate(t.pos, Blocks.AIR.defaultBlockState());
        }
        ACTIVE.clear();
        return say(p, "Untriggered traps removed");
    }

    static int say(ServerPlayer p, String msg) {
        p.displayClientMessage(Component.literal(msg), true);
        return 1;
    }

    static void tick() {
        Iterator<Trap> it = ACTIVE.iterator();
        while (it.hasNext()) {
            Trap t = it.next();
            if (!t.level.getBlockState(t.pos).is(Blocks.STONE_PRESSURE_PLATE)) { it.remove(); continue; }
            var on = t.level.getEntitiesOfClass(LivingEntity.class, new AABB(t.pos).deflate(0.1, 0.4, 0.1).move(0, -0.4, 0),
                    e -> e.isAlive() && !e.isSpectator());
            if (!t.armed) { t.armed = on.isEmpty(); continue; }
            if (on.isEmpty()) continue;
            fire(t, on.get(0));
            it.remove();
        }
    }

    static void fire(Trap t, LivingEntity victim) {
        ServerLevel l = t.level;
        BlockPos p = t.pos;
        l.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
        switch (t.type) {
            case "kb" -> {
                victim.setDeltaMovement(t.dir.getStepX() * 2.0, 1.0, t.dir.getStepZ() * 2.0);
                victim.hurtMarked = true;
            }
            case "chase" -> { for (int i = 0; i < 5; i++) dig(l, p.relative(t.dir, i), 12); }
            case "drop" -> dig(l, p, 25);
            case "web" -> {
                for (Direction d : Direction.Plane.HORIZONTAL)
                    for (int y = 0; y < 2; y++) fill(l, p.relative(d).above(y), Blocks.IRON_BARS);
                fill(l, p, Blocks.COBWEB);
                fill(l, p.above(), Blocks.COBWEB);
            }
            case "tnt" -> {
                PrimedTnt tnt = new PrimedTnt(l, p.getX() + 0.5, p.getY(), p.getZ() + 0.5, null);
                tnt.setFuse(20);
                l.addFreshEntity(tnt);
            }
        }
    }

    static void fill(ServerLevel l, BlockPos p, net.minecraft.world.level.block.Block b) {
        if (l.getBlockState(p).isAir()) l.setBlockAndUpdate(p, b.defaultBlockState());
    }

    static void dig(ServerLevel l, BlockPos top, int depth) {
        for (int i = 1; i <= depth; i++) {
            BlockPos q = top.below(i);
            if (l.getBlockState(q).getDestroySpeed(l, q) < 0) return;
            l.setBlockAndUpdate(q, Blocks.AIR.defaultBlockState());
        }
    }
}
