package au.keal.mr_pinks;

import static au.keal.mr_pinks.Perk.*;
import static net.minecraft.core.Direction.Axis.Y;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;

@EventBusSubscriber(modid = PotionPack.MOD_ID, value = Dist.CLIENT)
final class ClientEvents {
    private static ClientEvents controls = new ClientEvents();
    private int playerId, pressure, airTicks, crouch, brake;
    private boolean grounded, held, doubled, running, wallRunning;
    private boolean launching;
    private double previousVerticalSpeed;
    private Vec3 lastPosition;
    private Mix mix;
    private int lockedTicks;
    private static final int DASH_TICKS = 8;
    private int dashTick;
    private Vec3 dashDirection;
    private PotionPack.Bounce rebound;

    @SubscribeEvent
    static void movement(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer p)) return;
        Mix active = Mix.active(p);
        if (p.isPassenger() || p.isSleeping() || p.getAbilities().flying || p.isSpectator())
            active = null;
        if (controls.playerId != p.getId() || controls.mix != active) {
            controls = new ClientEvents();
            controls.playerId = p.getId();
            controls.mix = active;
        }
        var dash = p.removeData(PotionPack.PENDING_DASH);
        if (dash != null && active != null && DASH.on(p)) {
            controls.dashDirection = Vec3.directionFromRotation(0, dash.yaw());
            controls.dashTick = 0;
        }
        if (active != null) controls.move(p);
        else if (p.hasData(PotionPack.PENDING_BOUNCE)) p.removeData(PotionPack.PENDING_BOUNCE);
    }

    // Differences of the eased position sum to ten blocks across the dash.
    private static double dashDistance(int tick) {
        double t = (double) tick / DASH_TICKS;
        return 10 * t * t * t * (10 - 15 * t + 6 * t * t);
    }

    private void move(LocalPlayer p) {
        var input = p.input;
        boolean jump = input.jumping;
        boolean ground = p.onGround();
        var motion = p.getDeltaMovement();
        Vec3 travel = lastPosition == null ? Vec3.ZERO : p.position().subtract(lastPosition);
        lastPosition = p.position();
        if (travel.lengthSqr() > 9) travel = Vec3.ZERO;
        if (FORWARD_ONLY.on(p)) {
            input.down = input.left = input.right = false;
            input.leftImpulse = 0;
            input.forwardImpulse = input.up ? 1 : 0;
        }
        boolean forward = input.forwardImpulse > 0;
        var wish =
                new Vec3(input.leftImpulse, 0, input.forwardImpulse)
                        .normalize()
                        .yRot((float) Math.toRadians(-p.getYRot()));
        double speed =
                p.getAttributeValue(
                        net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        if (REVERSE.on(p) && forward) {
            input.forwardImpulse *= -1;
            input.up = false;
            input.down = true;
        }
        if (AUTO_RUN.on(p) && forward) p.setSprinting(true);
        if (dashDirection != null && (!DASH.on(p) || (dashTick > 0 && p.horizontalCollision))) {
            dashDirection = null;
            motion = new Vec3(0, motion.y, 0);
            travel = Vec3.ZERO;
        }
        if (dashDirection != null) {
            double distance = dashDistance(dashTick + 1) - dashDistance(dashTick);
            motion = dashDirection.scale(distance).with(Y, motion.y);
            input.forwardImpulse = input.leftImpulse = 0;
            input.jumping = false;
            if (++dashTick == DASH_TICKS) dashDirection = null;
        } else if (LONG_JUMP.on(p)
                && !ground
                && !p.horizontalCollision
                && !p.isInWater()
                && motion.horizontalDistance() < travel.horizontalDistance()) {
            motion = new Vec3(travel.x, motion.y, travel.z);
            input.forwardImpulse = input.leftImpulse = 0;
        }
        if (ZERO_FRICTION.on(p) && !p.isInWater()) {
            // Use actual velocity so incoming knockback becomes part of the slide.
            var drift = motion.multiply(1, 0, 1);
            if (EMERGENCY_BRAKE.on(p) && input.shiftKeyDown) {
                int left = Math.max(1, 60 - brake++);
                drift = drift.scale((left - 1.0) / left);
            } else {
                brake = 0;
                if (MOMENTUM.on(p)) {
                    if (forward) drift = Movement.goldMomentum(drift, wish, speed * 2.15);
                } else if (wish.lengthSqr() > 0) drift = drift.lerp(wish.scale(speed * 2.15), .12);
                else drift = drift.scale(.8);
            }
            motion = drift.add(0, motion.y, 0);
            input.forwardImpulse = input.leftImpulse = 0;
        }
        var impact = p.removeData(PotionPack.PENDING_BOUNCE);
        if (ELASTIC_COLLISION.on(p)) {
            if (impact != null) {
                rebound = impact;
                lockedTicks = 20;
            }
            if (lockedTicks > 0) {
                lockedTicks--;
                input.forwardImpulse = input.leftImpulse = 0;
                input.up = input.down = input.left = input.right = input.shiftKeyDown = false;
                motion = new Vec3(rebound.x(), motion.y, rebound.z());
            }
            if (REBOUND.on(p)
                    && ground
                    && !grounded
                    && previousVerticalSpeed < -.25
                    && !(input.shiftKeyDown && DAMPENING.on(p)))
                motion = motion.with(Y, -previousVerticalSpeed * .75);
        } else lockedTicks = 0;
        if (!input.shiftKeyDown) launching = false;
        if (PRESSURE.on(p)) {
            if (ground) {
                pressure = Math.min(SteamPressure.MAX_TICKS, pressure + 1);
                if (mix != Mix.MR_PINK || input.shiftKeyDown) {
                    if ((jump && RELEASE.on(p))
                            || (pressure == SteamPressure.MAX_TICKS && SAFETY_VALVE.on(p))) {
                        double lift =
                                SteamPressure.launchSpeed(pressure, Math.max(.001, p.getGravity()));
                        motion = motion.with(Y, mix == Mix.MR_PINK ? Math.max(.82, lift) : lift);
                        launching = true;
                        pressure = 0;
                    }
                    input.jumping = false;
                }
            } else pressure = 0;
        }
        if (ground) doubled = false;
        else if (!p.isInWater()) {
            if (AIR_CONTROL.on(p) && (wish.lengthSqr() > 0 || !LONG_JUMP.on(p)))
                motion = wish.scale(speed * 2.15).with(Y, motion.y);
            if (DOUBLE_JUMP.on(p) && jump && !held && !doubled) {
                motion = motion.with(Y, .82);
                doubled = true;
            }
            if (STOMP.on(p) && input.shiftKeyDown && !launching) motion = motion.with(Y, -2.5);
        }
        if (AIR_RUN.on(p) || WALL_RUN.on(p)) {
            boolean moving = wish.lengthSqr() > 0;
            boolean wasWallRunning = wallRunning;
            wallRunning =
                    WALL_RUN.on(p)
                            && forward
                            && p.horizontalCollision
                            && !(STOMP.on(p) && input.shiftKeyDown);
            if (ground || wallRunning) airTicks = 0;
            else airTicks++;
            if (wallRunning) {
                motion = motion.with(Y, .55);
            } else if (AIR_RUN.on(p)
                    && moving
                    && !ground
                    && airTicks <= 40
                    && !jump
                    && !input.shiftKeyDown
                    && (wasWallRunning || motion.y <= 0)
                    && !p.isInWater()) {
                motion = wish.scale(speed * 2.15);
            }
            boolean travelling = travel.horizontalDistance() > .01;
            if (JELLY_LEGS.on(p) && running && !travelling) crouch = 40;
            if (crouch > 0) {
                input.shiftKeyDown = true;
                crouch--;
            }
            running = travelling;
        }
        grounded = ground;
        held = jump;
        previousVerticalSpeed = motion.y;
        p.setDeltaMovement(motion);
    }

    @SubscribeEvent
    static void useAquacultureModel(ModelEvent.ModifyBakingResult event) {
        var models = event.getModels();
        var can = models.get(ModelResourceLocation.inventory(PotionPack.AQUACULTURE_CAN));
        if (can != null) {
            models.put(ModelResourceLocation.inventory(PotionPack.TIN_CAN.getId()), can);
        }
    }
}
