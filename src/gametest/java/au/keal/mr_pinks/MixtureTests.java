package au.keal.mr_pinks;

import static au.keal.mr_pinks.Mix.*;

import com.mojang.authlib.GameProfile;
import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PotionPack.MOD_ID)
@PrefixGameTestTemplate(false)
public class MixtureTests {
    private static final String[] COLORS = {"blue", "gold", "red", "white"};

    @GameTest(
            templateNamespace = "minecraft",
            template = "village/plains/houses/plains_small_house_1")
    public static void goldMomentum(GameTestHelper test) {
        var forward = new Vec3(0, 0, 1);
        var drift = Vec3.ZERO;
        for (int tick = 0; tick < 3; tick++) drift = Movement.goldMomentum(drift, forward, 1);
        test.assertTrue(drift.z > .9 && drift.z <= 1, "Gold should accelerate rapidly from rest");

        var initial = forward.scale(.5);
        var straight = Movement.goldMomentum(initial, forward, 1);
        var diagonal = new Vec3(1, 0, 1).normalize();
        var turn = Movement.goldMomentum(initial, diagonal, 1);
        var side = Movement.goldMomentum(initial, new Vec3(1, 0, 0), 1);
        var reverse = Movement.goldMomentum(initial, forward.scale(-1), 1);
        double straightResponse = (straight.z - initial.z) / (1 - initial.z);
        double turnResponse = turn.x / diagonal.x;
        double reverseResponse = (initial.z - reverse.z) / (initial.z + 1);
        test.assertTrue(Math.abs(straightResponse - .60) < .001, "Expected 60% straight ahead");
        test.assertTrue(Math.abs(turnResponse - .219) < .002, "Expected about 22% at 45 degrees");
        test.assertTrue(
                turnResponse > side.x && side.x > reverseResponse,
                "Steering should weaken as the turn angle increases");
        test.assertTrue(
                Math.abs(reverseResponse - .021) < .001, "Expected about 2.1% facing backwards");
        test.succeed();
    }

    @GameTest(
            templateNamespace = "minecraft",
            template = "village/plains/houses/plains_small_house_1")
    public static void wallImpacts(GameTestHelper test) {
        var p =
                new net.neoforged.neoforge.common.util.FakePlayer(
                        test.getLevel(), new GameProfile(UUID.randomUUID(), "WallImpact")) {
                    // Fake players ignore damage. Capture the amount after NeoForge modifiers.
                    float damage;

                    @Override
                    public boolean hurt(
                            net.minecraft.world.damagesource.DamageSource source, float amount) {
                        var event =
                                new LivingIncomingDamageEvent(
                                        this, new DamageContainer(source, amount));
                        NeoForge.EVENT_BUS.post(event);
                        damage = event.isCanceled() ? 0 : event.getAmount();
                        return damage > 0;
                    }
                };
        consume(p, 1);
        Combat.wallImpact(p, .5);
        test.assertTrue(p.damage == 8, "Gold impact damage changed");
        consume(p, 2);
        for (double speed : new double[] {.3, 1.5}) {
            p.damage = 0;
            Combat.wallImpact(p, speed);
            test.assertTrue(p.damage == 4, "Wrong Gold + Red impact damage");
            test.assertTrue(
                    p.hasEffect(MobEffects.CONFUSION) && !p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                    "Wrong concussion effects");
        }
        test.succeed();
    }

    @GameTest(
            templateNamespace = "minecraft",
            template = "village/plains/houses/plains_small_house_1")
    public static void combustion(GameTestHelper test) {
        var user =
                FakePlayerFactory.get(
                        test.getLevel(), new GameProfile(UUID.randomUUID(), "Combustion"));
        var cow = test.spawn(EntityType.COW, 2, 2, 2);
        var distant = test.spawn(EntityType.COW, 4, 2, 2);
        user.moveTo(cow.position().add(.25, 0, 0));
        consume(user, 2);
        tick(user);
        var lava = net.minecraft.world.level.material.Fluids.LAVA.defaultFluidState();
        test.assertTrue(
                active(user) == COMBUSTION
                        && !user.canStandOnFluid(lava)
                        && !user.canStandOnFluid(
                                net.minecraft.world.level.material.Fluids.WATER
                                        .defaultFluidState()),
                "Wrong fluid for Lava Stride");
        test.assertTrue(
                user.hasEffect(MobEffects.FIRE_RESISTANCE)
                        && user.isOnFire()
                        && user.hasEffect(MobEffects.MOVEMENT_SPEED),
                "Wrong Combustion effects");
        test.assertTrue(
                cow.getRemainingFireTicks() == 80 && !distant.isOnFire(), "Incorrect fire contact");
        consume(user, 1);
        user.baseTick();
        tick(user);
        test.assertTrue(
                !user.canStandOnFluid(lava)
                        && !user.isOnFire()
                        && !user.hasEffect(MobEffects.FIRE_RESISTANCE),
                "Combustion persisted after mixing");
        test.succeed();
    }

