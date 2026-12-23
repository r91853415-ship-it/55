package dev.sonicexe;

import dev.sonicexe.entity.SonicExeEntity;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.Vec3d;

/** Особые свойства предметов-наград. */
public final class Artifacts {
    private Artifacts() {}

    public static void init() {
        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack st = player.getStackInHand(hand);
            String tag = Loot.tagOf(st);
            if (tag.isEmpty()) return TypedActionResult.pass(st);
            if (world.isClient) return TypedActionResult.success(st);
            if (!(world instanceof ServerWorld sw)) return TypedActionResult.pass(st);

            switch (tag) {
                case "ring" -> {
                    st.decrement(1);
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 200, 0));
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 60, 0));
                    sw.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 1f, 1.4f);
                    player.sendMessage(Text.literal("\u00a76+ Кольцо"), true);
                    return TypedActionResult.success(st);
                }
                case "blade" -> {
                    if (player.getItemCooldownManager().isCoolingDown(st.getItem())) return TypedActionResult.fail(st);
                    player.getItemCooldownManager().set(st.getItem(), 200);
                    Vec3d v = player.getRotationVector();
                    Vec3d f = new Vec3d(v.x, 0, v.z).normalize();
                    player.addVelocity(f.x * 1.3, 0.25, f.z * 1.3);
                    player.velocityModified = true;
                    sw.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_ENDER_DRAGON_FLAP, SoundCategory.PLAYERS, 1f, 1.8f);
                    return TypedActionResult.success(st);
                }
                case "chilidog" -> {
                    st.decrement(1);
                    player.heal(6f);
                    player.getHungerManager().add(4, 0.4f);
                    sw.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_GENERIC_EAT, SoundCategory.PLAYERS, 1f, 1f);
                    return TypedActionResult.success(st);
                }
                case "spdboost" -> { st.decrement(1); player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 800, 0)); ding(sw, player); return TypedActionResult.success(st); }
                case "spring" -> {
                    st.decrement(1);
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, 500, 2));
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 500, 0));
                    ding(sw, player);
                    return TypedActionResult.success(st);
                }
                case "bubble" -> { st.decrement(1); player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 400, 0)); ding(sw, player); return TypedActionResult.success(st); }
                case "xp" -> { st.decrement(1); player.addExperienceLevels(5); ding(sw, player); return TypedActionResult.success(st); }
                case "radar" -> {
                    SonicExeEntity e = SonicExeEntity.nearestTo(sw, player.getPos());
                    if (e == null) { player.sendMessage(Text.literal("\u00a77Радар молчит."), true); return TypedActionResult.fail(st); }
                    st.decrement(1);
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 400, 0));
                    player.sendMessage(Text.literal("\u00a7eSonic.exe в " + Math.round(e.distanceTo(player)) + " м"), true);
                    ding(sw, player);
                    return TypedActionResult.success(st);
                }
                case "smoke" -> {
                    SonicExeEntity e = SonicExeEntity.nearestTo(sw, player.getPos());
                    st.decrement(1);
                    sw.spawnParticles(net.minecraft.particle.ParticleTypes.LARGE_SMOKE, player.getX(), player.getY() + 1, player.getZ(), 80, 1.2, 1, 1.2, 0.02);
                    sw.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.PLAYERS, 0.6f, 1.6f);
                    if (e != null && e.distanceTo(player) < 40) e.loseTrack();
                    return TypedActionResult.success(st);
                }
                default -> {
                    if (tag.startsWith("emerald:")) { useEmerald(player, sw, st); return TypedActionResult.success(st); }
                }
            }
            return TypedActionResult.pass(st);
        });
    }

    private static void ding(ServerWorld sw, PlayerEntity p) {
        sw.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 1f, 1.2f);
    }

    private static void useEmerald(PlayerEntity p, ServerWorld sw, ItemStack st) {
        boolean all = true;
        for (int i = 0; i < 7; i++) if (Loot.count(p, "emerald:" + i) < 1) all = false;
        if (all) {
            for (int i = 0; i < 7; i++) Loot.take(p, "emerald:" + i, 1);
            int t = 20 * 45;
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, t, 1));
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, t, 0));
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, t, 0));
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, t, 0));
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, t, 1));
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, t, 0));
            sw.getServer().getPlayerManager().broadcast(Text.literal("\u00a7e\u00a7l" + p.getName().getString() + " стал СУПЕР-СОНИКОМ!"), false);
            sw.playSound(null, p.getBlockPos(), SoundEvents.ITEM_TOTEM_USE, SoundCategory.PLAYERS, 1.5f, 1f);
            SonicExeEntity e = SonicExeEntity.nearestTo(sw, p.getPos());
            if (e != null) Lines.speak(p, "Нет... только не это...");
        } else {
            st.decrement(1);
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 400, 0));
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, 400, 0));
            sw.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 1f, 0.8f);
            p.sendMessage(Text.literal("\u00a7aСила Хаоса: 20 сек"), true);
        }
    }

    /** Пассивные эффекты надетых артефактов (раз в секунду). */
    public static void passives(MinecraftServer server) {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (Loot.tagOf(p.getEquippedStack(EquipmentSlot.FEET)).equals("sneakers"))
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 100, 0, false, false, true));
            if (Loot.tagOf(p.getEquippedStack(EquipmentSlot.HEAD)).equals("goggles"))
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 260, 0, false, false, true));
        }
    }
}
