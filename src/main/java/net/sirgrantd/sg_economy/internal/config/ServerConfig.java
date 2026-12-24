package net.sirgrantd.sg_economy.internal.config;

import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.sirgrantd.sg_economy.SGEconomyMod;
import net.sirgrantd.sg_economy.internal.network.payloads.SyncServerConfigS2C;

@EventBusSubscriber(modid = SGEconomyMod.MOD_ID)
public class ServerConfig {

    public static volatile boolean isDecimalCurrency;
    public static volatile boolean isEnablePayCommand;

    public static class Config {
        public static final ModConfigSpec.Builder CONFIG_BUILDER = new ModConfigSpec.Builder();

        public static final ModConfigSpec.ConfigValue<Boolean> IS_DECIMAL_CURRENCY;
        public static final ModConfigSpec.ConfigValue<Boolean> IS_ENABLE_PAY_COMMAND;

        public static final ModConfigSpec SPEC;

        static {
            CONFIG_BUILDER.push("ECONOMY SETTINGS");

            IS_DECIMAL_CURRENCY = CONFIG_BUILDER
                    .comment(
                            "If true, the economy will use decimal currency (e.g., 10.5 coins). If false, it will use whole numbers only.")
                    .comment("Note: Changing this setting affects players existing balances.")
                    .define("is_decimal_currency", false);

            CONFIG_BUILDER.pop();

            CONFIG_BUILDER.push("PAY COMMAND");

            IS_ENABLE_PAY_COMMAND = CONFIG_BUILDER
                    .comment("If true, the /coins pay command will be active.")
                    .define("is_enable_pay_command", true);

            CONFIG_BUILDER.pop();

            SPEC = CONFIG_BUILDER.build();
        }
    }

    public static void bakeConfig() {
        bakeConfigInternal();
    }

    private static boolean bakeConfigInternal() {
        if (!Config.SPEC.isLoaded()) {
            return false;
        }

        boolean nextDecimalCurrency = Config.IS_DECIMAL_CURRENCY.get();
        boolean nextEnablePayCommand = Config.IS_ENABLE_PAY_COMMAND.get();

        boolean syncedChanged = isDecimalCurrency != nextDecimalCurrency
                || isEnablePayCommand != nextEnablePayCommand;

        isDecimalCurrency = nextDecimalCurrency;
        isEnablePayCommand = nextEnablePayCommand;

        return syncedChanged;
    }

    private static void syncConfigToPlayers() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isRunning()) {
            return;
        }

        server.execute(() -> {
            if (!server.isRunning()
                    || server.getPlayerList() == null
                    || server.getPlayerList().getPlayers().isEmpty()) {
                return;
            }

            PacketDistributor.sendToAllPlayers(
                    new SyncServerConfigS2C(isDecimalCurrency, isEnablePayCommand));
        });
    }

    @SubscribeEvent
    public static void onLoad(final ModConfigEvent.Loading event) {
        if (event.getConfig().getType() == ModConfig.Type.SERVER
                && event.getConfig().getSpec() == Config.SPEC) {
            bakeConfigInternal();
        }
    }

    @SubscribeEvent
    public static void onReload(final ModConfigEvent.Reloading event) {
        if (event.getConfig().getType() == ModConfig.Type.SERVER
                && event.getConfig().getSpec() == Config.SPEC) {
            if (bakeConfigInternal()) {
                syncConfigToPlayers();
            }
        }
    }
}
