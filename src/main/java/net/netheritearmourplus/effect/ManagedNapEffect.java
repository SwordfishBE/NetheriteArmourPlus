package net.netheritearmourplus.effect;

import net.minecraft.world.effect.MobEffectInstance;

/** Ownership belongs to this effect instance, including after saving and loading. */
public final class ManagedNapEffect extends MobEffectInstance {
    public static final int DURATION_TICKS = 340;
    private boolean owned = true;
    private final NapEffectType effectType;

    public ManagedNapEffect(NapEffectType effectType, int duration) {
        super(effectType.effectHolder(), duration, effectType.amplifier(), false, false, false);
        this.effectType = effectType;
    }

    @Override
    public boolean update(MobEffectInstance incoming) {
        // Vanilla merges external effects in place, including identical hidden effects.
        owned = false;
        return super.update(incoming);
    }

    public NapEffectType effectType() {
        return effectType;
    }

    public static boolean isOwned(MobEffectInstance effect) {
        return effect instanceof ManagedNapEffect managed && managed.owned;
    }
}
