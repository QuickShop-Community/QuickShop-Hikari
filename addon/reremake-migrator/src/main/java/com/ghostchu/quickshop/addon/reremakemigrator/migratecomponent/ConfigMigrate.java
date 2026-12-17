package com.ghostchu.quickshop.addon.reremakemigrator.migratecomponent;

import com.ghostchu.quickshop.QuickShop;
import com.ghostchu.quickshop.addon.reremakemigrator.Main;
import com.ghostchu.quickshop.util.ProgressMonitor;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

public class ConfigMigrate extends AbstractMigrateComponent {

  // tax-free-for-unlimited-shop
  //
  private final String[] DIRECT_COPY_KEYS =
      new String[] {
        "game-language",
        "enabled-languages",
        "mojangapi-mirror",
        "dev-mode",
        "tax",
        "tax-account",
        "unlimited-shop-owner-change",
        "unlimited-shop-owner-change-account",
        "show-tax",
        "respect-item-flag",
        "currency",
        "logging",
        "trying-fix-banlance-insuffient",
        "include-offlineplayer-list",
        "economy-type",
        "use-decimal-format",
        "decimal-format",
        "send-display-item-protection-alert",
        "send-shop-protection-alert",
        "chat-type",
        "limits",
        "shop-block",
        "shop.cost",
        "shop.refund",
        "shop.sending-stock-message-to-staffs",
        "shop.disable-creative-mode-trading",
        "shop.disable-super-tool",
        "shop.allow-owner-break-shop-sign",
        "shop.price-change-requires-fee",
        "shop.fee-for-price-change",
        "shop.lock",
        "shop.disable-quick-create",
        "shop.auto-sign",
        "shop.sign-glowing",
        "shop.sign-dye-color",
        "shop.pay-unlimited-shop-owners",
        "shop.display-items",
        "shop.display-items-check-ticks",
        "shop.display-type",
        "shop.display-auto-despawn",
        "shop.display-despawn-range",
        "shop.display-check-time",
        "shop.display-allow-stacks",
        "shop.finding",
        "shop.alternate-currency-symbol",
        "shop.alternate-currency-symbol-list",
        "shop.disable-vault-format",
        "shop.currency-symbol-on-right",
        "shop.ignore-unlimited-shop-messages",
        "shop.auto-fetch-shop-messages",
        "shop.ignore-cancel-chat-event",
        "shop.allow-shop-without-space-for-sign",
        "shop.maximum-digits-in-price",
        "shop.show-owner-uuid-in-controlpanel-if-op",
        "shop.sign-material",
        "shop.use-enchantment-for-enchanted-book",
        "shop.use-effect-for-potion-item",
        "shop.blacklist-world",
        "shop.blacklist-lores",
        "shop.protection-checking",
        "shop.protection-checking-blacklist",
        "shop.protection-checking-listener-blacklist",
        "shop.max-shops-checks-in-once",
        "shop.display-item-use-name",
        "shop.update-sign-when-inventory-moving",
        "shop.allow-economy-loan",
        "shop.word-for-trade-all-items",
        "shop.ongoing-fee",
        "shop.force-load-downgrade-items",
        "shop.remove-protection-trigger",
        "shop.allow-stacks",
        "shop.force-use-item-original-name",
        "blacklist",
        "plugin.Multiverse-Core",
        "plugin.WorldEdit",
        "effect",
        "matcher",
        "protect.explode",
        "protect.hopper",
        "protect.entity",
        "custom-item-stacksize",
        "purge",
        "debug"
      };

  public ConfigMigrate(
      final Main main,
      final QuickShop hikari,
      final org.maxgamer.quickshop.QuickShop reremake,
      final CommandSender sender) {

    super(main, hikari, reremake, sender);
  }

  @Override
  public boolean migrate() {

    copyValues();
    migrateCommandAlias();
    migratePriceRestrictions();
    setFixedConfigValues();
    getHikariJavaPlugin().reloadConfig();
    return true;
  }

