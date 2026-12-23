package dev.sonicexe;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.StringJoiner;
import java.util.function.Supplier;

/** Награды за победу над Sonic.exe: предметы с особыми свойствами (см. Artifacts). */
public final class Loot {
    private Loot() {}
    public static final String KEY = "sonicexe";

    private static final String[][] EMERALDS = {
            {"Синий", "\u00a79"}, {"Красный", "\u00a7c"}, {"Зелёный", "\u00a7a"}, {"Жёлтый", "\u00a7e"},
            {"Белый", "\u00a7f"}, {"Голубой", "\u00a7b"}, {"Фиолетовый", "\u00a75"}};

    public static String tagOf(ItemStack s) {
        NbtCompound n = s.getNbt();
        return (n != null && n.contains(KEY, NbtElement.STRING_TYPE)) ? n.getString(KEY) : "";
    }

    /** CustomModelData предмета-награды: по нему клиент выбирает собственную текстуру (assets/sonicexe/textures/item). */
    static int modelData(String tag) {
        if (tag.startsWith("emerald:")) { try { return 10 + Integer.parseInt(tag.substring(8)); } catch (NumberFormatException e) { return 0; } }
        return switch (tag) {
            case "ring" -> 1; case "ring_mg" -> 2; case "ring_rain" -> 3; case "emerald_mg" -> 17;
            case "sneakers" -> 20; case "goggles" -> 21; case "blade" -> 22; case "wings" -> 23; case "totem" -> 24; case "apple" -> 25;
            case "chilidog" -> 30; case "spdboost" -> 31; case "spring" -> 32; case "bubble" -> 33;
            case "radar" -> 34; case "smoke" -> 35; case "xp" -> 36;
            default -> 0;
        };
    }

    static ItemStack mk(Item item, String tag, String name, int count, String... lore) {
        ItemStack s = new ItemStack(item, count);
        s.getOrCreateNbt().putString(KEY, tag);
        int cmd = modelData(tag);
        if (cmd > 0) s.getOrCreateNbt().putInt("CustomModelData", cmd);   // своя текстура (см. assets/.../models/item)
        s.setCustomName(Text.literal(name).styled(st -> st.withItalic(false)));
        if (lore.length > 0) {
            NbtList l = new NbtList();
            for (String line : lore) l.add(NbtString.of(Text.Serializer.toJson(Text.literal(line).styled(st -> st.withItalic(false)))));
            s.getOrCreateSubNbt("display").put("Lore", l);
        }
        return s;
    }

    private static ItemStack ench(ItemStack s, Object... pairs) {
        for (int i = 0; i < pairs.length; i += 2) s.addEnchantment((Enchantment) pairs[i], (Integer) pairs[i + 1]);
        return s;
    }

    public static ItemStack ring(int n) { return mk(Items.GOLD_NUGGET, "ring", "\u00a76Золотое кольцо", n, "\u00a77ПКМ — немного щита и лечения"); }
    public static ItemStack ringMg() { return mk(Items.GOLD_NUGGET, "ring_mg", "\u00a7eКольцо (мини-игра)", 1, "\u00a77Собери все, пока Sonic.exe не поймал тебя"); }
    public static ItemStack emerald(int i) {
        return mk(Items.EMERALD, "emerald:" + i, EMERALDS[i][1] + "Изумруд Хаоса: " + EMERALDS[i][0], 1,
                "\u00a77ПКМ — сила Хаоса", "\u00a77Собери все 7 — станешь Супер-Соником");
    }

    /** Снаряжение стало скромнее: алмаз вместо незерита, низкие уровни, без починки. */
    private static final List<Supplier<ItemStack>> GEAR = List.of(
            () -> ench(mk(Items.DIAMOND_BOOTS, "sneakers", "\u00a79Скоростные кроссовки", 1, "\u00a77Надеты: Скорость I"),
                    Enchantments.PROTECTION, 2, Enchantments.FEATHER_FALLING, 3, Enchantments.UNBREAKING, 2),
            () -> ench(mk(Items.DIAMOND_HELMET, "goggles", "\u00a76Очки Доктора Эггмана", 1, "\u00a77Надеты: Ночное зрение"),
                    Enchantments.PROTECTION, 2, Enchantments.RESPIRATION, 2, Enchantments.UNBREAKING, 2),
            () -> ench(mk(Items.DIAMOND_SWORD, "blade", "\u00a7bКлинок Спин-Даша", 1, "\u00a77ПКМ — рывок вперёд (откат 10 с)"),
                    Enchantments.SHARPNESS, 2, Enchantments.FIRE_ASPECT, 1, Enchantments.UNBREAKING, 2),
            () -> ench(mk(Items.ELYTRA, "wings", "\u00a7eХвосты Тейлза", 1, "\u00a77Лети, как Тейлз"),
                    Enchantments.UNBREAKING, 1),
            () -> mk(Items.TOTEM_OF_UNDYING, "totem", "\u00a76Кольцо Жизни", 1, "\u00a77Ещё один шанс"));