    @GameTest(
            templateNamespace = "minecraft",
            template = "village/plains/houses/plains_small_house_1")
    public static void steamPressure(GameTestHelper test) {
        double previous = 0;
        for (int ticks = 1; ticks <= SteamPressure.MAX_TICKS; ticks++) {
            double speed = SteamPressure.launchSpeed(ticks), height = 0;
            while (speed >= .003) {
                height += speed;
                speed = (speed - .08) * .98F;
            }
            test.assertTrue(height > previous, "Jump height stopped growing at tick " + ticks);
            double expected = ticks * 5.0 / 20.0;
            test.assertTrue(Math.abs(height - expected) < .02, "Wrong height at tick " + ticks);
            previous = height;
        }
        test.succeed();
    }

    @GameTest(
            templateNamespace = "minecraft",
            template = "village/plains/houses/plains_small_house_1")
    public static void targets(GameTestHelper test) {
        var level = test.getLevel();
        var user = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Drinker"));
        var other = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Target"));
        var cow = test.spawn(EntityType.COW, 2, 2, 2);
        var zombie = test.spawn(EntityType.ZOMBIE, 3, 2, 2);
        test.assertTrue(
                Combat.isTarget(user, cow)
                        && Combat.isTarget(user, zombie)
                        && Combat.isTarget(user, other)
                        && !Combat.isTarget(user, user),
                "Incorrect target selection");

        user.moveTo(cow.position().add(.25, 0, 0));
        consume(user, 0);
        consume(user, 1);
        consume(user, 3);
        float health = cow.getHealth();
        NeoForge.EVENT_BUS.post(new LivingFallEvent(user, 2, 1));
        test.assertTrue(cow.getHealth() < health, "Stomp missed passive mob");

        user.removeAllEffects();
        tick(user);
        consume(user, 3);
        consume(user, 2);
        var source = user.damageSources().playerAttack(user);
        var incoming = new LivingIncomingDamageEvent(other, new DamageContainer(source, 1));
        NeoForge.EVENT_BUS.post(incoming);
        test.assertTrue(incoming.getAmount() == 5, "Player did not receive melee multiplier");
        cow.invulnerableTime = 0;
        cow.hurt(source, 1);
        test.assertTrue(
                user.getDeltaMovement().x > 0 && cow.getDeltaMovement().x < 0,
                "Passive mob did not trigger launch and recoil");
        test.succeed();
    }