  private void migrateCommandAlias() {

    final List<String> commandAlias = getReremake().getConfig().getStringList("custom-commands");
    if (!commandAlias.contains("qs")) {
      commandAlias.add("qs");
    }
    getHikari().getConfig().set("custom-commands", commandAlias);
    getHikariJavaPlugin().saveConfig();
  }

  private void setFixedConfigValues() {

    getHikari().getConfig().set("legacy-updater.shop-sign", true);
  }

  private void migratePriceRestrictions() {
    // Generating price-restriction.yml, copy from SimplePriceLimiter.java
    text("modules.config.migrate-price-restriction").send();
    final File configFile =
        new File(getHikariJavaPlugin().getDataFolder(), "price-restriction.yml");
    if (!configFile.exists()) {
      try {
        Files.copy(getHikariJavaPlugin().getResource("price-restriction.yml"), configFile.toPath());
      } catch (final IOException e) {
        getHikari().logger().warn("Failed to copy price-restriction.yml.yml to plugin folder!", e);
      }
    }
    final FileConfiguration configuration = YamlConfiguration.loadConfiguration(configFile);
    // migrate the minimum-price and maximum-price
    configuration.set("undefined.min", getReremake().getConfig().get("shop.minimum-price", "0.01"));
    configuration.set(
        "undefined.max",
        getReremake().getConfig().get("shop.maximum-price", 999999999999999999999999999.99d));
    configuration.set("enable", true);
    // migrate the whole-number setting from Reremake configuration
    configuration.set(
        "whole-number-only", getReremake().getConfig().get("shop.whole-number-prices-only"));
    final List<String> str = getReremake().getConfig().getStringList("shop.price-restriction");
    for (final String record :
        new ProgressMonitor<>(
            str,
            (triple) ->
                text(
                        "modules.migrate-price-restriction-entry",
                        triple.getLeft(),
                        triple.getMiddle())
                    .send())) {
      try {
        final String[] records = record.split(";");
        if (records.length != 3) {
          continue;
        }
        final Material material = Material.matchMaterial(records[0]);
        final double min = Double.parseDouble(records[1]);
        final double max = Double.parseDouble(records[2]);
        final String name = UUID.randomUUID().toString().replace("-", "");
        if (material == null) {
          continue;
        }
        configuration.set("rules." + name + ".items", List.of(material));
        configuration.set("rules." + name + ".currency", List.of("*"));
        configuration.set("rules." + name + ".min", min);
        configuration.set("rules." + name + ".max", max);
      } catch (final Exception e) {
        getHikari().logger().warn("Failed to migrate rule {}", record, e);
      }
    }
    try {
      configuration.save(configFile);
    } catch (final IOException e) {
      getHikari().logger().warn("Failed to save the price-restriction.yml", e);
    }
  }

  private void copyValues() {

    text("modules.config.copy-values", DIRECT_COPY_KEYS.length).send();
    for (final String directCopyKey :
        new ProgressMonitor<>(
            DIRECT_COPY_KEYS,
            triple ->
                text(
                        "modules.config.copying-value",
                        triple.getRight(),
                        triple.getLeft(),
                        triple.getMiddle())
                    .send())) {
      copyValue(directCopyKey);
    }
    getHikariJavaPlugin().saveConfig();
  }

  private void copyValue(final String keyName) {

    if (getReremake().getConfig().contains(keyName)) {
      final Object value = getReremake().getConfig().get(keyName);
      // Handle ConfigurationSection (MemorySection) by converting it to a basic type
      if (value instanceof ConfigurationSection) {
        final ConfigurationSection section = (ConfigurationSection) value;
        copyConfigurationSection(keyName, section);
      } else {
        getHikari().getConfig().set(keyName, value);
      }
    }
  }

  private void copyConfigurationSection(
      final String parentKey, final ConfigurationSection section) {
    for (final String key : section.getKeys(false)) {
      final Object value = section.get(key);
      final String fullKey = parentKey + "." + key;
      if (value instanceof ConfigurationSection) {
        copyConfigurationSection(fullKey, (ConfigurationSection) value);
      } else {
        getHikari().getConfig().set(fullKey, value);
      }
    }
  }
}
