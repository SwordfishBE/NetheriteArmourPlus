package net.netheritearmourplus.effect;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import net.minecraft.world.effect.MobEffectInstance;

/** Composes with other mods' codecs using a separate, namespaced ownership key. */
public final class ManagedEffectCodec {
    private static final String OWNER_KEY = "netheritearmourplus:effect";

    private ManagedEffectCodec() {
    }

    public static Codec<MobEffectInstance> wrap(Codec<MobEffectInstance> vanilla) {
        return vanilla.mapResult(new Codec.ResultFunction<>() {
            @Override
            public <T> DataResult<Pair<MobEffectInstance, T>> apply(
                    DynamicOps<T> ops, T input, DataResult<Pair<MobEffectInstance, T>> result) {
                NapEffectType type = ops.get(input, OWNER_KEY).flatMap(ops::getStringValue).result()
                        .map(NapEffectType::fromStorageId).orElse(null);
                return result.map(pair -> pair.mapFirst(effect -> canRestore(effect, type)
                        ? new ManagedNapEffect(type, effect.getDuration()) : effect));
            }

            @Override
            public <T> DataResult<T> coApply(
                    DynamicOps<T> ops, MobEffectInstance effect, DataResult<T> result) {
                if (!ManagedNapEffect.isOwned(effect)) {
                    return result;
                }
                String type = ((ManagedNapEffect) effect).effectType().storageId();
                return result.flatMap(encoded ->
                        ops.mergeToMap(encoded, ops.createString(OWNER_KEY), ops.createString(type)));
            }
        });
    }

    private static boolean canRestore(MobEffectInstance effect, NapEffectType type) {
        return type != null && effect.getClass() == MobEffectInstance.class
                && effect.is(type.effectHolder()) && effect.getAmplifier() == type.amplifier()
                && !effect.isAmbient() && !effect.isVisible() && !effect.showIcon()
                && effect.getDuration() > 0 && effect.getDuration() <= ManagedNapEffect.DURATION_TICKS;
    }
}
