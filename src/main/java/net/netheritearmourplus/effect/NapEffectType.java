package net.netheritearmourplus.effect;

import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.netheritearmourplus.NetheriteArmourPlus;

import java.util.Arrays;
import java.util.Locale;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * All player-toggleable effects supported by /nap.
 */
public enum NapEffectType {
    HASTE_1("haste1", "Haste 1", 0, () -> MobEffects.HASTE),
    HASTE_2("haste2", "Haste 2", 1, () -> MobEffects.HASTE),
    SPEED_1("speed1", "Speed 1", 0, () -> MobEffects.SPEED),
    SPEED_2("speed2", "Speed 2", 1, () -> MobEffects.SPEED),
    JUMP_BOOST_1("jump_boost1", "Jump Boost 1", 0, () -> MobEffects.JUMP_BOOST),
    JUMP_BOOST_2("jump_boost2", "Jump Boost 2", 1, () -> MobEffects.JUMP_BOOST),
    FIRE_RESISTANCE("fire_resistance", "Fire Resistance", 0, () -> MobEffects.FIRE_RESISTANCE),
    WATER_BREATHING("water_breathing", "Water Breathing", 0, () -> MobEffects.WATER_BREATHING),
    INVISIBILITY("invisibility", "Invisibility", 0, () -> MobEffects.INVISIBILITY),
    SLOW_FALLING("slow_falling", "Slow Falling", 0, () -> MobEffects.SLOW_FALLING),
    NIGHT_VISION("night_vision", "Night Vision", 0, () -> MobEffects.NIGHT_VISION);

    private final String commandName;
    private final String displayName;
    private final String permissionNode;
    private final Identifier permissionId;
    private final int amplifier;
    private final Supplier<Holder<MobEffect>> effectHolderSupplier;

    NapEffectType(
            String commandName,
            String displayName,
            int amplifier,
            Supplier<Holder<MobEffect>> effectHolderSupplier
    ) {
        this.commandName = commandName;
        this.displayName = displayName;
        this.permissionId = NetheriteArmourPlus.id("effect." + commandName);
        this.permissionNode = permissionId.getNamespace() + "." + permissionId.getPath();
        this.amplifier = amplifier;
        this.effectHolderSupplier = effectHolderSupplier;
    }

    public String commandName() {
        return commandName;
    }

    public String displayName() {
        return displayName;
    }

    public String permissionNode() {
        return permissionNode;
    }

    public Identifier permissionId() {
        return permissionId;
    }

    public int amplifier() {
        return amplifier;
    }

    public Holder<MobEffect> effectHolder() {
        return effectHolderSupplier.get();
    }

    public String storageId() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static NapEffectType fromStorageId(String id) {
        return Arrays.stream(values())
                .filter(effect -> effect.storageId().equalsIgnoreCase(id))
                .findFirst()
                .orElse(null);
    }

    public static Map<Holder<MobEffect>, NapEffectType> selectStrongest(
            EnumSet<NapEffectType> enabled, Predicate<NapEffectType> allowed) {
        Map<Holder<MobEffect>, NapEffectType> selected = new LinkedHashMap<>();
        for (NapEffectType effect : enabled) {
            if (allowed.test(effect)) {
                selected.merge(effect.effectHolder(), effect,
                        (first, second) -> first.amplifier() >= second.amplifier() ? first : second);
            }
        }
        return selected;
    }
}
