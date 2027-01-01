package au.keal.mr_pinks;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;

public enum Mix {
    GILLS("gills", 1, 0x388DFF),
    INERTIA("creatine_overload", 2, 0xFFCA28),
    COMBUSTION("hypermetabolism", 4, 0xEF3434),
    REVERSE_RUSH("reverse_rush", 8, 0xEEEEFF),
    HUMAN_PINBALL("water_retention", 3, 0x569998),
    STEAM_PRESSURE("sugar_crash", 5, 0xA846DF),
    SHORT_TERM_MEMORY_LOSS("short_term_memory_loss", 9, 0x9CCEFF),
    WRECKING_BALL("pre_workout", 6, 0xFF7629),
    RESTLESS_LEG_SYNDROME("the_jitters", 10, 0xFFF59C),
    PRE_WORKOUT("restless_leg_syndrome", 12, 0xFF561C),
    MASS_HYSTERIA("delayed_onset_muscle_soreness", 7, 0xB65661),
    ONE_SMALL_STEP("muscle_memory", 11, 0x71D7BA),
    CHRONIC_OVERTHINKING("clinically_awake", 13, 0xDD86FF),
    RUNNING_ON_FUMES("personal_best", 14, 0xFFAF72),
    MR_PINK("mr_pink", 15, 0xFF3399);

    static final int FIRST_CAN_SPEED = 5;
    static final int EXTRA_CAN_SPEED = 3;
    static final int MAX_SPEED_LEVEL = 20;
    static final int MAX_DOSES =
            1 + Math.ceilDiv(MAX_SPEED_LEVEL - FIRST_CAN_SPEED, EXTRA_CAN_SPEED);
    static final int DURATION = 45 * 20;
    private static final Mix[] BY_MASK = new Mix[16];

    static {
        for (Mix mix : values()) BY_MASK[mix.mask] = mix;
    }

    final int mask;
    final Holder<MobEffect> effect;

    Mix(String id, int mask, int color) {
        this.mask = mask;
        // Registry IDs follow the original colour combinations for saved worlds.
        effect = PotionPack.EFFECTS.register(id, () -> new Formula(this, color));
    }

    public static Mix active(LivingEntity entity) {
        for (var instance : entity.getActiveEffects()) {
            if (instance.getEffect().value() instanceof Formula formula) return formula.mix;
        }
        return null;
    }

    static Mix combine(Mix current, Mix drink) {
        return BY_MASK[(current == null ? 0 : current.mask) | drink.mask];
    }

    static void drink(ServerPlayer player, Mix drink) {
        Mix old = active(player);
        Mix next = combine(old, drink);
        if (old != null && old != next) player.removeEffect(old.effect);
        player.addEffect(new MobEffectInstance(next.effect, DURATION));
        int previous =
                old == null
                        ? 0
                        : Math.max(
                                Integer.bitCount(old.mask),
                                Metabolism.state(player).getInt("doses"));
        int doses = Math.min(MAX_DOSES, previous + 1);
        Metabolism.sync(player, next, next == MR_PINK ? MAX_DOSES : doses);
    }

    static final class Formula extends MobEffect {
        final Mix mix;

        Formula(Mix mix, int color) {
            super(MobEffectCategory.NEUTRAL, color);
            this.mix = mix;
        }
    }
}
