package dev.sonicexe.ai;

import dev.sonicexe.entity.Anim;
import dev.sonicexe.entity.SonicExeEntity;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Руки Sonic.exe: быстро ломает блоки (до 3 одновременно, с трещинами) и строит -- мосты через пропасти,
 * столбы вверх, дыры вниз. Если ванильный путь не найден или он застрял -- идёт к цели напрямик.
 */
public final class Digger {
    private final SonicExeEntity e;
    private final Map<BlockPos, int[]> jobs = new LinkedHashMap<>();   // pos -> {прогресс, нужно тиков}
    private final List<long[]> placed = new ArrayList<>();             // {pos.asLong, возраст удаления}
    private int placeCd;
    /** Анимация этого тика: 0, Anim.MINE, Anim.BUILD или Anim.PILLAR. */
    public int anim;
    public boolean rage;

    public Digger(SonicExeEntity e) { this.e = e; }

    public boolean hasJobs() { return !jobs.isEmpty(); }

    public void clear(ServerWorld sw) {
        for (BlockPos p : jobs.keySet()) sw.setBlockBreakingInfo(e.getId(), p, -1);
        jobs.clear();
    }

    // ------------------------- ломание -------------------------

    public static boolean canBreak(World w, BlockPos p) {
        BlockState s = w.getBlockState(p);
        if (s.isAir() || !s.getFluidState().isEmpty() || s.hasBlockEntity()) return false;
        return s.getHardness(w, p) >= 0f;     // бедрок и барьеры -- нельзя
    }

    private static boolean solid(World w, BlockPos p) {
        BlockState s = w.getBlockState(p);
        return !s.getCollisionShape(w, p).isEmpty();
    }

    private void addJob(ServerWorld sw, BlockPos p) {
        if (jobs.containsKey(p) || jobs.size() >= 3 || !canBreak(sw, p)) return;
        float h = sw.getBlockState(p).getHardness(sw, p);
        int need = Math.max(2, Math.min(16, Math.round(h * 1.4f) + 2));
        if (rage) need = Math.max(2, need / 2);
        jobs.put(p.toImmutable(), new int[]{0, need});
    }

    /** Вызывается каждый тик: двигает работы по ломанию. */
    public void tick(ServerWorld sw) {
        anim = 0;
        if (placeCd > 0) placeCd--;
        if (e.age % 20 == 0) cleanPlaced(sw);
        if (jobs.isEmpty()) return;
        Iterator<Map.Entry<BlockPos, int[]>> it = jobs.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, int[]> en = it.next();
            BlockPos p = en.getKey();
            int[] j = en.getValue();
            if (!canBreak(sw, p) || e.squaredDistanceTo(Vec3d.ofCenter(p)) > 49.0) {
                sw.setBlockBreakingInfo(e.getId(), p, -1);
                it.remove();
                continue;
            }
            j[0]++;
            anim = Anim.MINE;
            e.getLookControl().lookAt(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
            sw.setBlockBreakingInfo(e.getId(), p, Math.min(9, (int) (10f * j[0] / j[1])));
            if (j[0] % 3 == 1) {
                BlockState st = sw.getBlockState(p);
                sw.playSound(null, p, st.getSoundGroup().getHitSound(), SoundCategory.HOSTILE, 0.9f, 0.8f);
            }
            if (j[0] >= j[1]) {
                sw.setBlockBreakingInfo(e.getId(), p, -1);
                sw.breakBlock(p, false, e);
                it.remove();
            }
        }
    }

    // ------------------------- строительство -------------------------

    private static net.minecraft.block.Block filler(ServerWorld sw) {
        if (sw.getRegistryKey() == World.NETHER) return Blocks.NETHERRACK;
        if (sw.getRegistryKey() == World.END) return Blocks.END_STONE;
        return Blocks.COBBLESTONE;
    }

    private boolean place(ServerWorld sw, BlockPos p, int lifeTicks) {
        if (placeCd > 0) return false;
        BlockState cur = sw.getBlockState(p);
        if (!cur.isAir() && cur.getFluidState().isEmpty()) return false;
        Box box = new Box(p);
        if (!sw.getEntitiesByClass(PlayerEntity.class, box, x -> true).isEmpty()) return false;
        BlockState st = filler(sw).getDefaultState();
        sw.setBlockState(p, st);
        sw.playSound(null, p, st.getSoundGroup().getPlaceSound(), SoundCategory.HOSTILE, 1f, 0.9f);
        e.swingHand(Hand.MAIN_HAND, true);
        placeCd = rage ? 2 : 3;
        placed.add(new long[]{p.asLong(), e.age + lifeTicks});
        return true;
    }