    @GameTest(
            templateNamespace = "minecraft",
            template = "village/plains/houses/plains_small_house_1")
    public static void mixtures(GameTestHelper test) {
        var p = FakePlayerFactory.getMinecraft(test.getLevel());
        p.setOnGround(true);
        var seen = EnumSet.noneOf(Mix.class);
        int orders = 0;
        for (int order = 0; order < 256; order++) {
            int mask = 0;
            for (int step = 0; step < 4; step++) mask |= 1 << ((order >> (2 * step)) & 3);
            if (mask != 15) continue;
            orders++;
            mask = 0;
            for (int step = 0; step < 4; step++) {
                int color = (order >> (2 * step)) & 3;
                mask |= 1 << color;
                consume(p, color);
                Mix mix = active(p);
                test.assertTrue(mix != null && mix.mask == mask, "Wrong mixture for mask " + mask);
                seen.add(mix);
                if (mix == RESTLESS_LEG_SYNDROME)
                    test.assertTrue(Perk.LONG_JUMP.on(p), "Gold + White missing Long Jump");
                if (mix == MR_PINK)
                    test.assertTrue(
                            Perk.AIR_CONTROL.on(p) && !Perk.LONG_JUMP.on(p),
                            "Mr Pink should have air control without drift");
                var advancement =
                        p.getServer()
                                .getAdvancements()
                                .get(ResourceLocation.parse(mix.effect.getRegisteredName()));
                test.assertTrue(advancement != null, "Missing advancement for " + mix);
                var title = advancement.value().display().orElseThrow().getTitle();
                test.assertTrue(
                        title.getStyle().getColor().getValue() == mix.effect.value().getColor(),
                        "Wrong advancement colour for " + mix);
                if (mix == MASS_HYSTERIA)
                    test.assertTrue(Perk.THICK_SKIN.level(p) == 2, "Missing Iron Hide II");
                if (mix == RUNNING_ON_FUMES)
                    test.assertTrue(
                            Perk.RUNNERS_HIGH.on(p) && Perk.SECOND_WIND.on(p),
                            "Missing running bonuses");
                var shakes = p.getEffect(Perk.SHAKES.effect);
                int tier = Integer.bitCount(mix.mask);
                test.assertTrue(
                        (shakes == null ? 0 : shakes.getAmplifier() + 1)
                                == (tier == 4 ? 0 : step * 2 + 1),
                        "Wrong shake level for " + mix);
                var speed = p.getEffect(MobEffects.MOVEMENT_SPEED);
                test.assertTrue(
                        speed != null && speed.getAmplifier() == (tier == 4 ? 19 : step * 6 + 4),
                        "Wrong speed for " + mix);
                test.assertTrue(
                        Perk.FEATHER_FALLING.level(p) == 10,
                        "Missing Feather Falling X for " + mix);
                test.assertTrue(
                        p.getActiveEffects().size() >= 3, "Missing individual statuses for " + mix);
                for (var status : p.getActiveEffects()) {
                    int expected = 45 * 20;
                    if (status.getEffect().equals(Perk.FEATHER_FALLING.effect)) expected += 5 * 20;
                    test.assertTrue(
                            status.getDuration() == expected, "Wrong initial timer for " + status);
                    test.assertTrue(status.showIcon(), "Hidden status icon for " + mix);
                    test.assertTrue(
                            status.isVisible()
                                    == (status.getEffect().value() == mix.effect.value()),
                            "Incorrect particle source for " + mix);
                }
                for (var other : values())
                    test.assertTrue(
                            p.hasEffect(other.effect) == (mix == other), "Overlapping mixtures");
                for (var status : p.getActiveEffects()) status.tick(p, () -> {});
                tick(p);
                consume(p, color);
                for (var status : p.getActiveEffects()) {
                    int extra =
                            status.getEffect() == Perk.FEATHER_FALLING.effect
                                    ? DrinkEffects.FALL_GRACE
                                    : 0;
                    test.assertTrue(
                            status.getDuration() == DURATION + extra,
                            "Wrong refreshed duration for " + status);
                }
                test.assertTrue(Metabolism.state(p).getInt("age") == 1, "Duplicate reset cycle");
            }
            for (var perk :
                    new Perk[] {
                        Perk.GRAVITY_PULL,
                        Perk.ITEM_MAGNET,
                        Perk.ORBIT,
                        Perk.GRAVITY_SLAM,
                        Perk.ANCHORED,
                        Perk.RAM,
                        Perk.BULLDOZER,
                        Perk.BULLET_TIME,
                        Perk.PROJECTILE_DILATION,
                        Perk.ENEMY_SENSE,
                        Perk.INSTANT_EATING
                    }) test.assertTrue(perk.on(p), "Mr Pink missing " + perk);
            test.assertTrue(
                    !Perk.THICK_SKIN.on(p)
                            && !Perk.COLLISION_DAMAGE.on(p)
                            && !Perk.CONCUSSION.on(p)
                            && !Perk.RUNNERS_HIGH.on(p)
                            && !Perk.SECOND_WIND.on(p)
                            && Perk.INVULNERABLE.on(p)
                            && Perk.FULL_HEALTH.on(p)
                            && p.hasEffect(MobEffects.SATURATION)
                            && Perk.RAPID_STRIKES.level(p) == 100
                            && !Perk.INSOMNIA.on(p),
                    "Incorrect Mr Pink bonuses");
            test.assertTrue(!p.mayFly(), "Mr Pink granted flight");
            new ItemStack(Items.MILK_BUCKET).finishUsingItem(p.level(), p);
            tick(p);
            test.assertTrue(
                    p.getActiveEffects().isEmpty() && !p.mayFly(), "Milk failed to clear mixture");
        }
        test.assertTrue(orders == 24 && seen.size() == 15, "Incomplete coverage");

        consume(p, 0);
        test.assertTrue(
                p.hasEffect(MobEffects.WATER_BREATHING)
                        && p.hasEffect(MobEffects.DOLPHINS_GRACE)
                        && Perk.LAND_DROWNING.on(p),
                "Missing blue statuses");
        p.removeEffect(Perk.LAND_DROWNING.effect);
        tick(p);
        test.assertTrue(
                !Perk.LAND_DROWNING.on(p)
                        && p.hasEffect(MobEffects.WATER_BREATHING)
                        && active(p) == GILLS,
                "Component removal affected the mixture");
        consume(p, 0);
        p.setAirSupply(0);
        tick(p);
        test.assertTrue(p.hasEffect(MobEffects.BLINDNESS), "Missing blindness");
        p.setAirSupply(300);
        tick(p);
        test.assertTrue(!p.hasEffect(MobEffects.BLINDNESS), "Lingering blindness");
        consume(p, 2);
        test.assertTrue(!p.hasEffect(MobEffects.DOLPHINS_GRACE), "Lingering blue effect");
        p.removeEffect(STEAM_PRESSURE.effect);
        tick(p);
        test.assertTrue(!p.getPersistentData().contains(Metabolism.KEY), "Leaked state");
        consume(p, 3);
        test.assertTrue(
                Perk.REVERSE.on(p) && p.getEffect(MobEffects.MOVEMENT_SPEED).getAmplifier() == 4,
                "White speed");
        test.assertTrue(p.getEffect(MobEffects.JUMP).getAmplifier() == 3, "Expected Jump Boost IV");
        for (int level : new int[] {8, 11, 14, 17, 20}) {
            consume(p, 3);
            test.assertTrue(
                    p.getEffect(MobEffects.MOVEMENT_SPEED).getAmplifier() + 1 == level,
                    "Expected Speed " + level + " after another white drink");
        }
        test.assertTrue(Perk.SHAKES.level(p) == 6, "Six drinks should grant The Shakes VI");
        p.baseTick();
        tick(p);
        consume(p, 3);
        test.assertTrue(
                Perk.SHAKES.level(p) == 6
                        && p.getEffect(Perk.SHAKES.effect).getDuration() == DURATION,
                "A seventh drink should refresh The Shakes VI");
        test.assertTrue(
                p.getEffect(MobEffects.MOVEMENT_SPEED).getAmplifier() == 19,
                "Speed should remain capped at XX");
        for (int i = 0; i < DURATION - 1; i++) {
            p.baseTick();
            tick(p);
        }
        test.assertTrue(active(p) == REVERSE_RUSH && p.hasEffect(MobEffects.JUMP), "Expired early");
        p.baseTick();
        tick(p);
        test.assertTrue(active(p) == null && !p.hasEffect(MobEffects.JUMP), "Lingering jump boost");

        var crash = p.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        test.assertTrue(
                crash != null && crash.getAmplifier() == 0 && crash.getDuration() == 60,
                "Expected three seconds of Slowness I on expiry");
        for (int i = 0; i < 60; i++) {
            p.baseTick();
            tick(p);
        }
        test.assertTrue(
                !p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && Perk.FEATHER_FALLING.on(p),
                "Slowness should end before fall protection");

        var external = new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 1800, 24);
        p.addEffect(external);
        consume(p, 3);
        consume(p, 1);
        test.assertTrue(
                p.getEffect(MobEffects.MOVEMENT_SPEED) == external, "External speed was replaced");
        p.removeAllEffects();
        tick(p);

