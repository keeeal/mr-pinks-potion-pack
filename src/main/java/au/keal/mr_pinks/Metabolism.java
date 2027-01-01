package au.keal.mr_pinks;

import static au.keal.mr_pinks.Mix.*;
import static au.keal.mr_pinks.Perk.*;
import static net.minecraft.world.effect.MobEffects.*;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid = PotionPack.MOD_ID)
final class Metabolism {
    static final String KEY = "mr_pinks:mix";
    static final DustParticleOptions PINK = new DustParticleOptions(new Vector3f(1, .1f, .6f), 1);

    static CompoundTag state(Player p) {
        return p.getPersistentData().getCompound(KEY);
    }

    static void sync(ServerPlayer p, Mix m, int doses) {
        var data = state(p);
        int mask = m == null ? 0 : m.mask;
        if (data.getInt("mask") != mask) {
            data.putInt("age", 0);
            data.putInt("mask", mask);
            data.remove("phase");
            p.getPersistentData().put(KEY, data);
            Movement.clear(p);
            if (m == MR_PINK) {
                p.connection.send(
                        new ClientboundSetTitleTextPacket(Component.literal("§dMR PINK")));
                // Layer the beacon a fifth apart with a bright amethyst overtone.
                p.playNotifySound(SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, .85F, .8F);
                p.playNotifySound(SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, .6F, 1.2F);
                p.playNotifySound(
                        SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, .7F, 1.6F);
            }
        }
        DrinkEffects.sync(p, m, data, doses);
    }

    @SubscribeEvent
    static void breathe(LivingBreatheEvent event) {
        if (!(event.getEntity() instanceof Player p) || !LAND_DROWNING.on(p)) return;
        boolean submerged =
                p.getEyeInFluidType() == NeoForgeMod.WATER_TYPE.value()
                        && !p.level()
                                .getBlockState(BlockPos.containing(p.getEyePosition()))
                                .is(Blocks.BUBBLE_COLUMN);
        if (submerged) {
            // Water Breathing zeroes NeoForge's refill amount. Restore vanilla air recovery.
            event.setCanBreathe(true);
            event.setRefillAirAmount(4);
        } else if (!p.getAbilities().invulnerable) {
            event.setCanBreathe(false);
        }
    }

    @SubscribeEvent
    static void expired(MobEffectEvent.Expired event) {
        // Wait until Minecraft finishes iterating effects before adding Slowness.
        if (event.getEntity() instanceof ServerPlayer p
                && event.getEffectInstance().getEffect().value() instanceof Mix.Formula)
            state(p).putBoolean("expired", true);
    }

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.isAlive()) return;
        boolean field = PROJECTILE_DILATION.on(p) && !p.isSpectator();
        if (field && !p.getData(PotionPack.TIME_FIELD)) p.setData(PotionPack.TIME_FIELD, true);
        else if (!field && p.hasData(PotionPack.TIME_FIELD)) p.removeData(PotionPack.TIME_FIELD);
        Mix m = active(p);
        if (!p.getPersistentData().contains(KEY)) {
            if (m == null && !Perk.anyActive(p)) return;
            p.getPersistentData().put(KEY, new CompoundTag());
        }
        var previous = state(p);
        previous.putInt("age", previous.getInt("age") + 1);
        sync(p, m, 0);
        var data = state(p);
        if (data.getBoolean("expired")) {
            data.remove("expired");
            if (m == null) p.addEffect(new MobEffectInstance(MOVEMENT_SLOWDOWN, 3 * 20));
        }
        if (m == null && !Perk.anyActive(p)) {
            p.getPersistentData().remove(KEY);
            return;
        }
        if (!p.isSpectator()) {
            Movement.tick(p, data.getInt("age"));
            if (ABLAZE.on(p)) {
                p.igniteForTicks(1);
                p.setSharedFlagOnFire(true);
            }
            if (HOT_TOUCH.on(p)) Combat.igniteContacts(p);
        }
        if (FULL_HEALTH.on(p)) p.setHealth(p.getMaxHealth());
        if (PURITY.on(p)) {
            for (var e : List.copyOf(p.getActiveEffects()))
                if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)
                    p.removeEffect(e.getEffect());
        }
        if (m == MR_PINK)
            p.serverLevel().sendParticles(PINK, p.getX(), p.getY() + 1, p.getZ(), 3, .4, .7, .4, 0);
    }
}