    /** Построенные блоки пропадают через ~90 секунд, чтобы мир не превращался в свалку. */
    private void cleanPlaced(ServerWorld sw) {
        Iterator<long[]> it = placed.iterator();
        while (it.hasNext()) {
            long[] pl = it.next();
            if (e.age >= pl[1]) {
                BlockPos p = BlockPos.fromLong(pl[0]);
                if (sw.isChunkLoaded(p) && sw.getBlockState(p).isOf(filler(sw))) sw.setBlockState(p, Blocks.AIR.getDefaultState());
                it.remove();
            }
        }
    }

    // ------------------------- движение напролом -------------------------

    public void step(ServerWorld sw, Vec3d target, double speed) {
        double dx = target.x - e.getX(), dz = target.z - e.getZ(), dy = target.y - e.getY();
        double hd = Math.hypot(dx, dz);
        BlockPos feet = e.getBlockPos();
        e.getLookControl().lookAt(target.x, target.y + 1.0, target.z);
        boolean wantUp = dy > 1.6, wantDown = dy < -2.0;

        // вверх: столб (прыжок + блок под ноги)
        if (wantUp && hd < 5.5) {
            pillar(sw, feet);
            return;
        }
        // вниз: копаем под себя
        if (wantDown && hd < 2.5) {
            BlockPos under = feet.down();
            if (e.isOnGround()) addJob(sw, under);
            e.getMoveControl().moveTo(e.getX(), e.getY(), e.getZ(), 0.0);
            if (hasJobs()) anim = Anim.MINE;
            return;
        }
        int sx = 0, sz = 0;
        if (hd > 0.7) {
            if (Math.abs(dx) >= Math.abs(dz)) sx = dx > 0 ? 1 : -1; else sz = dz > 0 ? 1 : -1;
        }
        if (sx == 0 && sz == 0) return;
        BlockPos front = feet.add(sx, 0, sz);
        BlockPos head = front.up();
        boolean feetSolid = solid(sw, front), headSolid = solid(sw, head);

        if (feetSolid || headSolid) {
            boolean stepUp = feetSolid && !headSolid && !solid(sw, feet.up(2)) && !wantDown;
            if (stepUp) {
                e.getJumpControl().setActive();
                e.getMoveControl().moveTo(front.getX() + 0.5, front.getY() + 1, front.getZ() + 0.5, speed);
                return;
            }
            if (feetSolid) addJob(sw, front);
            if (headSolid) addJob(sw, head);
            if (wantUp) { addJob(sw, feet.up(2)); addJob(sw, head.up()); }
            e.getMoveControl().moveTo(e.getX(), e.getY(), e.getZ(), 0.0);
            if (hasJobs()) anim = Anim.MINE;
            return;
        }
        // впереди свободно: проверяем пол
        BlockPos floor = front.down();
        boolean floorOk = solid(sw, floor) || (!sw.getFluidState(floor).isEmpty() && sw.getFluidState(floor).isIn(net.minecraft.registry.tag.FluidTags.WATER));
        boolean deep = !solid(sw, floor.down());
        if (!floorOk && !wantDown) {
            if (place(sw, floor, 20 * 90)) anim = Anim.BUILD;
            else if (placeCd > 0) anim = Anim.BUILD;
            e.getMoveControl().moveTo(e.getX(), e.getY(), e.getZ(), 0.0);   // ждём, пока появится пол
            return;
        }
        if (!floorOk && wantDown && deep && sw.getFluidState(floor).isIn(net.minecraft.registry.tag.FluidTags.LAVA)) {
            place(sw, floor, 20 * 90);
        }
        e.getMoveControl().moveTo(front.getX() + 0.5, front.getY(), front.getZ() + 0.5, speed);
    }

    private void pillar(ServerWorld sw, BlockPos feet) {
        anim = Anim.PILLAR;
        if (solid(sw, feet.up(2))) addJob(sw, feet.up(2));
        e.getMoveControl().moveTo(e.getX(), e.getY(), e.getZ(), 0.0);
        if (e.isOnGround()) {
            e.getJumpControl().setActive();
            return;
        }
        if (e.getVelocity().y < 0.2) {
            BlockPos under = BlockPos.ofFloored(e.getX(), e.getY(), e.getZ()).down();
            if (e.getY() > under.getY() + 1.02) place(sw, under, 20 * 90);
        }
    }
}
