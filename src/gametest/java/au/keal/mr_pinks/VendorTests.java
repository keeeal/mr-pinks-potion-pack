package au.keal.mr_pinks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PotionPack.MOD_ID)
@PrefixGameTestTemplate(false)
public class VendorTests {
    @GameTest(
            templateNamespace = "minecraft",
            template = "village/plains/houses/plains_small_house_1")
    public static void wanderingTrader(GameTestHelper test) {
        var level = test.getLevel();
        // Seed both outcomes rather than relying on a probability threshold.
        for (boolean pink : new boolean[] {false, true}) {
            var trader = new WanderingTrader(EntityType.WANDERING_TRADER, level);
            var original = trader.getOffers().getFirst();
            long seed = 0;
            do {
                trader.getRandom().setSeed(seed++);
            } while (trader.getRandom().nextBoolean() != pink);
            trader.getRandom().setSeed(seed - 1);
            level.addFreshEntity(trader);
            test.assertTrue(Vendor.isVendor(trader) == pink, "Wrong wandering trader roll");
            var offer = trader.getOffers().getFirst();
            if (pink) {
                test.assertTrue(
                        trader.getName().getString().equals("Mr Pink")
                                && trader.getOffers().size() == 2,
                        "Expected a single Mr Pink trade");
                test.assertTrue(
                        offer.getCostA().is(Items.IRON_NUGGET)
                                && offer.getCostA().getCount() == 5
                                && PotionPack.DRINKS.stream()
                                        .anyMatch(item -> offer.getResult().is(item.get())),
                        "Wrong offer");
                trader.setTradingPlayer(FakePlayerFactory.getMinecraft(level));
                trader.notifyTrade(offer);
                trader.setTradingPlayer(null);
                checkReturns(test, trader);
            } else {
                test.assertTrue(
                        offer == original && !trader.hasCustomName(), "Ordinary trader changed");
            }
            var loaded = new WanderingTrader(EntityType.WANDERING_TRADER, level);
            loaded.load(trader.saveWithoutId(new CompoundTag()));
            Vendor.traderSpawned(new EntityJoinLevelEvent(loaded, level));
            test.assertTrue(Vendor.isVendor(loaded) == pink, "Rerolled trader");
            if (pink)
                test.assertTrue(
                        loaded.getOffers().getFirst().isOutOfStock(), "Sale lost on reload");
            trader.discard();
        }
        test.succeed();
    }

    @GameTest(
            templateNamespace = "minecraft",
            template = "village/plains/houses/plains_small_house_1")
    public static void vendor(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var poi = level.getPoiManager();
        poi.add(
                pos,
                level.registryAccess()
                        .registryOrThrow(Registries.POINT_OF_INTEREST_TYPE)
                        .getHolderOrThrow(PoiTypes.MEETING));
        poi.take(
                type -> type.is(PoiTypes.MEETING),
                (type, location) -> location.equals(pos),
                pos,
                1);
        var v = test.spawn(EntityType.VILLAGER, 2, 2, 2);
        Vendor.ensureVendor(level, v);
        test.assertTrue(
                Vendor.isVendor(v) && v.getName().getString().equals("Mr Pink"),
                "Missing village vendor");
        var other = test.spawn(EntityType.VILLAGER, 3, 2, 2);
        Vendor.ensureVendor(level, other);
        test.assertTrue(!Vendor.isVendor(other), "Duplicate village vendor");
        Vendor.assign(other, level);
        var offer = v.getOffers().getFirst();
        test.assertTrue(
                v.getOffers().size() == 2
                        && offer.getCostA().is(Items.IRON_NUGGET)
                        && offer.getCostA().getCount() == 5
                        && offer.getMaxUses() == 1,
                "Incorrect trade");
        test.assertTrue(
                PotionPack.DRINKS.stream().anyMatch(item -> offer.getResult().is(item.get())),
                "Wrong drink");
        v.setTradingPlayer(FakePlayerFactory.getMinecraft(level));
        v.getPersistentData().putLong("mr_pinks:next_stock", 1);
        long before = System.currentTimeMillis();
        v.notifyTrade(offer);
        v.setTradingPlayer(null);
        long deadline = v.getPersistentData().getLong("mr_pinks:next_stock");
        test.assertTrue(
                deadline >= before + 86400000L
                        && deadline <= System.currentTimeMillis() + 86400000L,
                "Sale must start a 24-hour cooldown");
        v.restock();
        test.assertTrue(
                offer.isOutOfStock() && !other.getOffers().getFirst().isOutOfStock(),
                "Stock not independent");
        var loaded = new Villager(EntityType.VILLAGER, level);
        v.getOffers().remove(1); // Simulate a saved trader from before can returns.
        loaded.load(v.saveWithoutId(new CompoundTag()));
        Vendor.stock(loaded, deadline - 1);
        test.assertTrue(
                Vendor.isVendor(loaded) && loaded.getOffers().getFirst().isOutOfStock(),
                "Early restock");
        checkReturns(test, loaded);
        Vendor.stock(loaded, deadline);
        test.assertTrue(
                loaded.getOffers().size() == 2 && !loaded.getOffers().getFirst().isOutOfStock(),
                "No restock");
        poi.remove(pos);
        test.succeed();
    }

    static boolean isExpectedCan(net.minecraft.world.item.ItemStack stack) {
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        return net.neoforged.fml.ModList.get().isLoaded("aquaculture")
                ? id.equals(PotionPack.AQUACULTURE_CAN)
                : stack.is(PotionPack.TIN_CAN.get());
    }

    private static void checkReturns(GameTestHelper test, AbstractVillager trader) {
        var exchange = trader.getOffers().get(1);
        test.assertTrue(
                isExpectedCan(exchange.getCostA())
                        && exchange.getCostA().getCount() == 1
                        && exchange.getResult().is(Items.IRON_NUGGET)
                        && exchange.getResult().getCount() == 7,
                "Can exchange");
        long deadline = trader.getPersistentData().getLong("mr_pinks:next_stock");
        trader.getPersistentData().putLong("mr_pinks:next_stock", deadline + 10000);
        trader.setTradingPlayer(FakePlayerFactory.getMinecraft(test.getLevel()));
        trader.notifyTrade(exchange);
        trader.setTradingPlayer(null);
        test.assertTrue(
                !exchange.isOutOfStock()
                        && trader.getOffers().getFirst().isOutOfStock()
                        && trader.getPersistentData().getLong("mr_pinks:next_stock")
                                == deadline + 10000,
                "Stock interference");
        trader.getPersistentData().putLong("mr_pinks:next_stock", deadline);
    }
}
