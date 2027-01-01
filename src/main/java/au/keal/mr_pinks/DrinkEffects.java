package au.keal.mr_pinks;

import static au.keal.mr_pinks.Perk.*;
import static net.minecraft.world.effect.MobEffects.*;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;

// The mixture supplies colour and timing only. Components have icons but emit no particles.
final class DrinkEffects {
    private static final int FALL_AMPLIFIER = 9; // Level X
    static final int FALL_GRACE = 5 * 20;

    private record Status(Holder<MobEffect> type, int amplifier) {}

    private final Map<String, Status> levels = new LinkedHashMap<>();

    private void add(Holder<MobEffect> effect, int level) {
        levels.put(effect.getRegisteredName(), new Status(effect, level - 1));
    }

    private void add(Perk... perks) {
        for (var perk : perks) add(perk.effect, 1);
    }

    private void addGravityEffects() {
        add(GRAVITY_PULL, ITEM_MAGNET, ORBIT, GRAVITY_SLAM, ANCHORED);
    }

    private void addOverthinkingBenefits(int strikes) {
        add(BULLET_TIME, PROJECTILE_DILATION, ENEMY_SENSE, INSTANT_EATING);
        add(RAPID_STRIKES.effect, strikes);
        add(NIGHT_VISION, 1);
        add(DIG_SPEED, 255);
    }

    private void select(ServerPlayer p, Mix mix, int doses) {
        add(
                MOVEMENT_SPEED,
                Math.min(
                        Mix.MAX_SPEED_LEVEL,
                        Mix.FIRST_CAN_SPEED + (doses - 1) * Mix.EXTRA_CAN_SPEED));
        if (mix != Mix.MR_PINK) add(SHAKES.effect, doses);
        switch (mix) {
            case GILLS -> {
                add(LAND_DROWNING);
                add(WATER_BREATHING, 1);
                add(DOLPHINS_GRACE, 1);
                if (p.isUnderWater()) add(NIGHT_VISION, 1);
                if (p.getAirSupply() <= 0 && !p.getAbilities().invulnerable) add(BLINDNESS, 1);
            }
            case INERTIA ->
                    add(ZERO_FRICTION, MOMENTUM, FORWARD_ONLY, COLLISION_DAMAGE, EMERGENCY_BRAKE);
            case COMBUSTION -> {
                add(FIRE_RESISTANCE, 1);
                add(HOT_TOUCH, ABLAZE, OVERHEATING, AIR_COOLING);
            }
            case REVERSE_RUSH -> {
                add(REVERSE);
                add(JUMP, 4);
            }
            case HUMAN_PINBALL -> add(ELASTIC_COLLISION, REBOUND, BUMPER, DAMPENING);
            case STEAM_PRESSURE -> add(PRESSURE, RELEASE, SAFETY_VALVE, STEAM_BLAST);
            case SHORT_TERM_MEMORY_LOSS -> add(REWIND, SELECTIVE_MEMORY);
            case WRECKING_BALL ->
                    add(RAM, BULLDOZER, ANCHORED, COLLISION_DAMAGE, CONCUSSION, THICK_SKIN);
            case RESTLESS_LEG_SYNDROME -> add(AUTO_RUN, AUTO_VAULT, DASH, LONG_JUMP);
            case PRE_WORKOUT -> {
                add(HEAVY_HIT, POWER_SHOT, LAUNCH, RECOIL, BALLISTIC_RECOIL, MINING_RECOIL);
            }
            case MASS_HYSTERIA -> {
                addGravityEffects();
                add(THICK_SKIN.effect, 2);
            }
            case ONE_SMALL_STEP -> {
                add(LOW_GRAVITY, AIR_CONTROL, DOUBLE_JUMP, STOMP);
                add(JUMP, 4);
            }
            case CHRONIC_OVERTHINKING -> {
                addOverthinkingBenefits(4);
                add(INSOMNIA);
            }
            case RUNNING_ON_FUMES ->
                    add(
                            SURFACE_TENSION,
                            LAVA_STRIDE,
                            WALL_RUN,
                            AIR_RUN,
                            SECOND_WIND,
                            RUNNERS_HIGH,
                            JELLY_LEGS);
            case MR_PINK -> {
                addGravityEffects();
                addOverthinkingBenefits(100);
                add(INVULNERABLE, PURITY, FULL_HEALTH);
                add(WATER_BREATHING, 1);
                add(SATURATION, 1);
                add(DAMAGE_BOOST, 33);
                add(LONG_REACH.effect, 18); // +50% per level gives 10x total reach.
                if (!p.getAbilities().flying) {
                    add(DOLPHINS_GRACE, 1);
                    add(JUMP, 4);
                    add(AUTO_RUN, AUTO_VAULT, LOW_GRAVITY, AIR_CONTROL, DOUBLE_JUMP, STOMP);
                    add(SURFACE_TENSION, LAVA_STRIDE, WALL_RUN, AIR_RUN);
                    add(PRESSURE, RELEASE, STEAM_BLAST, RAM, BULLDOZER);
                }
            }
        }
    }