        for (var drink : PotionPack.DRINKS) {
            var stack = new ItemStack(drink.get(), 24);
            test.assertTrue(stack.getMaxStackSize() == 24, "Incorrect drink stack limit");
            int cans = p.getInventory().countItem(PotionPack.returnCan());
            int bottles = p.getInventory().countItem(Items.GLASS_BOTTLE);
            var remaining = stack.finishUsingItem(p.level(), p);
            test.assertTrue(
                    remaining.is(drink.get()) && remaining.getCount() == 23,
                    "Incorrect stack remainder");
            test.assertTrue(
                    p.getInventory().countItem(PotionPack.returnCan()) == cans + 1
                            && p.getInventory().countItem(Items.GLASS_BOTTLE) == bottles,
                    "Incorrect stacked drink return");
        }
        test.succeed();
    }

    private static void consume(ServerPlayer p, int color) {
        var id =
                ResourceLocation.fromNamespaceAndPath(PotionPack.MOD_ID, COLORS[color] + "_potion");
        var item = BuiltInRegistries.ITEM.get(id);
        var result = item.getDefaultInstance().finishUsingItem(p.level(), p);
        if (!VendorTests.isExpectedCan(result))
            throw new IllegalStateException("Unexpected potion return");
    }

    private static void tick(ServerPlayer p) {
        Metabolism.tick(new PlayerTickEvent.Post(p));
    }
}
