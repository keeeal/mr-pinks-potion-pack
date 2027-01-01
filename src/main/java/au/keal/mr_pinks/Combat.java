package au.keal.mr_pinks;

import static au.keal.mr_pinks.Perk.*;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;

@EventBusSubscriber(modid = PotionPack.MOD_ID)
public final class Combat {
    private static final String POWER_SHOT_KEY = "mr_pinks:power_shot";
    private static final ResourceKey<DamageType> RECOIL_DAMAGE =
            ResourceKey.create(
                    Registries.DAMAGE_TYPE,
                    ResourceLocation.fromNamespaceAndPath(PotionPack.MOD_ID, "recoil"));

    public static boolean isTarget(Player user, Entity target) {
        return target != user
                && (target instanceof Mob || target instanceof Player && !target.isSpectator());
    }

    static void igniteContacts(ServerPlayer p) {
        // Include touching faces, even when collision resolution keeps the boxes just apart.
        for (var target :
                p.serverLevel()
                        .getEntitiesOfClass(
                                LivingEntity.class,
                                p.getBoundingBox().inflate(.05),
                                e -> isTarget(p, e) && e.isAlive() && !e.fireImmune())) {
            if (target instanceof ServerPlayer other
                    && (other.getAbilities().invulnerable || !other.canHarmPlayer(p))) continue;
            target.igniteForSeconds(4);
        }
    }

    @SubscribeEvent
    static void incoming(LivingIncomingDamageEvent event) {
        var source = event.getSource();
        if (source.is(DamageTypeTags.IS_FALL)
                && event.getEntity().hasEffect(FEATHER_FALLING.effect)) {
            event.setCanceled(true);
            return;
        }
        if (source.getDirectEntity() instanceof Projectile shot
                && shot.getPersistentData().getBoolean(POWER_SHOT_KEY))
            event.setAmount(event.getAmount() * 2);
        if (source.getDirectEntity() instanceof ServerPlayer p && isTarget(p, event.getEntity())) {
            if (HEAVY_HIT.on(p)) event.setAmount(event.getAmount() * 5);
        }
        if (!(event.getEntity() instanceof ServerPlayer p)
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (INVULNERABLE.on(p)) event.setCanceled(true);
        if (THICK_SKIN.on(p)) event.setAmount(event.getAmount() * damageMultiplier(p));
    }

    private static float damageMultiplier(ServerPlayer p) {
        return switch (THICK_SKIN.level(p)) {
            case 0 -> 1f;
            case 2 -> .1f;
            default -> .25f;
        };
    }

    static void wallImpact(ServerPlayer p, double speed) {
        if (COLLISION_DAMAGE.on(p)) {
            // Compensate for Iron Hide so Gold + Red loses two hearts at any impact speed.
            float damage =
                    Mix.active(p) == Mix.WRECKING_BALL
                            ? 4f / damageMultiplier(p)
                            : (float) (speed * 16);
            p.hurt(p.damageSources().flyIntoWall(), damage);
        }
        if (CONCUSSION.on(p)) p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 60));
    }

    @SubscribeEvent
    static void damage(LivingDamageEvent.Post event) {
        if (!(event.getSource().getDirectEntity() instanceof ServerPlayer p)
                || !isTarget(p, event.getEntity())
                || event.getNewDamage() <= 0) return;
        var target = event.getEntity();
        if (LAUNCH.on(p) || RECOIL.on(p)) {
            Vec3 dir = target.position().subtract(p.position()).multiply(1, 0, 1).normalize();
            if (LAUNCH.on(p)) {
                target.setDeltaMovement(dir.scale(3).add(0, .7, 0));
                target.hurtMarked = true;
            }
            if (RECOIL.on(p)) recoil(p, dir.scale(-.8).add(0, .3, 0));
        }
    }

    @SubscribeEvent
    static void shot(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk()
                || !(event.getEntity() instanceof Projectile shot)
                || !(shot.getOwner() instanceof ServerPlayer p)) return;
        boolean arrowShot =
                shot instanceof AbstractArrow arrow
                        && arrow.getWeaponItem() != null
                        && (arrow.getWeaponItem().getItem() instanceof BowItem
                                || arrow.getWeaponItem().getItem() instanceof CrossbowItem);
        boolean rocketShot =
                shot instanceof FireworkRocketEntity rocket
                        && rocket.isShotAtAngle()
                        && p.isHolding(stack -> stack.getItem() instanceof CrossbowItem);
        if (POWER_SHOT.on(p) && (arrowShot || rocketShot))
            shot.getPersistentData().putBoolean(POWER_SHOT_KEY, true);
        if (!BALLISTIC_RECOIL.on(p)
                || !(shot instanceof AbstractArrow || shot instanceof FireworkRocketEntity)
                || !(p.getUseItem().getItem() instanceof BowItem
                        || p.getMainHandItem().getItem() instanceof ProjectileWeaponItem
                        || p.getOffhandItem().getItem() instanceof ProjectileWeaponItem)) return;
        recoil(p, shot.getDeltaMovement().normalize().scale(-1.2));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void miningRecoil(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START
                || !(event.getEntity() instanceof ServerPlayer p)
                || !MINING_RECOIL.on(p)
                || p.isSpectator()
                || !p.canInteractWithBlock(event.getPos(), 1.0)) return;

        var pos = event.getPos();
        var state = p.level().getBlockState(pos);
        if (state.isAir()
                || state.getDestroySpeed(p.level(), pos) < 0
                || !p.level().mayInteract(p, pos)) return;
        var tool = p.getMainHandItem();
        // Dirt and logs drop by hand, but still have a preferred tool.
        boolean preferred =
                state.is(BlockTags.MINEABLE_WITH_PICKAXE)
                        || state.is(BlockTags.MINEABLE_WITH_AXE)
                        || state.is(BlockTags.MINEABLE_WITH_SHOVEL)
                        || state.is(BlockTags.MINEABLE_WITH_HOE)
                        || state.is(BlockTags.WOOL)
                        || state.is(Blocks.COBWEB);
        if (!p.hasCorrectToolForDrops(state, p.level(), pos)
                || (preferred
                        && !tool.isCorrectToolForDrops(state)
                        && tool.getDestroySpeed(state) <= 1))
            recoil(p, p.getLookAngle().scale(-.8));
    }

    private static void recoil(ServerPlayer p, Vec3 impulse) {
        p.hurt(p.damageSources().source(RECOIL_DAMAGE), 2.0F);
        p.setDeltaMovement(impulse.scale(2));
        p.hurtMarked = true;
    }

    @SubscribeEvent
    static void food(LivingEntityUseItemEvent.Start event) {
        if (!(event.getEntity() instanceof Player p)
                || event.getItem().getUseAnimation() != UseAnim.EAT) return;
        if (INSTANT_EATING.on(p)) event.setDuration(1);
    }

    @SubscribeEvent
    static void sleep(CanPlayerSleepEvent event) {
        if (INSOMNIA.on(event.getEntity()))
            event.setProblem(Player.BedSleepingProblem.NOT_POSSIBLE_NOW);
    }

    @SubscribeEvent
    static void mining(PlayerEvent.BreakSpeed event) {
        var p = event.getEntity();
        event.setNewSpeed(event.getNewSpeed() * strikeMultiplier(p));
    }
}