    // ---------- расходники (ПКМ), все слабые и короткие ----------
    public static ItemStack chiliDog(int n) { return mk(Items.COOKED_PORKCHOP, "chilidog", "\u00a7cЧили-дог", n, "\u00a77ПКМ — +3 сердца и немного еды"); }
    public static ItemStack speedBoost(int n) { return mk(Items.SUGAR, "spdboost", "\u00a7bСпидбуст", n, "\u00a77ПКМ — Скорость I на 40 с"); }
    public static ItemStack spring(int n) { return mk(Items.SLIME_BALL, "spring", "\u00a7aПружина", n, "\u00a77ПКМ — высокий прыжок и мягкое падение (25 с)"); }
    public static ItemStack shield(int n) { return mk(Items.HEART_OF_THE_SEA, "bubble", "\u00a79Энергощит", n, "\u00a77ПКМ — Сопротивление I на 20 с"); }
    public static ItemStack radar(int n) { return mk(Items.ECHO_SHARD, "radar", "\u00a7eРадар Тейлза", n, "\u00a77ПКМ — Sonic.exe светится 20 с"); }
    public static ItemStack smoke(int n) { return mk(Items.FIREWORK_STAR, "smoke", "\u00a77Дымовая бомба Эггмана", n, "\u00a77ПКМ — Sonic.exe теряет тебя на 8 с"); }
    public static ItemStack xpToken(int n) { return mk(Items.EXPERIENCE_BOTTLE, "xp", "\u00a7aЗнак опыта", n, "\u00a77ПКМ — +5 уровней"); }
    public static ItemStack emeraldMg() { return mk(Items.EMERALD, "emerald_mg", "\u00a7dИзумруд Хаоса (мини-игра)", 1, "\u00a77Держи его в руках, пока Sonic.exe идёт на звук"); }
    public static ItemStack ringRain() { return mk(Items.GOLD_NUGGET, "ring_rain", "\u00a7eКольцо (мини-игра)", 1, "\u00a77Лови, пока не растаяли"); }

    private static final List<Supplier<ItemStack>> CONSUMABLES = List.of(
            () -> chiliDog(2), () -> speedBoost(1), () -> spring(1), () -> shield(1), () -> radar(1), () -> smoke(1), () -> xpToken(1));

    private static ItemStack material(ServerWorld w) {
        return switch (w.random.nextInt(8)) {
            case 0 -> new ItemStack(Items.IRON_INGOT, 3 + w.random.nextInt(4));
            case 1 -> new ItemStack(Items.GOLD_INGOT, 2 + w.random.nextInt(3));
            case 2 -> new ItemStack(Items.REDSTONE, 8 + w.random.nextInt(9));
            case 3 -> new ItemStack(Items.LAPIS_LAZULI, 6 + w.random.nextInt(7));
            case 4 -> new ItemStack(Items.ARROW, 10 + w.random.nextInt(11));
            case 5 -> new ItemStack(Items.COOKED_BEEF, 5 + w.random.nextInt(4));
            case 6 -> new ItemStack(Items.COAL, 8 + w.random.nextInt(9));
            default -> new ItemStack(Items.AMETHYST_SHARD, 4 + w.random.nextInt(5));
        };
    }

    public static int count(PlayerEntity p, String tag) {
        int n = 0;
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack s = inv.getStack(i);
            if (tagOf(s).equals(tag)) n += s.getCount();
        }
        return n;
    }

    public static void take(PlayerEntity p, String tag, int count) {
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.size() && count > 0; i++) {
            ItemStack s = inv.getStack(i);
            if (tagOf(s).equals(tag)) {
                int t = Math.min(count, s.getCount());
                s.decrement(t);
                count -= t;
            }
        }
    }

    /** tier 1..3. Призов стало больше, но каждый скромнее: изумруды редки, снаряжение -- не всегда. */
    public static void give(PlayerEntity p, int tier, Vec3d at) {
        if (!(p.getWorld() instanceof ServerWorld w)) return;
        List<ItemStack> drops = new ArrayList<>();
        drops.add(ring(2 + tier * 2));
        if (tier >= 2) drops.add(mk(Items.GOLDEN_APPLE, "apple", "\u00a76Яблоко Хаоса", 1));

        // расходники
        List<Supplier<ItemStack>> cons = new ArrayList<>(CONSUMABLES);
        Collections.shuffle(cons);
        for (int i = 0; i < 1 + tier; i++) drops.add(cons.get(i).get());

        // изумруды Хаоса
        int em = tier == 1 ? (w.random.nextInt(4) == 0 ? 1 : 0) : tier == 2 ? (w.random.nextBoolean() ? 1 : 0) : (w.random.nextInt(10) < 3 ? 2 : 1);
        List<Integer> ids = new ArrayList<>(List.of(0, 1, 2, 3, 4, 5, 6));
        Collections.shuffle(ids);
        for (int i = 0; i < em; i++) drops.add(emerald(ids.get(i)));

        // снаряжение
        int gearCount = tier == 1 ? 0 : tier == 2 ? (w.random.nextInt(100) < 35 ? 1 : 0) : (w.random.nextInt(4) == 0 ? 2 : 1);
        List<Supplier<ItemStack>> gear = new ArrayList<>(GEAR.subList(0, tier >= 3 ? GEAR.size() : GEAR.size() - 1));   // тотем только за уровень 3
        Collections.shuffle(gear);
        for (int i = 0; i < gearCount; i++) drops.add(gear.get(i).get());

        // материалы
        for (int i = 0; i < 1 + tier / 2 + 1; i++) drops.add(material(w));
        if (tier >= 3 && w.random.nextBoolean()) drops.add(new ItemStack(Items.DIAMOND, 1));

        StringJoiner names = new StringJoiner("\u00a77, \u00a7f");
        for (ItemStack s : drops) {
            ItemEntity ie = new ItemEntity(w, at.x + (w.random.nextDouble() - 0.5) * 2, at.y + 0.6, at.z + (w.random.nextDouble() - 0.5) * 2, s);
            ie.setToDefaultPickupDelay();
            ie.setGlowing(true);
            w.spawnEntity(ie);
            names.add(s.getName().getString());
        }
        w.playSound(null, BlockPos.ofFloored(at), SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 1.2f, 1f);
        p.sendMessage(Text.literal("\u00a7e✦ Награда (ур. " + tier + "): \u00a7f" + names), false);
    }
}
