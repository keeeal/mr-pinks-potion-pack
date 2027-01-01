package au.keal.mr_pinks;

import static net.minecraft.world.effect.MobEffectCategory.*;
import static net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.*;
import static net.minecraft.world.entity.ai.attributes.Attributes.*;

import java.util.Locale;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

public enum Perk {
    SHAKES(HARMFUL),
    LAND_DROWNING(HARMFUL),
    REVERSE(HARMFUL),
    ZERO_FRICTION(HARMFUL),
    MOMENTUM(HARMFUL),
    FORWARD_ONLY(HARMFUL),
    ANCHORED,
    COLLISION_DAMAGE(HARMFUL),
    EMERGENCY_BRAKE,
    HOT_TOUCH,
    ABLAZE(HARMFUL),
    OVERHEATING(HARMFUL),
    AIR_COOLING,
    ELASTIC_COLLISION,
    REBOUND,
    FEATHER_FALLING(BENEFICIAL, "safe_landing"),
    BUMPER,
    DAMPENING,
    PRESSURE,
    RELEASE,
    SAFETY_VALVE(HARMFUL),
    STEAM_BLAST,
    REWIND(HARMFUL),
    SELECTIVE_MEMORY,
    RAM,
    BULLDOZER,
    CONCUSSION(HARMFUL),
    THICK_SKIN,
    AUTO_RUN,
    AUTO_VAULT,
    DASH(HARMFUL),
    LONG_JUMP,
    HEAVY_HIT,
    POWER_SHOT,
    LAUNCH,
    RECOIL(HARMFUL),
    BALLISTIC_RECOIL(HARMFUL),
    MINING_RECOIL(HARMFUL),
    GRAVITY_PULL,
    ITEM_MAGNET,
    ORBIT,
    GRAVITY_SLAM,
    LOW_GRAVITY,
    AIR_CONTROL,
    DOUBLE_JUMP,
    STOMP,
    BULLET_TIME,
    PROJECTILE_DILATION,
    ENEMY_SENSE,
    INSTANT_EATING,
    INSOMNIA(HARMFUL),
    SURFACE_TENSION,
    LAVA_STRIDE,
    WALL_RUN,
    AIR_RUN,
    SECOND_WIND,
    RUNNERS_HIGH,
    JELLY_LEGS(HARMFUL),
    RAPID_STRIKES,
    LONG_REACH,
    INVULNERABLE,
    PURITY,
    FULL_HEALTH;

    public final Holder<MobEffect> effect;

    Perk() {
        this(BENEFICIAL);
    }

    Perk(MobEffectCategory category) {
        this(category, null);
    }

    Perk(MobEffectCategory category, String legacyId) {
        String id = legacyId == null ? name().toLowerCase(Locale.ROOT) : legacyId;
        effect = PotionPack.EFFECTS.register(id, () -> create(category, id));
    }

    public boolean on(LivingEntity entity) {
        return entity.hasEffect(effect);
    }

    int level(LivingEntity entity) {
        var instance = entity.getEffect(effect);
        return instance == null ? 0 : instance.getAmplifier() + 1;
    }

    public static int strikeMultiplier(LivingEntity entity) {
        return 1 + RAPID_STRIKES.level(entity);
    }

    private static final class ComponentEffect extends MobEffect {
        ComponentEffect(MobEffectCategory category) {
            super(category, category == HARMFUL ? 0xED4558 : 0xFF68BC);
        }
    }

    static boolean anyActive(LivingEntity entity) {
        for (var type : entity.getActiveEffectsMap().keySet())
            if (!FEATHER_FALLING.effect.equals(type) && type.value() instanceof ComponentEffect)
                return true;
        return false;
    }

    private MobEffect create(MobEffectCategory category, String name) {
        var id = ResourceLocation.fromNamespaceAndPath(PotionPack.MOD_ID, name);
        MobEffect status = new ComponentEffect(category);
        switch (this) {
            case AUTO_VAULT -> status.addAttributeModifier(STEP_HEIGHT, id, 2.9, ADD_VALUE);
            case ANCHORED -> status.addAttributeModifier(KNOCKBACK_RESISTANCE, id, 1, ADD_VALUE);
            case LONG_REACH ->
                    status.addAttributeModifier(
                                    BLOCK_INTERACTION_RANGE, id, .5, ADD_MULTIPLIED_TOTAL)
                            .addAttributeModifier(
                                    ENTITY_INTERACTION_RANGE, id, .5, ADD_MULTIPLIED_TOTAL);
            case LOW_GRAVITY ->
                    status.addAttributeModifier(GRAVITY, id, -.75, ADD_MULTIPLIED_TOTAL);
            case RAPID_STRIKES ->
                    status.addAttributeModifier(ATTACK_SPEED, id, 1, ADD_MULTIPLIED_TOTAL);
            default -> {}
        }
        return status;
    }
}
