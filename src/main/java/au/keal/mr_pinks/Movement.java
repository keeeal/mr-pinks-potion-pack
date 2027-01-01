package au.keal.mr_pinks;

import static au.keal.mr_pinks.Perk.*;

import java.util.ArrayDeque;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = PotionPack.MOD_ID)
final class Movement {
    private static final WeakHashMap<ServerPlayer, Movement> STATES = new WeakHashMap<>();
    private final ArrayDeque<Vec3> trail = new ArrayDeque<>();
    private Vec3 last, previous = Vec3.ZERO;
    private Object dimension;
    private int still, heat, dash, cooldown, runningTicks;
    private boolean sneaking;

    // Both vectors are horizontal and forward is a unit vector. Keep some steering
    // even when facing backwards so the player can eventually reverse.
    static Vec3 goldMomentum(Vec3 drift, Vec3 forward, double targetSpeed) {
        double alignment = drift.lengthSqr() < 1e-8 ? 1 : drift.normalize().dot(forward);
        // Blend gradual and sharp steering equally, keeping 60% response straight ahead.
        double weight = (1 + alignment) * .5;
        double gradual = .04 + .56 * weight * weight * weight;
        double resistance = 1 + 8.4 * (1 - alignment);
        double sharp = .60 / (resistance * resistance);
        return drift.lerp(forward.scale(targetSpeed), (gradual + sharp) * .5);
    }

    static void clear(ServerPlayer p) {
        STATES.remove(p);
    }

    static void tick(ServerPlayer p, int age) {
        if (p.isPassenger() || p.isSleeping()) {
            clear(p);
            return;
        }
        var state = STATES.computeIfAbsent(p, ignored -> new Movement());
        if (state.dimension != p.level().dimension()) {
            state = new Movement();
            state.dimension = p.level().dimension();
            STATES.put(p, state);
        }
        state.update(p, age);
    }

    private void update(ServerPlayer p, int age) {
        Vec3 step = last == null ? Vec3.ZERO : p.position().subtract(last);
        last = p.position();
        boolean moving = step.lengthSqr() > .0001;
        still = moving ? 0 : still + 1;
        if (OVERHEATING.on(p)) {
            if (moving && AIR_COOLING.on(p)) heat = 0;
            else if (++heat > 40 && heat % 20 == 1) p.hurt(p.damageSources().generic(), 6.0F);
        }
        if (RUNNERS_HIGH.on(p) && moving && ++runningTicks == 20) {
            p.heal(2);
            runningTicks = 0;
        }
        if (REWIND.on(p)) {
            trail.add(last);
            if (trail.size() > 60) {
                var past = trail.remove();
                if (age % 120 == 0
                        && !(SELECTIVE_MEMORY.on(p) && still >= 20 && p.isShiftKeyDown()))
                    rewind(p, past);
            }
        }
        if (DASH.on(p)) {
            if (dash == 0) dash = p.getRandom().nextInt(41) + 40;
            if (--dash == 0) {
                PacketDistributor.sendToPlayer(p, new PotionPack.Dash(p.getYRot()));
                p.serverLevel()
                        .playSound(
                                null,
                                p.getX(),
                                p.getY(),
                                p.getZ(),
                                SoundEvents.BREEZE_SLIDE,
                                SoundSource.PLAYERS,
                                1,
                                1);
            }
        }
        if (GRAVITY_PULL.on(p) || ITEM_MAGNET.on(p)) gravity(p);
        if (BULLET_TIME.on(p)) {
            for (var target : nearby(p, 8)) {
                if (target instanceof Mob mob)
                    mob.addEffect(
                            new MobEffectInstance(
                                    MobEffects.MOVEMENT_SLOWDOWN, 3, 2, true, false, false));
            }
        }
        if (RAM.on(p) || BUMPER.on(p)) contacts(p, step);
        if (COLLISION_DAMAGE.on(p) || CONCUSSION.on(p)) wall(p, step);
        if (STEAM_BLAST.on(p) && step.y > .25 && previous.y <= .01 && !p.onGround()) {
            for (var e : nearby(p, 4)) push(e, away(p, e).scale(1.2).add(0, .5, 0));
            p.serverLevel()
                    .sendParticles(
                            ParticleTypes.CLOUD, p.getX(), p.getY(), p.getZ(), 24, .6, .1, .6, .1);
        }
        previous = step;
        sneaking = p.isShiftKeyDown();
        if (cooldown > 0) cooldown--;
    }

    private static boolean clearPath(ServerPlayer p, Vec3 offset) {
        var box = p.getBoundingBox().move(offset);
        return p.level().getWorldBorder().isWithinBounds(box) && p.level().noCollision(p, box);
    }

    private static void rewind(ServerPlayer p, Vec3 past) {
        if (!clearPath(p, past.subtract(p.position()))) return;
        p.teleportTo(past.x, past.y, past.z);
        p.serverLevel()
                .sendParticles(
                        ParticleTypes.PORTAL, past.x, past.y + 1, past.z, 128, .5, .8, .5, .1);
        p.serverLevel()
                .playSound(
                        null,
                        past.x,
                        past.y,
                        past.z,
                        SoundEvents.ENDERMAN_TELEPORT,
                        SoundSource.PLAYERS,
                        1,
                        1);
    }