    // Leave effects supplied or extended by other sources alone.
    private static boolean owns(
            CompoundTag owned, String key, MobEffectInstance effect, int previousTime) {
        return owned.contains(key)
                && effect.isAmbient()
                && !effect.isVisible()
                && !effect.isInfiniteDuration()
                && effect.getDuration() <= previousTime
                && effect.getAmplifier() == owned.getInt(key);
    }

    static void sync(ServerPlayer p, Mix mix, CompoundTag data, int doses) {
        // Feather Falling has its own timer so ordinary mixture cleanup leaves the last five
        // seconds intact.
        var owned = data.getCompound("effects");
        owned.remove(FEATHER_FALLING.effect.getRegisteredName());
        int remaining = mix == null ? 0 : p.getEffect(mix.effect).getDuration();
        // Bring longer timers saved by older versions under the same cap.
        boolean overCap = remaining > Mix.DURATION;
        if (overCap) {
            p.removeEffect(mix.effect);
            p.addEffect(new MobEffectInstance(mix.effect, Mix.DURATION));
        }
        int duration = Math.min(remaining, Mix.DURATION);
        var feather = p.getEffect(FEATHER_FALLING.effect);
        if (overCap && feather != null) {
            p.removeEffect(FEATHER_FALLING.effect);
            feather = null;
        }
        if (mix != null
                && (feather == null
                        || feather.getAmplifier() < FALL_AMPLIFIER
                        || feather.getDuration() < duration + FALL_GRACE)) {
            p.addEffect(
                    new MobEffectInstance(
                            FEATHER_FALLING.effect,
                            duration + FALL_GRACE,
                            FALL_AMPLIFIER,
                            true,
                            false,
                            true));
        } else if (mix == null
                && data.getInt("remaining") > 0
                && feather != null
                && feather.getDuration() > FALL_GRACE
                && feather.isAmbient()
                && !feather.isVisible()
                && feather.getAmplifier() == FALL_AMPLIFIER) {
            // The mixture was cleared early without clearing Feather Falling itself.
            p.removeEffect(FEATHER_FALLING.effect);
            p.addEffect(
                    new MobEffectInstance(
                            FEATHER_FALLING.effect, FALL_GRACE, FALL_AMPLIFIER, true, false, true));
        }

        // Only reconsider conditional statuses when the condition changes. A separately
        // cleared component stays cleared until the next drink or phase transition.
        int phase =
                mix == null
                        ? 0
                        : switch (mix) {
                            case MR_PINK -> p.getAbilities().flying ? 7 : 9;
                            case CHRONIC_OVERTHINKING -> 1;
                            case PRE_WORKOUT -> 2;
                            case INERTIA, WRECKING_BALL ->
                                    1; // Refresh saved mixtures with older component lists.
                            case GILLS ->
                                    (p.isUnderWater() ? 1 : 0) | (p.getAirSupply() <= 0 ? 2 : 0);
                            default -> 0;
                        };
        if (!overCap
                && doses == 0
                && data.contains("doses")
                && data.getInt("doses") <= Mix.MAX_DOSES
                && data.contains("phase")
                && phase == data.getInt("phase")) return;
        if (doses == 0 && mix != null) {
            doses =
                    mix == Mix.MR_PINK
                            ? Mix.MAX_DOSES
                            : Math.max(data.getInt("doses"), Integer.bitCount(mix.mask));
        }
        doses = Math.min(doses, Mix.MAX_DOSES);
        data.putInt("doses", doses);
        data.putInt("phase", phase);
        var wanted = new DrinkEffects();
        if (mix != null) wanted.select(p, mix, doses);
        int previousTime = data.getInt("remaining");
        data.putInt("remaining", duration);
        for (var current : java.util.List.copyOf(p.getActiveEffects())) {
            var type = current.getEffect();
            String key = type.getRegisteredName();
            if (!owns(owned, key, current, previousTime)) continue;
            var next = wanted.levels.get(key);
            if (overCap || next == null || next.amplifier != current.getAmplifier()) {
                p.removeEffect(type);
            }
        }
        var applied = new CompoundTag();
        wanted.levels.forEach(
                (key, status) -> {
                    var current = p.getEffect(status.type);
                    // Vanilla can keep a longer, weaker Speed or Haste instance hidden until the
                    // drink expires.
                    boolean upgrade =
                            current != null
                                    && (status.type == MOVEMENT_SPEED || status.type == DIG_SPEED)
                                    && current.getAmplifier() < status.amplifier;
                    if (current != null && !upgrade && !owns(owned, key, current, previousTime))
                        return;
                    if (current == null || upgrade || current.getDuration() < duration) {
                        p.addEffect(
                                new MobEffectInstance(
                                        status.type,
                                        duration,
                                        status.amplifier,
                                        true,
                                        false,
                                        true));
                    }
                    applied.putInt(key, status.amplifier);
                });
        data.put("effects", applied);
    }
}
