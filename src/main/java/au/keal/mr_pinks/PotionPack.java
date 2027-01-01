package au.keal.mr_pinks;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

@Mod(PotionPack.MOD_ID)
public class PotionPack {
    public static final String MOD_ID = "mr_pinks";
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);

    static final List<DeferredItem<PackPotion>> DRINKS = new ArrayList<>();
    static final DeferredItem<Item> TIN_CAN = ITEMS.registerSimpleItem("tin_can");
    static final ResourceLocation AQUACULTURE_CAN =
            ResourceLocation.fromNamespaceAndPath("aquaculture", "tin_can");

    static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, MOD_ID);

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MOD_ID);
    static final java.util.function.Supplier<AttachmentType<Boolean>> TIME_FIELD =
            ATTACHMENTS.register(
                    "time_field",
                    () -> AttachmentType.builder(() -> false).sync(ByteBufCodecs.BOOL).build());

    public record Bounce(double x, double z) implements CustomPacketPayload {
        public static Bounce reflected(double x, double z) {
            return new Bounce(x * .9, z * .9);
        }

        private static final Type<Bounce> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(MOD_ID, "bounce"));

        @Override
        public Type<Bounce> type() {
            return TYPE;
        }
    }

    public static final java.util.function.Supplier<AttachmentType<Bounce>> PENDING_BOUNCE =
            ATTACHMENTS.register(
                    "pending_bounce", () -> AttachmentType.builder(() -> new Bounce(0, 0)).build());

    record Dash(float yaw) implements CustomPacketPayload {
        private static final Type<Dash> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(MOD_ID, "dash"));

        @Override
        public Type<Dash> type() {
            return TYPE;
        }
    }

    static final java.util.function.Supplier<AttachmentType<Dash>> PENDING_DASH =
            ATTACHMENTS.register(
                    "pending_dash", () -> AttachmentType.builder(() -> new Dash(0)).build());

    private static void registerPackets(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToClient(
                        Dash.TYPE,
                        ByteBufCodecs.FLOAT.map(Dash::new, Dash::yaw),
                        (dash, context) -> context.player().setData(PENDING_DASH, dash));
        event.registrar("1")
                .playToClient(
                        Bounce.TYPE,
                        StreamCodec.composite(
                                ByteBufCodecs.DOUBLE,
                                Bounce::x,
                                ByteBufCodecs.DOUBLE,
                                Bounce::z,
                                Bounce::new),
                        (bounce, context) -> {
                            var player = context.player();
                            if (!Perk.BUMPER.on(player)) return;
                            player.setDeltaMovement(bounce.x(), .3, bounce.z());
                            player.setData(PENDING_BOUNCE, bounce);
                        });
    }

    private static final ModConfigSpec.Builder CONFIG = new ModConfigSpec.Builder();
    public static final ModConfigSpec.BooleanValue BULLDOZE =
            CONFIG.define("wreckingBallBreaksBlocks", true);

    public PotionPack(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, CONFIG.build());
        ATTACHMENTS.register(bus);
        bus.addListener(PotionPack::registerPackets);
        registerDrink("blue", Mix.GILLS);
        registerDrink("gold", Mix.INERTIA);
        registerDrink("red", Mix.COMBUSTION);
        registerDrink("white", Mix.REVERSE_RUSH);
        Vendor.PROFESSIONS.register(bus);
        ITEMS.register(bus);
        Perk.values(); // Initialise the additional status registrations before the registry event.
        EFFECTS.register(bus);
        bus.addListener(PotionPack::addToCreativeTab);
    }

    private static void registerDrink(String color, Mix mix) {
        DRINKS.add(
                ITEMS.registerItem(
                        color + "_potion", properties -> new PackPotion(properties, mix)));
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            DRINKS.forEach(drink -> event.accept(drink.get()));
        } else if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(TIN_CAN.get());
        }
    }

    static Item returnCan() {
        return BuiltInRegistries.ITEM.getOptional(AQUACULTURE_CAN).orElse(TIN_CAN.get());
    }

    static class PackPotion extends PotionItem {
        private final Mix mix;

        PackPotion(Item.Properties properties, Mix mix) {
            super(properties.stacksTo(24));
            this.mix = mix;
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
            // Vanilla inserts a glass bottle directly into inventory for multi-item stacks.
            boolean stacked =
                    stack.getCount() > 1 && user instanceof Player p && !p.hasInfiniteMaterials();
            ItemStack result = super.finishUsingItem(stacked ? stack.split(1) : stack, level, user);
            if (user instanceof ServerPlayer player) {
                Mix.drink(player, mix);
                if (stacked)
                    player.getInventory().placeItemBackInInventory(new ItemStack(returnCan()));
            }
            if (stacked) return stack;
            if (!result.is(Items.GLASS_BOTTLE)) {
                return result;
            }

            return new ItemStack(returnCan());
        }

        @Override
        public void appendHoverText(
                ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            // Suppress vanilla potion details until the drink is consumed.
        }

        // PotionItem defaults to a water bottle, which can turn dirt into mud.
        @Override
        public ItemStack getDefaultInstance() {
            return new ItemStack(this);
        }

        @Override
        public String getDescriptionId(ItemStack stack) {
            return getDescriptionId();
        }
    }
}