    private static java.util.List<LivingEntity> nearby(ServerPlayer p, double range) {
        return p.serverLevel()
                .getEntitiesOfClass(
                        LivingEntity.class,
                        p.getBoundingBox().inflate(range),
                        e ->
                                e.isAlive()
                                        && Combat.isTarget(p, e)
                                        && e.distanceToSqr(p) <= range * range
                                        && (!(e instanceof Player other)
                                                || !other.getAbilities().invulnerable
                                                        && p.canHarmPlayer(other)));
    }

    private static Vec3 away(ServerPlayer p, LivingEntity e) {
        return e.position().subtract(p.position()).multiply(1, 0, 1).normalize();
    }

    private static void push(LivingEntity e, Vec3 velocity) {
        e.setDeltaMovement(velocity);
        e.hurtMarked = true;
    }

    private void gravity(ServerPlayer p) {
        if (ITEM_MAGNET.on(p)) {
            for (var item :
                    p.serverLevel()
                            .getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(16)))
                if (item.distanceToSqr(p) <= 256)
                    item.setDeltaMovement(
                            p.position().add(0, .5, 0).subtract(item.position()).scale(.2));
        }
        if (cooldown > 0 || !GRAVITY_PULL.on(p)) return;
        boolean slam = GRAVITY_SLAM.on(p) && !sneaking && p.isShiftKeyDown();
        for (var e : nearby(p, 8)) {
            if (!slam && e instanceof Player) continue;
            var dir = away(p, e);
            if (slam) push(e, dir.scale(2.6).add(0, .85, 0));
            else {
                Vec3 orbit = Vec3.ZERO;
                if (ORBIT.on(p)) {
                    double bob = .25 * Math.sin(p.tickCount * Math.PI / 20 + e.getId());
                    orbit = dir.yRot(-.24f).scale(2.5).add(0, bob, 0);
                }
                push(e, p.position().add(orbit).add(0, 1, 0).subtract(e.position()).scale(.36));
            }
        }
        if (slam) cooldown = 30;
    }

    private void contacts(ServerPlayer p, Vec3 step) {
        double speed = Math.min(1, step.horizontalDistance() / 1.4);
        for (var e : nearby(p, 3)) {
            if (!p.getBoundingBox().inflate(.2).intersects(e.getBoundingBox())) continue;
            if (RAM.on(p)
                    && speed > .05
                    && e.hurt(p.damageSources().playerAttack(p), (float) (40 * speed)))
                push(e, away(p, e).scale(2 * speed).add(0, .4, 0));
            if (BUMPER.on(p) && cooldown == 0 && !(DAMPENING.on(p) && p.isShiftKeyDown())) {
                push(e, away(p, e).scale(1.5).add(0, .5, 0));
                Vec3 direction = away(p, e);
                if (direction.lengthSqr() == 0)
                    direction = Vec3.directionFromRotation(0, p.getYRot());
                Vec3 rebound = direction.scale(-step.horizontalDistance());
                PacketDistributor.sendToPlayer(
                        p, PotionPack.Bounce.reflected(rebound.x, rebound.z));
                cooldown = 6;
            }
        }
    }

    private void wall(ServerPlayer p, Vec3 step) {
        var velocity = previous.multiply(1, 0, 1);
        double speed = velocity.length();
        if (speed < .25 || speed > 3 || cooldown > 0 || step.horizontalDistance() >= speed * .9)
            return;
        var box = p.getBoundingBox().move(velocity.normalize().scale(.15)).deflate(.001);
        if (p.level().noBlockCollision(p, box)) return;
        Combat.wallImpact(p, speed);
        cooldown = 10;
    }

    // Arrows and firework rockets are both Projectiles. Skipping nine ticks in ten
    // keeps their velocity intact so normal flight resumes outside the field.
    @SubscribeEvent
    static void slowProjectiles(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Projectile shot) || shot.level().getGameTime() % 10 == 0)
            return;
        for (var player : shot.level().players()) {
            if (player.isAlive()
                    && player.distanceToSqr(shot) <= 64
                    && player.hasData(PotionPack.TIME_FIELD)
                    && player.getData(PotionPack.TIME_FIELD)) {
                event.setCanceled(true);
                return;
            }
        }
    }

    private static void stomp(ServerPlayer p, float distance) {
        float radius = Math.min(6, Math.max(.5f, distance * .25f));
        for (var mob :
                p.serverLevel()
                        .getEntitiesOfClass(
                                LivingEntity.class,
                                p.getBoundingBox().inflate(radius, 1, radius),
                                e -> e.isAlive() && Combat.isTarget(p, e))) {
            if (mob.hurt(p.damageSources().playerAttack(p), distance * 2))
                mob.knockback(2, p.getX() - mob.getX(), p.getZ() - mob.getZ());
        }
        p.serverLevel()
                .sendParticles(
                        ParticleTypes.EXPLOSION, p.getX(), p.getY(), p.getZ(), 1, 0, 0, 0, 0);
        p.serverLevel()
                .sendParticles(
                        ParticleTypes.POOF,
                        p.getX(),
                        p.getY() + .1,
                        p.getZ(),
                        8 + (int) (radius * 8),
                        radius * .55,
                        .08,
                        radius * .55,
                        .08);
    }

    @SubscribeEvent
    static void fall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (STOMP.on(p) && event.getDistance() > 1) stomp(p, event.getDistance());
    }
}
