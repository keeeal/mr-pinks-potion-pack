package au.keal.mr_pinks;

import com.google.common.collect.ImmutableSet;
import java.time.Duration;
import java.util.Comparator;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.TradeWithVillagerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

@EventBusSubscriber(modid = PotionPack.MOD_ID)
public final class Vendor {
    static final DeferredRegister<VillagerProfession> PROFESSIONS =
            DeferredRegister.create(Registries.VILLAGER_PROFESSION, PotionPack.MOD_ID);
    static final Holder<VillagerProfession> MR_PINK =
            PROFESSIONS.register(
                    "mr_pink",
                    () ->
                            new VillagerProfession(
                                    "mr_pinks:mr_pink",
                                    PoiType.NONE,
                                    PoiType.NONE,
                                    ImmutableSet.of(),
                                    ImmutableSet.of(),
                                    null));

    private static final String TRADER = "mr_pinks:wandering_vendor";
    private static final String NEXT = "mr_pinks:next_stock";
    private static final long DAY = Duration.ofDays(1).toMillis();

    public static boolean isVendor(AbstractVillager merchant) {
        return merchant instanceof Villager v
                        && v.getVillagerData().getProfession() == MR_PINK.value()
                || merchant instanceof WanderingTrader
                        && merchant.getPersistentData().getBoolean(TRADER);
    }

    @SubscribeEvent
    static void traderSpawned(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof WanderingTrader trader)
                || !(event.getLevel() instanceof ServerLevel)
                || event.loadedFromDisk()
                || trader.getPersistentData().contains(TRADER)) return;
        boolean pink = trader.getRandom().nextBoolean();
        trader.getPersistentData().putBoolean(TRADER, pink);
        if (pink) {
            trader.setCustomName(Component.literal("Mr Pink"));
            stock(trader, System.currentTimeMillis());
        }
    }

    @SubscribeEvent
    static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof AbstractVillager v)
                || !(v.level() instanceof ServerLevel level)
                || !v.isAlive()
                || v.isBaby()) return;
        if (isVendor(v)) {
            level.sendParticles(
                    Metabolism.PINK, v.getX(), v.getY() + 1, v.getZ(), 3, .4, .7, .4, 0);
            if (v.tickCount % 20 == 0 && !v.isTrading()) stock(v, System.currentTimeMillis());
        } else if (v instanceof Villager resident && (v.tickCount + v.getId()) % 200 == 0) {
            ensureVendor(level, resident);
        }
    }

    // A villager can be clicked immediately after its chunk loads.
    @SubscribeEvent
    static void beforeTrade(PlayerInteractEvent.EntityInteract event) {
        if (event.getTarget() instanceof AbstractVillager v
                && v.level() instanceof ServerLevel
                && isVendor(v)
                && !v.isTrading()) stock(v, System.currentTimeMillis());
    }

    static void ensureVendor(ServerLevel level, Villager resident) {
        var pos = resident.blockPosition();
        var village = level.structureManager().getStructureWithPieceAt(pos, StructureTags.VILLAGE);
        if (!village.isValid() && !level.isVillage(pos)) return;
        // Generated villages have boundaries. Player-built villages use occupied POIs instead.
        AABB area =
                village.isValid()
                        ? AABB.of(village.getBoundingBox()).inflate(16)
                        : resident.getBoundingBox().inflate(64);
        var adults =
                level.getEntitiesOfClass(Villager.class, area, v -> v.isAlive() && !v.isBaby());
        if (adults.stream().anyMatch(Vendor::isVendor)) return;

        var candidate =
                adults.stream()
                        .filter(
                                v ->
                                        !v.hasCustomName()
                                                && v.getVillagerXp() == 0
                                                && !v.isTrading()
                                                && v.getVillagerData().getLevel() == 1)
                        .min(
                                Comparator.comparingInt(
                                        v ->
                                                v.getVillagerData().getProfession()
                                                                == VillagerProfession.NONE
                                                        ? 0
                                                        : 1));
        if (candidate.isPresent()) {
            assign(candidate.get(), level);
        } else if (!resident.isSleeping() && resident.onGround() && !resident.isPassenger()) {
            // Preserve named villagers and locked trades when the whole village is employed.
            Villager extra =
                    new Villager(
                            net.minecraft.world.entity.EntityType.VILLAGER,
                            level,
                            resident.getVillagerData().getType());
            extra.moveTo(resident.position());
            assign(extra, level);
            level.addFreshEntity(extra);
        }
    }

    static void assign(Villager v, ServerLevel level) {
        for (var memory :
                java.util.List.of(MemoryModuleType.JOB_SITE, MemoryModuleType.POTENTIAL_JOB_SITE)) {
            v.releasePoi(memory);
            v.getBrain().eraseMemory(memory);
        }
        v.setVillagerData(v.getVillagerData().setProfession(MR_PINK.value()));
        v.setVillagerXp(1); // Keep this workstation-free profession through vanilla job resets.
        v.setCustomName(Component.literal("Mr Pink"));
        v.refreshBrain(level);
        stock(v, System.currentTimeMillis());
    }

    static void stock(AbstractVillager v, long now) {
        var offers = v.getOffers();
        if (now >= v.getPersistentData().getLong(NEXT) || offers.isEmpty()) {
            var drinks = PotionPack.DRINKS;
            var drink = drinks.get(v.getRandom().nextInt(drinks.size())).get();
            offers.clear();
            offers.add(
                    new MerchantOffer(
                            new ItemCost(Items.IRON_NUGGET, 5),
                            drink.getDefaultInstance(),
                            1,
                            0,
                            0));
            v.getPersistentData().putLong(NEXT, now + DAY);
        }

        // Upgrade saved traders without replacing their drink or clearing its use count.
        var can = PotionPack.returnCan();
        if (offers.size() != 2 || !offers.get(1).getBaseCostA().is(can)) {
            offers.subList(1, offers.size()).clear();
            offers.add(
                    new MerchantOffer(
                            new ItemCost(can, 1),
                            new ItemStack(Items.IRON_NUGGET, 7),
                            Integer.MAX_VALUE,
                            0,
                            0));
        }
    }

    @SubscribeEvent
    static void sold(TradeWithVillagerEvent event) {
        var v = event.getAbstractVillager();
        if (isVendor(v)
                && event.getMerchantOffer().getResult().getItem()
                        instanceof PotionPack.PackPotion) {
            v.getPersistentData().putLong(NEXT, System.currentTimeMillis() + DAY);
        }
    }
}
