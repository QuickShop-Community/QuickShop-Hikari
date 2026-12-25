package com.ghostchu.quickshop.shop;

import com.ghostchu.quickshop.QuickShop;
import com.ghostchu.quickshop.api.economy.EconomyProvider;
import com.ghostchu.quickshop.api.event.Phase;
import com.ghostchu.quickshop.api.event.QSHandleChatEvent;
import com.ghostchu.quickshop.api.event.display.ItemPreviewComponentPopulateEvent;
import com.ghostchu.quickshop.api.event.display.ItemPreviewComponentPrePopulateEvent;
import com.ghostchu.quickshop.api.event.economy.ShopEnhancedTaxEvent;
import com.ghostchu.quickshop.api.event.economy.ShopPurchaseEvent;
import com.ghostchu.quickshop.api.event.economy.ShopSuccessPurchaseEvent;
import com.ghostchu.quickshop.api.event.general.ShopInfoPanelEvent;
import com.ghostchu.quickshop.api.event.management.ShopCreateEvent;
import com.ghostchu.quickshop.api.event.management.ShopDeleteEvent;
import com.ghostchu.quickshop.api.inventory.InventoryWrapper;
import com.ghostchu.quickshop.api.inventory.InventoryWrapperManager;
import com.ghostchu.quickshop.api.localization.text.ProxiedLocale;
import com.ghostchu.quickshop.api.obj.QUser;
import com.ghostchu.quickshop.api.shop.IShopLayoutProvider;
import com.ghostchu.quickshop.api.shop.IShopType;
import com.ghostchu.quickshop.api.shop.Info;
import com.ghostchu.quickshop.api.shop.PriceLimiter;
import com.ghostchu.quickshop.api.shop.PriceLimiterCheckResult;
import com.ghostchu.quickshop.api.shop.Shop;
import com.ghostchu.quickshop.api.shop.ShopManager;
import com.ghostchu.quickshop.api.shop.cache.ShopCacheNamespacedKey;
import com.ghostchu.quickshop.api.shop.permission.BuiltInShopPermission;
import com.ghostchu.quickshop.api.shop.state.ShopState;
import com.ghostchu.quickshop.api.shop.state.impl.ActiveState;
import com.ghostchu.quickshop.api.shop.state.impl.FrozenState;
import com.ghostchu.quickshop.api.shop.tax.TaxManager;
import com.ghostchu.quickshop.api.shop.tax.TaxRates;
import com.ghostchu.quickshop.api.shop.trading.TradeResult;
import com.ghostchu.quickshop.api.shop.type.BuyingType;
import com.ghostchu.quickshop.api.shop.type.FrozenType;
import com.ghostchu.quickshop.api.shop.type.SellingType;
import com.ghostchu.quickshop.common.util.CalculateUtil;
import com.ghostchu.quickshop.common.util.CommonUtil;
import com.ghostchu.quickshop.common.util.RomanNumber;
import com.ghostchu.quickshop.economy.QSBenefitProvider;
import com.ghostchu.quickshop.economy.transaction.QSEconomyTransaction;
import com.ghostchu.quickshop.economy.transaction.QSEconomyTransactionBuilder;
import com.ghostchu.quickshop.obj.QUserImpl;
import com.ghostchu.quickshop.shop.cache.SimpleShopInventoryCountCache;
import com.ghostchu.quickshop.shop.inventory.BukkitInventoryWrapper;
import com.ghostchu.quickshop.shop.inventory.BukkitInventoryWrapperManager;
import com.ghostchu.quickshop.shop.tax.QuickShopTaxManager;
import com.ghostchu.quickshop.util.ChatSheetPrinter;
import com.ghostchu.quickshop.util.ExpiringSet;
import com.ghostchu.quickshop.util.MsgUtil;
import com.ghostchu.quickshop.util.ShopUtil;
import com.ghostchu.quickshop.util.Util;
import com.ghostchu.quickshop.util.holder.Result;
import com.ghostchu.quickshop.util.logger.Log;
import com.ghostchu.simplereloadlib.ReloadResult;
import com.ghostchu.simplereloadlib.ReloadStatus;
import com.ghostchu.simplereloadlib.Reloadable;
import com.google.common.collect.Maps;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Sign;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.block.data.type.WallSign;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionData;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Manage a lot of shops. */
public class SimpleShopManager extends AbstractShopManager implements ShopManager, Reloadable {

  public static final String DEFAULT_TYPE = "BUYING";

  public static final NamespacedKey CHEST_SHOP =
      new NamespacedKey(QuickShop.getInstance().getJavaPlugin(), "chest_shop");
  public static final NamespacedKey CHEST_SHOP_OWNER =
      new NamespacedKey(QuickShop.getInstance().getJavaPlugin(), "chest_shop_owner");

  protected final Map<UUID, Long> cooldowns = Maps.newConcurrentMap();
  protected final Map<Integer, IShopType> shopTypes = Maps.newConcurrentMap();
  protected final Map<String, ShopState> shopStates = Maps.newConcurrentMap();
  protected final ConcurrentLinkedQueue<Long> inDeletion = new ConcurrentLinkedQueue<>();

  /**
   * Per-(player, shop) sliding-window rate-limit for the shop info panel send. A key of {@code
   * playerUuid|world:x,y,z} still present in the set means the player clicked this same shop within
   * {@code shop.info-panel.click-cooldown} ms, so {@link #sendShopInfo} returns early—no
   * header/owner/item/stock lines are rebuilt and re-sent, while trading and the how-many prompt
   * (which live in {@code ShopUtil} after this call) keep working.
   *
   * <p>The cooldown is refreshed on every click (sliding window): a player spam-clicking the same
   * shop sees the info panel exactly once and never again until they stop clicking for longer than
   * the configured cooldown.
   */
  private ExpiringSet<String> infoRateLimit;

  protected final InteractiveManager interactiveManager;
  protected final TaxManager taxManager;
  @Nullable private QUser cacheTaxAccount;
  private QUser cacheUnlimitedShopAccount;
  private SimplePriceLimiter priceLimiter;
  private boolean useOldCanBuildAlgorithm;
  private boolean autoSign;
  private int maximumDigitsLimit;
  private boolean allowNoSpaceForSign;
  private boolean useDecFormat;
  private double shopCreateCost;
  private boolean useShopLock;
  private boolean showTax;
  private boolean payUnlimitedShopOwner;
  private String tradeAllKeyword;
  private boolean disableCreativePurchase;
  private boolean sendStockMessageToStaff;
  private boolean useShopableChecks;
  private boolean useShopCache;
  private boolean debugShopDeletion;
  private IShopLayoutProvider shopLayoutProvider;
  private DateTimeFormatter dateTimeFormatter;

  // Initialize our shop types
  public static final BuyingType BUYING_TYPE = new BuyingType();
  public static final SellingType SELLING_TYPE = new SellingType();
  public static final FrozenType FROZEN_TYPE = new FrozenType();

  // Initialize our shop states
  public static final ActiveState ACTIVE_STATE = new ActiveState();
  public static final FrozenState FROZEN_STATE = new FrozenState();

  public SimpleShopManager(@NotNull final QuickShop plugin) {

    super(plugin);
    Util.ensureThread(false);
    plugin.getReloadManager().register(this);
    this.interactiveManager = new InteractiveManager(plugin);
    this.shopLayoutProvider = new SimpleShopLayoutProvider(plugin);
    this.taxManager = new QuickShopTaxManager();
    init();
  }

  @Override
  @NotNull
  public ShopManager.InteractiveManager getInteractiveManager() {

    return this.interactiveManager;
  }

  @Override
  public void init() {

    super.init();
    Log.debug("Loading built-in shop types.");
    addShopType(BUYING_TYPE);
    addShopType(SELLING_TYPE);
    addShopType(FROZEN_TYPE);

    addShopState(ACTIVE_STATE);
    addShopState(FROZEN_STATE);

    Log.debug("Loading caching tax account...");
    final String taxAccount = taxManager().taxAccount();
    if (!taxAccount.isEmpty()) {
      this.cacheTaxAccount = QUserImpl.createSync(plugin.getPlayerFinder(), taxAccount);
    } else {
      // disable tax account
      cacheTaxAccount = null;
    }
    if (plugin.getConfig().getBoolean("unlimited-shop-owner-change")) {
      String uAccount = plugin.getConfig().getString("unlimited-shop-owner-change-account", "");
      if (uAccount.isEmpty()) {
        uAccount = "quickshop";
        plugin
            .logger()
            .warn("unlimited-shop-owner-change-account is empty, default to \"quickshop\"");
      }
      cacheUnlimitedShopAccount = QUserImpl.createSync(plugin.getPlayerFinder(), uAccount);
    }
    if (this.priceLimiter == null) {
      this.priceLimiter = new SimplePriceLimiter(plugin);
    }
    this.useOldCanBuildAlgorithm = plugin.getConfig().getBoolean("limits.old-algorithm");
    this.autoSign = plugin.getConfig().getBoolean("shop.auto-sign");
    this.maximumDigitsLimit = plugin.getConfig().getInt("shop.maximum-digits-in-price", -1);
    this.allowNoSpaceForSign =
        plugin.getConfig().getBoolean("shop.allow-shop-without-space-for-sign");
    this.useDecFormat = plugin.getConfig().getBoolean("use-decimal-format");
    this.shopCreateCost = plugin.getConfig().getDouble("shop.cost");
    this.useShopLock = plugin.getConfig().getBoolean("shop.lock");
    this.showTax = plugin.getConfig().getBoolean("shop-tax.show");
    this.payUnlimitedShopOwner = plugin.getConfig().getBoolean("shop.pay-unlimited-shop-owners");
    this.tradeAllKeyword = plugin.getConfig().getString("shop.word-for-trade-all-items", "all");
    this.disableCreativePurchase =
        plugin.getConfig().getBoolean("shop.disable-creative-mode-trading");
    this.debugShopDeletion = plugin.getConfig().getBoolean("debug.shop-deletion", false);
    this.sendStockMessageToStaff =
        plugin.getConfig().getBoolean("shop.sending-stock-message-to-staffs");
    this.useShopableChecks = plugin.getConfig().getBoolean("shop.shoppable-check", false);
    this.useShopCache = plugin.getConfig().getBoolean("shop.use-cache", true);
    this.infoRateLimit =
        new ExpiringSet<>(
            Math.max(0L, plugin.getConfig().getLong("shop.info-panel.click-cooldown", 1000L)),
            TimeUnit.MILLISECONDS);

    final String pattern =
        plugin.getConfig().getString("shop.message_date_time_formatter", "yyyy-MM-dd HH:mm");
    try {
      this.dateTimeFormatter = DateTimeFormatter.ofPattern(pattern);
      this.dateTimeFormatter.format(LocalDateTime.now()); // Test it out
    } catch (final Throwable throwable) {
      this.dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
      plugin.logger().warn("Invalid date time pattern configured '{}'", pattern);
    }
  }

  /**
   * Provides an instance of {@code IShopLayoutProvider} responsible for managing shop layouts.
   *
   * @return an implementation of {@code IShopLayoutProvider} that handles the shop layout
   *     configuration.
   */
  @Override
  public IShopLayoutProvider shopLayoutProvider() {

    return shopLayoutProvider;
  }

  /**
   * Retrieves an instance of the TaxManager class, responsible for handling tax-related
   * computations and operations within the application.
   *
   * @return an instance of TaxManager that manages tax calculations and logic.
   */
  @Override
  public TaxManager taxManager() {

    return taxManager;
  }

  /**
   * Retrieves a map of cooldown information where the keys represent unique identifiers (UUIDs),
   * and the values represent the corresponding timestamps indicating when the cooldown expires.
   *
   * @return A map mapping UUIDs to their cooldown expiration timestamps in milliseconds.
   */
  @Override
  public Map<UUID, Long> findCooldown() {

    return cooldowns;
  }

  /**
   * Sets the shop layout provider to customize the layout of the shop.
   *
   * @param provider the instance of IShopLayoutProvider that defines the layout of the shop
   */
  @Override
  public void shopLayoutProvider(final IShopLayoutProvider provider) {

    this.shopLayoutProvider = provider;
  }

  /**
   * Retrieves a map containing shop types.
   *
   * @return a map where the key is an integer representing the shop type ID, and the value is an
   *     object implementing the IShopType interface, which provides details about a shop type.
   */
  @Override
  public Map<Integer, IShopType> shopTypes() {

    return shopTypes;
  }

  /**
   * Retrieves the shop type associated with the specified ID. If no shop type is found, returns a
   * default shop type.
   *
   * @param id the identifier for the desired shop type
   * @return the shop type associated with the given ID, or a default shop type if none exists
   */
  @Override
  @NotNull
  public IShopType shopTypeOrDefault(final int id) {

    final Optional<IShopType> type = shopType(id);
    return type.orElse(SELLING_TYPE);
  }

  /**
   * Retrieves the shop type associated with the given identifier, or returns a default shop type if
   * no match is found.
   *
   * @param identifier the unique identifier for the shop type to retrieve
   * @return the corresponding IShopType if found, or a default IShopType if no match exists
   */
  @Override
  @NotNull
  public IShopType shopTypeOrDefault(final String identifier) {

    final Optional<IShopType> type = shopType(identifier);
    return type.orElse(SELLING_TYPE);
  }

  /**
   * Retrieves a map of shop states where the keys are shop identifiers and the values are the
   * corresponding shop states.
   *
   * @return a non-null map containing shop identifiers as keys and their corresponding {@link
   *     ShopState} objects as values.
   */
  @Override
  @NotNull
  public Map<String, ShopState> shopStates() {

    return shopStates;
  }

  /**
   * Retrieves the ShopState associated with the specified identifier. If no ShopState is found for
   * the identifier, a default ShopState is returned.
   *
   * @param identifier the unique identifier for the shop state to retrieve
   * @return the ShopState associated with the identifier, or a default ShopState if not found
   */
  @Override
  @NotNull
  public ShopState shopStateOrDefault(final String identifier) {

    if (identifier == null) {
      return ACTIVE_STATE;
    }

    final Optional<ShopState> type = shopState(identifier);
    return type.orElse(ACTIVE_STATE);
  }

  @Override
  public boolean actionBuying(
      @NotNull final Player buyer,
      @NotNull final InventoryWrapper buyerInventory,
      @NotNull final EconomyProvider eco,
      @NotNull final Info info,
      @NotNull final Shop shop,
      final int amount) {

    final QUser buyerQUser = QUserImpl.createFullFilled(buyer);
    if (!plugin.perm().hasPermission(buyer, "quickshop.other.use")
        && !shop.playerAuthorize(buyer.getUniqueId(), BuiltInShopPermission.PURCHASE)) {
      plugin.text().of("no-permission").send();
      return false;
    }

    if (shop.getOwner().getUniqueId() != null
        && shop.getOwner().getUniqueId().equals(buyer.getUniqueId())
        && !plugin.perm().hasPermission(buyer, "quickshop.self-trade")) {
      plugin.text().of(buyer, "shop-owner-self-trade-denied").send();
      return false;
    }

    if (shopIsNotValid(buyerQUser, info, shop)) {
      return false;
    }

    int space = shop.getRemainingSpace();

    if (space == -1) {
      space = Integer.MAX_VALUE;
    }

    // Money handling
    // BUYING MODE  Shop Owner -> Player
    final TaxRates taxRates = taxManager.provider().calculateTax(shop, buyerQUser);

    final ShopEnhancedTaxEvent taxEvent = new ShopEnhancedTaxEvent(shop, taxRates, buyerQUser);
    taxEvent.callEvent();

    // final double taxModifier = getTax(shop, buyerQUser);
    double total = CalculateUtil.multiply(amount, shop.getPrice());
    final ShopPurchaseEvent e =
        new ShopPurchaseEvent(shop, buyerQUser, buyerInventory, amount, total);
    if (Util.fireCancellableEvent(e)) {
      plugin.text().of(buyer, "plugin-cancelled", e.getCancelReason()).send();
      return false; // Cancelled
    } else {
      total = e.getTotal(); // Allow addon to set it
    }
    QUser taxAccount = null;
    if (shop.getTaxAccount() != null) {
      taxAccount = shop.getTaxAccount();
    } else {
      if (this.cacheTaxAccount != null) {
        taxAccount = this.cacheTaxAccount;
      }
    }
    BigDecimal fromTax = BigDecimal.ZERO;
    final QSEconomyTransaction transaction;
    final QSEconomyTransactionBuilder builder =
        QSEconomyTransaction.builder()
            .amount(BigDecimal.valueOf(total))
            .toTax(new BigDecimal(taxEvent.getTax().interactorRate()))
            .taxer(taxAccount)
            .currency(shop.getCurrency())
            .world(shop.bukkitLocation().getWorld().getName())
            .to(buyerQUser);

    if (!shop.isUnlimited()
        || (plugin.getConfig().getBoolean("shop.pay-unlimited-shop-owners")
            && shop.isUnlimited())) {
      fromTax = new BigDecimal(taxEvent.getTax().shopRate());
      transaction = builder.from(shop.getOwner()).fromTax(fromTax).build();
    } else {
      transaction = builder.from(null).build();
    }

    if (!transaction.completable()) {
      plugin
          .text()
          .of(
              buyer,
              "the-owner-cant-afford-to-buy-from-you",
              format(
                  (total + transaction.fromTax().doubleValue()),
                  shop.bukkitLocation().getWorld(),
                  shop.getCurrency()),
              format(
                  eco.balance(
                          shop.getOwner(),
                          shop.bukkitLocation().getWorld().getName(),
                          shop.getCurrency())
                      .doubleValue(),
                  shop.bukkitLocation().getWorld(),
                  shop.getCurrency()))
          .send();
      return false;
    }

    // run our trade service stuff
    final TradeResult result = shop.buy(buyerQUser, buyerInventory, buyer.getLocation(), amount);

    if (!result.success()) {

      switch (result.failureReason()) {
        case INSUFFICIENT_FUNDS -> {
          plugin
              .text()
              .of(
                  buyer,
                  "the-owner-cant-afford-to-buy-from-you",
                  format(
                      (total + transaction.fromTax().doubleValue()),
                      shop.bukkitLocation().getWorld(),
                      shop.getCurrency()),
                  format(
                      eco.balance(
                              shop.getOwner(),
                              shop.bukkitLocation().getWorld().getName(),
                              shop.getCurrency())
                          .doubleValue(),
                      shop.bukkitLocation().getWorld(),
                      shop.getCurrency()))
              .send();
          return false;
        }
        case SHOP_NO_SPACE -> {
          plugin
              .text()
              .of(
                  buyer,
                  "shop-has-no-space",
                  Component.text(space),
                  Util.getItemStackName(shop.getItem()))
              .send();
          return false;
        }
        case SHOP_FROZEN -> {
          plugin.text().of(buyer, "shop-cannot-trade-when-freezing").send();
          return false;
        }
        case INVALID_AMOUNT -> {
          plugin.text().of(buyer, "negative-amount").send();
          return false;
        }
        case ITEM_NOT_ENOUGH -> {
          final int count = Util.countItems(buyerInventory, shop);
          plugin
              .text()
              .of(
                  buyer,
                  "you-dont-have-that-many-items",
                  Component.text(count),
                  Util.getItemStackName(shop.getItem()))
              .send();
          return false;
        }
      }

      plugin.logger().warn("Failed to processing purchase, rolling back...");
      plugin
          .text()
          .of(
              buyer,
              "shop-transaction-failed",
              result.failureReason() + " (" + result.debugMessage() + ")")
          .send();
      return false;
    }

    if (!transaction.safeCommit()) {

      if (result.transaction() != null) {

        result.transaction().rollback(true);
      }
      plugin.text().of(buyer, "economy-transaction-failed", transaction.lastError()).send();
      plugin.logger().error("EconomyTransaction Failed, last error: {}", transaction.lastError());
      plugin
          .logger()
          .error(
              "Tips: If you see any economy plugin name appears above, please don't ask QuickShop support. Contact with developer of economy plugin. QuickShop didn't process the transaction, we only receive the transaction result from your economy plugin.");
      return false;
    }

    sendSellSuccess(buyerQUser, shop, amount, total, transaction.toTax().doubleValue());
    new ShopSuccessPurchaseEvent(
            shop, buyerQUser, buyerInventory, amount, total, transaction.toTax().doubleValue())
        .callEvent();
    shop.setSignText(plugin.text().findRelativeLanguages(buyer)); // Update the signs count
    notifySold(buyerQUser, shop, amount, total, space);
    return true;
  }

  private void notifySold(
      @NotNull final QUser buyerQUser,
      @NotNull final Shop shop,
      final int amount,
      final double total,
      final int space) {

    Util.asyncThreadRun(
        () -> {
          final List<Function<String, Component>> sendList = new ArrayList<>();
          final String date = dateTimeFormatter.format(LocalDateTime.now());
          final Function<String, Component> notify =
              langCode ->
                  plugin
                      .platform()
                      .setItemStackHoverEvent(
                          plugin
                              .text()
                              .of(
                                  "player-sold-to-your-store",
                                  buyerQUser.getDisplay(),
                                  amount,
                                  Util.getItemStackName(shop.getItem()),
                                  format(total, shop),
                                  date)
                              .forLocale(langCode),
                          shop.getItem());
          sendList.add(notify);
          if (space == amount) {
            Function<String, Component> spaceWarn;
            if (shop.getShopName() == null) {
              spaceWarn =
                  langCode ->
                      plugin
                          .text()
                          .of(
                              "shop-out-of-space",
                              shop.bukkitLocation().getBlockX(),
                              shop.bukkitLocation().getBlockY(),
                              shop.bukkitLocation().getBlockZ())
                          .forLocale(langCode);
            } else {
              spaceWarn =
                  langCode ->
                      plugin
                          .text()
                          .of(
                              "shop-out-of-space-name",
                              shop.getShopName(),
                              Util.getItemStackName(shop.getItem()))
                          .forLocale(langCode);
            }
            final Function<String, Component> finalSpaceWarn = spaceWarn;
            spaceWarn =
                langCode ->
                    plugin
                        .platform()
                        .setItemStackHoverEvent(finalSpaceWarn.apply(langCode), shop.getItem());
            sendList.add(spaceWarn);
          }
          sendStockMessages(shop, sendList);
        });
  }

  @Override
  public boolean shopIsNotValid(
      @Nullable final QUser qUser, @NotNull final Info info, @NotNull final Shop shop) {

    if (plugin.getEconomyManager().provider() == null) {
      MsgUtil.sendDirectMessage(
          qUser,
          Component.text(
                  "Error: Economy system not loaded, type /quickshop main command to get details.")
              .color(NamedTextColor.RED));
      return true;
    }
    if (!Util.canBeShop(info.getLocation().getBlock())) {
      plugin.text().of(qUser, "chest-was-removed").send();
      return true;
    }
    if (info.hasChanged(shop)) {
      plugin.text().of(qUser, "shop-has-changed").send();
      return true;
    }
    return false;
  }

  @Override
  public void actionCreate(
      @NotNull final Player p, final Info info, @NotNull final String message) {

    final QUser createQUser = QUserImpl.createFullFilled(p);
    Util.ensureThread(false);
    if (plugin.getEconomyManager().provider() == null) {
      MsgUtil.sendDirectMessage(
          p,
          Component.text(
                  "Error: Economy system not loaded, type /quickshop main command to get details.")
              .color(NamedTextColor.RED));
      return;
    }

    BigDecimal price = null;
    try {
      price = Util.parse(message);
    } catch (final Exception ignore) {
    }

    if (price == null) {
      // No number input
      Log.debug("actionCreate had issue with price parameter.");
      plugin.text().of(p, "not-a-number", message).send();
      return;
    }

    if (!ShopUtil.isValidPrice(price)) {
      plugin.text().of(createQUser, "digits-reach-the-limit", Component.text(32)).send();
      return;
    }

    // Price per item
    final double priceDouble = price.doubleValue();

    try {
      if (Double.isInfinite(priceDouble)) {
        plugin.text().of(p, "exceeded-maximum", message).send();
        return;
      }
      final String strFormat = STANDARD_FORMATTER.format(Math.abs(priceDouble)).replace(",", ".");
      final String[] processedDouble = strFormat.split("\\.");
      if (processedDouble.length > 1) {
        if (processedDouble[1].length() > maximumDigitsLimit && maximumDigitsLimit != -1) {
          plugin.text().of(p, "digits-reach-the-limit", Component.text(maximumDigitsLimit)).send();
          return;
        }
      }
    } catch (final NumberFormatException ex) {
      Log.debug(ex.getMessage());
      plugin.text().of(p, "not-a-number", message).send();
      return;
    }

    QuickShop.folia()
        .getScheduler()
        .runAtLocation(
            info.getLocation(),
            task -> {
              final BlockState state = info.getLocation().getBlock().getState(false);
              if (state instanceof final InventoryHolder holder) {
                // Create the basic shop
                final String symbolLink;
                final InventoryWrapperManager manager = plugin.getInventoryWrapperManager();
                if (manager
                    instanceof final BukkitInventoryWrapperManager bukkitInventoryWrapperManager) {
                  symbolLink = bukkitInventoryWrapperManager.mklink(info.getLocation());
                } else {
                  symbolLink = manager.mklink(new BukkitInventoryWrapper((holder).getInventory()));
                }
                final ContainerShop shop =
                    new ContainerShop(
                        plugin,
                        -1,
                        info.getLocation(),
                        priceDouble,
                        info.getItem(),
                        createQUser,
                        false,
                        SELLING_TYPE,
                        ACTIVE_STATE,
                        new ConcurrentHashMap<>(),
                        null,
                        !plugin.getConfig().getBoolean("shop.display-default", true),
                        null,
                        plugin.getJavaPlugin().getName(),
                        symbolLink,
                        null,
                        Collections.emptyMap(),
                        new QSBenefitProvider(),
                        new SimpleShopInventoryCountCache());
                createShop(shop, info.getSignBlock(), info.isBypassed());
              } else {
                plugin.text().of(p, "invalid-container").send();
              }
            });
  }

  @Override
  public boolean actionSelling(
      @NotNull final Player seller,
      @NotNull final InventoryWrapper sellerInventory,
      @NotNull final EconomyProvider eco,
      @NotNull final Info info,
      @NotNull final Shop shop,
      final int amount) {

    Util.ensureThread(false);
    final QUser sellerQUser = QUserImpl.createFullFilled(seller);

    if (!plugin.perm().hasPermission(seller, "quickshop.other.use")
        && !shop.playerAuthorize(seller.getUniqueId(), BuiltInShopPermission.PURCHASE)) {
      plugin.text().of("no-permission").send();
      return false;
    }

    if (shop.getOwner().getUniqueId() != null
        && shop.getOwner().getUniqueId().equals(seller.getUniqueId())
        && !plugin.perm().hasPermission(seller, "quickshop.self-trade")) {
      plugin.text().of(seller, "shop-owner-self-trade-denied").send();
      return false;
    }

    if (shopIsNotValid(sellerQUser, info, shop)) {
      return false;
    }

    int stock = shop.getRemainingStock();
    if (stock == -1) {
      stock = Integer.MAX_VALUE;
    }

    /*if(shop.isStackingShop()) {
      stock = stock * shop.getItem().getAmount();
    }*/

    final int playerSpace = Util.countSpace(sellerInventory, shop);

    final TaxRates taxRates = taxManager.provider().calculateTax(shop, sellerQUser);

    final ShopEnhancedTaxEvent taxEvent = new ShopEnhancedTaxEvent(shop, taxRates, sellerQUser);
    taxEvent.callEvent();
    double total = CalculateUtil.multiply(amount, shop.getPrice());

    final ShopPurchaseEvent e =
        new ShopPurchaseEvent(shop, sellerQUser, sellerInventory, amount, total);
    if (Util.fireCancellableEvent(e)) {
      plugin.text().of(seller, "plugin-cancelled", e.getCancelReason()).send();
      return false; // Cancelled
    } else {
      total = e.getTotal(); // Allow addon to set it
    }
    // Money handling
    // SELLING Player -> Shop Owner
    final QSEconomyTransaction transaction;
    QUser taxAccount = null;
    if (shop.getTaxAccount() != null) {
      taxAccount = shop.getTaxAccount();
    } else {
      if (this.cacheTaxAccount != null) {
        taxAccount = this.cacheTaxAccount;
      }
    }
    final BigDecimal fromTax = new BigDecimal(taxEvent.getTax().interactorRate());
    final QSEconomyTransactionBuilder builder =
        QSEconomyTransaction.builder()
            .from(sellerQUser)
            .amount(BigDecimal.valueOf(total))
            .fromTax(fromTax)
            .taxer(taxAccount)
            .benefitManager(shop.getShopBenefit())
            .world(shop.bukkitLocation().getWorld().getName())
            .currency(shop.getCurrency());

    if (!shop.isUnlimited()
        || (plugin.getConfig().getBoolean("shop.pay-unlimited-shop-owners")
            && shop.isUnlimited())) {
      transaction =
          builder.to(shop.getOwner()).toTax(new BigDecimal(taxEvent.getTax().shopRate())).build();
    } else {
      transaction = builder.to(null).build();
    }

    if (!transaction.completable()) {
      plugin
          .text()
          .of(
              seller,
              "you-cant-afford-to-buy",
              format(
                  (total + transaction.fromTax().doubleValue()),
                  shop.bukkitLocation().getWorld(),
                  shop.getCurrency()),
              format(
                  eco.balance(
                          sellerQUser,
                          shop.bukkitLocation().getWorld().getName(),
                          shop.getCurrency())
                      .doubleValue(),
                  shop.bukkitLocation().getWorld(),
                  shop.getCurrency()))
          .send();
      return false;
    }

    final TradeResult result =
        shop.sell(sellerQUser, sellerInventory, seller.getLocation(), amount);
    if (!result.success()) {

      switch (result.failureReason()) {
        case INSUFFICIENT_FUNDS -> {
          plugin
              .text()
              .of(
                  seller,
                  "you-cant-afford-to-buy",
                  format(
                      (total + transaction.fromTax().doubleValue()),
                      shop.bukkitLocation().getWorld(),
                      shop.getCurrency()),
                  format(
                      eco.balance(
                              sellerQUser,
                              shop.bukkitLocation().getWorld().getName(),
                              shop.getCurrency())
                          .doubleValue(),
                      shop.bukkitLocation().getWorld(),
                      shop.getCurrency()))
              .send();
          return false;
        }
        case SHOP_FROZEN -> {
          plugin.text().of(seller, "shop-cannot-trade-when-freezing").send();
          return false;
        }
        case INVALID_AMOUNT -> {
          plugin.text().of(seller, "negative-amount").send();
          return false;
        }
        case STOCK_TOO_LOW -> {
          plugin
              .text()
              .of(
                  seller,
                  "shop-stock-too-low",
                  Component.text(stock),
                  Util.getItemStackName(shop.getItem()))
              .send();
          return false;
        }
        case INVENTORY_FULL -> {
          plugin.text().of(seller, "inventory-space-full", amount, playerSpace).send();
          return false;
        }
      }

      plugin.logger().warn("Failed to processing purchase, rolling back...");
      plugin
          .text()
          .of(
              seller,
              "shop-transaction-failed",
              result.failureReason() + " (" + result.debugMessage() + ")")
          .send();
      return false;
    }

    if (!transaction.safeCommit()) {

      if (result.transaction() != null) {

        result.transaction().rollback(true);
      }
      plugin.text().of(seller, "economy-transaction-failed", transaction.lastError()).send();
      plugin.logger().error("EconomyTransaction Failed, last error: {}", transaction.lastError());
      return false;
    }

    sendPurchaseSuccess(sellerQUser, shop, amount, total, transaction.fromTax().doubleValue());
    new ShopSuccessPurchaseEvent(
            shop, sellerQUser, sellerInventory, amount, total, transaction.toTax().doubleValue())
        .callEvent();
    notifyBought(sellerQUser, shop, amount, stock, transaction);
    return true;
  }

  /**
   * Removes all shops from memory and the world. Does not delete them from the database. Call this
   * on plugin disable ONLY.
   */
  @Override
  public void clear() {

    Util.ensureThread(false);
    plugin.logger().info("Unloading loaded shops...");
    getLoadedShops().forEach(this::unloadShop);
    plugin
        .logger()
        .info("Saving shops, please allow up to 30 seconds for flush changes into database...");
    final CompletableFuture<?> saveTask =
        CompletableFuture.allOf(
            plugin.getShopManager().getAllShops().stream()
                .filter(Shop::isDirty)
                .map(Shop::update)
                .toArray(CompletableFuture[]::new));
    try {
      if (plugin.getConfig().getBoolean("database.unlimited-save-wait", false)) {
        saveTask.get();
      } else {
        saveTask.get(30, TimeUnit.SECONDS);
      }
    } catch (final ExecutionException | TimeoutException e) {
      plugin.logger().warn("Shops saving interrupted, some unsaved data may lost.", e);
    } catch (final InterruptedException e) {
      Thread.currentThread().interrupt();
    }
    this.interactiveManager.reset();
    this.shops.clear();
    shopCache.invalidateAll(null);
    this.allShops.clear();
  }

  /**
   * Create a shop use Shop and Info object.
   *
   * @param shop The shop object
   * @param signBlock The sign block
   * @param bypassProtectionCheck Should bypass protection check
   * @throws IllegalStateException If the shop owner offline
   */
  @Override
  public void createShop(
      @NotNull final Shop shop,
      @Nullable final Block signBlock,
      final boolean bypassProtectionCheck)
      throws IllegalStateException {

    Util.ensureThread(false);
    final Player p = shop.getOwner().getBukkitPlayer().orElse(null);

    // Player offline check
    if (p == null || !p.isOnline()) {
      throw new IllegalStateException("The owner creating the shop is offline or not exist");
    }

    if (plugin.getEconomyManager().provider() == null) {
      MsgUtil.sendDirectMessage(
          p,
          Component.text(
                  "Error: Economy system not loaded, type /quickshop main command to get details.")
              .color(NamedTextColor.RED));
      return;
    }

    // Check if player has reached the max shop limit
    if (isReachedLimit(shop.getOwner(), true)) {
      return;
    }
    // Check if target block is allowed shop-block
    if (!Util.canBeShop(shop.bukkitLocation().getBlock())) {
      plugin.text().of(p, "chest-was-removed").send();
      return;
    }
    // Check if item has been blacklisted
    if (plugin.getShopItemBlackList().isBlacklisted(shop.getItem())
        && !plugin
            .perm()
            .hasPermission(
                p,
                "quickshop.bypass." + shop.getItem().getType().name().toLowerCase(Locale.ROOT))) {
      plugin.text().of(p, "blacklisted-item").send();
      return;
    }
    // Check if server/player allowed to create stacking shop
    if (plugin.isAllowStack() && !plugin.perm().hasPermission(p, "quickshop.create.stacks")) {
      Log.debug(
          "Player "
              + p.getName()
              + " no permission to create stacks shop, forcing creating single item shop");
      shop.getItem().setAmount(1);
    }

    // Checking the shop can be created
    Log.debug("Calling for protection check...");

    // Protection check
    if (!bypassProtectionCheck) {
      final Result result = plugin.getPermissionChecker().canBuild(p, shop.bukkitLocation());
      if (!result.isSuccess()) {
        plugin.text().of(p, "3rd-plugin-build-check-failed", result.getMessage()).send();
        if (plugin.perm().hasPermission(p, "quickshop.alerts")) {
          plugin
              .text()
              .of(
                  p,
                  "3rd-plugin-build-check-failed-admin",
                  result.getMessage(),
                  result.getListener())
              .send();
        }
        Log.debug(
            "Failed to create shop because protection check failed, found:" + result.getMessage());
        return;
      }
    }

    // Check if the shop is already created
    if (plugin.getShopManager().getShop(shop.bukkitLocation()) != null) {
      plugin.text().of(p, "shop-already-owned").send();
      return;
    }

    // Check if player and server allow double chest shop
    if (Util.isDoubleChest(shop.bukkitLocation().getBlock().getBlockData())
        && !plugin.perm().hasPermission(p, "quickshop.create.double")) {
      plugin.text().of(p, "no-double-chests").send();
      return;
    }

    // Sign check
    if (autoSign) {
      if (signBlock == null) {
        if (!allowNoSpaceForSign) {
          plugin.text().of(p, "failed-to-put-sign").send();
          return;
        }
      } else {
        final Material signType = signBlock.getType();
        if (signType != Material.WATER && !signType.isAir() && !allowNoSpaceForSign) {
          plugin.text().of(p, "failed-to-put-sign").send();
          return;
        }
      }
    }

    // Price limit checking
    final PriceLimiterCheckResult priceCheckResult =
        this.priceLimiter.check(
            p, shop.getItem(), plugin.getCurrency(), shop.getPrice(), shop.shopType());
    final String currency =
        (shop.getCurrency() == null)
            ? ((plugin.getCurrency() == null) ? "" : plugin.getCurrency())
            : shop.getCurrency();
    final World world = shop.bukkitLocation().getWorld();
    final EconomyProvider econ = plugin.getEconomyManager().provider();

    final double min = priceCheckResult.getMin();
    final double max = priceCheckResult.getMax();
    final String minFormatted =
        econ != null
            ? econ.format(BigDecimal.valueOf(min), world.getName(), currency)
            : String.valueOf(min);
    final String maxFormatted =
        econ != null
            ? econ.format(BigDecimal.valueOf(max), world.getName(), currency)
            : String.valueOf(max);

    switch (priceCheckResult.getStatus()) {
      case REACHED_PRICE_MIN_LIMIT -> plugin.text().of(p, "price-too-cheap", minFormatted).send();
      case REACHED_PRICE_MAX_LIMIT -> plugin.text().of(p, "price-too-high", maxFormatted).send();
      case PRICE_RESTRICTED -> {
        if (min > 0 && max >= 0) {
          plugin
              .text()
              .of(
                  p,
                  "restricted-prices",
                  Util.getItemStackName(shop.getItem()),
                  minFormatted,
                  maxFormatted)
              .send();
        } else if (min > 0) {
          plugin
              .text()
              .of(p, "restricted-price-min", Util.getItemStackName(shop.getItem()), minFormatted)
              .send();
        } else {
          plugin
              .text()
              .of(p, "restricted-price-max", Util.getItemStackName(shop.getItem()), maxFormatted)
              .send();
        }
      }
      case NOT_VALID -> plugin.text().of(p, "not-a-number", shop.getPrice()).send();
      case NOT_A_WHOLE_NUMBER -> plugin.text().of(p, "not-a-integer", shop.getPrice()).send();
      case PASS -> {

        // Calling ShopCreateEvent
        ShopCreateEvent event =
            new ShopCreateEvent(
                Phase.PRE_CANCELLABLE, shop, shop.getOwner(), shop.bukkitLocation());

        if (event.callCancellableEvent()) {

          plugin.text().of(p, "plugin-cancelled", event.getCancelReason()).send();
          return;
        }
        // Handle create cost
        // This must be called after the event has been called.
        // Else, if the event is cancelled, they won't get their
        // money back.
        double createCost = shopCreateCost;
        if (plugin.perm().hasPermission(p, "quickshop.bypasscreatefee")) {
          createCost = 0;
        }
        if (createCost > 0) {
          final QSEconomyTransaction economyTransaction =
              QSEconomyTransaction.builder()
                  .taxer(cacheTaxAccount)
                  .from(QUserImpl.createFullFilled(p))
                  .to(null)
                  .amount(BigDecimal.valueOf(createCost))
                  .currency(plugin.getCurrency())
                  .world(shop.bukkitLocation().getWorld().getName())
                  .build();
          if (!economyTransaction.completable()) {
            plugin.text().of(p, "you-cant-afford-a-new-shop", format(createCost, shop)).send();
            return;
          }
          if (!economyTransaction.safeCommit()) {
            plugin
                .text()
                .of(p, "economy-transaction-failed", economyTransaction.lastError())
                .send();
            plugin
                .logger()
                .error("EconomyTransaction Failed, last error:{} ", economyTransaction.lastError());
            plugin
                .logger()
                .error(
                    "Tips: If you see any economy plugin name appears above, please don't ask QuickShop support. Contact with developer of economy plugin. QuickShop didn't process the transaction, we only receive the transaction result from your economy plugin.");
            return;
          }
        }

        // The shop about successfully created
        if (!useShopLock) {
          plugin.text().of(p, "shops-arent-locked").send();
        }

        // Shop info sign check
        if (signBlock != null && autoSign) {
          if (signBlock.getType().isAir() || signBlock.getType() == Material.WATER) {
            final BlockState signState =
                this.makeShopSign(shop.bukkitLocation().getBlock(), signBlock, null);
            if (signState instanceof final Sign puttedSign) {
              try {

                shop.claimShopSign(puttedSign);
              } catch (final Throwable ignored) {
              }
            }
          }
        }
        addShopToLookupTable(shop);
        registerShop(shop, true);
        loadShop(shop);

        // set PDC on shop block
        final Block block = shop.getShopBlock();
        if (block.getState(false) instanceof final TileState tileState) {
          if (shop.getOwner().getUniqueId() != null) {

            tileState
                .getPersistentDataContainer()
                .set(
                    CHEST_SHOP_OWNER,
                    PersistentDataType.STRING,
                    shop.getOwner().getUniqueId().toString());
          }
          tileState
              .getPersistentDataContainer()
              .set(CHEST_SHOP, PersistentDataType.LONG, shop.getShopId());

          tileState.update(true);
        }

        shop.setSignText(plugin.getTextManager().findRelativeLanguages(p));

        event = event.clone(Phase.MAIN);
        event.callEvent();
      }
    }
  }

  /**
   * Checks other plugins to make sure they can use the chest they're making a shop.
   *
   * @param p The player to check
   * @param message Should a message be sent to the player if the limit is reached
   * @return True if they're allowed to place a shop there.
   */
  @Override
  public boolean isReachedLimit(@NotNull final QUser p, final boolean message) {

    Util.ensureThread(false);
    if (plugin.getRankLimiter().isLimit()) {
      int owned = 0;
      if (useOldCanBuildAlgorithm) {
        owned = getAllShops(p).size();
      } else {
        for (final Shop shop : getAllShops(p)) {
          if (!shop.isUnlimited()) {
            owned++;
          }
        }
      }
      final int max = plugin.getRankLimiter().getShopLimit(p);
      final boolean limitReached = owned >= max;
      Log.debug("CanBuildShop check for " + p.getDisplay() + " owned: " + owned + "; max: " + max);

      if (limitReached && message) {

        final Optional<Player> playerOptional = p.getBukkitPlayer();
        if (playerOptional.isPresent()) {

          plugin.text().of(p, "reached-maximum-can-create", owned, max).send();
        }
      }

      return limitReached;
    }
    return false;
  }

  /** Change the owner to unlimited shop owner. It defined in configuration. */
  @Override
  public void migrateOwnerToUnlimitedShopOwner(@NotNull final Shop shop) {

    shop.setOwner(this.cacheUnlimitedShopAccount);
    shop.setSignText(plugin.text().findRelativeLanguages(shop.getOwner(), false));
  }

  @Override
  public void handleChat(@NotNull final Player p, @NotNull final String msg) {

    final QUser qUser = QUserImpl.createFullFilled(p);
    if (!plugin.getShopManager().getInteractiveManager().containsKey(p.getUniqueId())) {
      return;
    }
    String message = ChatColor.stripColor(msg);
    final QSHandleChatEvent qsHandleChatEvent = new QSHandleChatEvent(qUser, message);
    qsHandleChatEvent.callEvent();
    message = qsHandleChatEvent.getMessage();
    // Use from the main thread, because Bukkit hates life
    final String finalMessage = message;

    Util.regionThread(
        p.getLocation(),
        () -> {
          // They wanted to do something.
          final Info info = getInteractiveManager().remove(p.getUniqueId());
          if (info == null) {
            return; // multithreaded means this can happen
          }
          if (info.getLocation().getWorld() != p.getLocation().getWorld()
              || info.getLocation().distanceSquared(p.getLocation()) > 25) {
            plugin.text().of(p, "not-looking-at-shop").send();
            return;
          }
          if (info.getAction().isCreating()) {
            actionCreate(p, info, finalMessage);
          }
          if (info.getAction().isTrading()) {
            actionTrade(p, info, finalMessage);
          }
        });
  }

  private void refundShop(final Shop shop) {

    final World world = shop.bukkitLocation().getWorld();
    final QUser owner = shop.getOwner();

    final Optional<Player> player = owner.getBukkitPlayer();
    final boolean refundOverride =
        player.isPresent() && player.get().hasPermission("quickshop.bypasscreatefee");

    if (plugin.getConfig().getBoolean("shop.refund") && !refundOverride) {
      double cost = plugin.getConfig().getDouble("shop.cost");
      final QSEconomyTransaction transaction;
      if (plugin.getConfig().getBoolean("shop.refund-from-tax-account", false)
          && shop.getTaxAccountActual() != null) {
        cost =
            Math.min(
                cost,
                plugin
                    .getEconomyManager()
                    .provider()
                    .balance(shop.getTaxAccountActual(), world.getName(), plugin.getCurrency())
                    .doubleValue());
        transaction =
            QSEconomyTransaction.builder()
                .amount(BigDecimal.valueOf(cost))
                .currency(plugin.getCurrency())
                .world(world.getName())
                .from(shop.getTaxAccountActual())
                .to(owner)
                .build();
      } else {
        transaction =
            QSEconomyTransaction.builder()
                .amount(BigDecimal.valueOf(cost))
                .currency(plugin.getCurrency())
                .world(world.getName())
                .to(owner)
                .build();
      }
      if (!transaction.safeCommit()) {
        plugin.logger().warn("Shop deletion refund failed. Reason: {}", transaction.lastError());
      }
    }
  }

  /**
   * Send a purchaseSuccess message for a player.
   *
   * @param purchaser Target player
   * @param shop Target shop
   * @param amount Trading item amounts.
   */
  @Override
  public void sendPurchaseSuccess(
      @NotNull final QUser purchaser,
      @NotNull final Shop shop,
      final int amount,
      final double total,
      final double tax) {

    final ChatSheetPrinter chatSheetPrinter = new ChatSheetPrinter(purchaser);
    chatSheetPrinter.printHeader();
    chatSheetPrinter.printLine(plugin.text().of(purchaser, "menu.successful-purchase").forLocale());
    if (showTax) {
      chatSheetPrinter.printLine(
          plugin
              .text()
              .of(
                  purchaser,
                  "menu.item-name-and-price-tax",
                  Component.text(amount * shop.getItem().getAmount()),
                  Util.getItemStackName(shop.getItem()),
                  format(total, shop),
                  format(tax, shop))
              .forLocale());
    } else {
      chatSheetPrinter.printLine(
          plugin
              .text()
              .of(
                  purchaser,
                  "menu.item-name-and-price",
                  Component.text(amount * shop.getItem().getAmount()),
                  Util.getItemStackName(shop.getItem()),
                  format(total, shop))
              .forLocale());
    }
    MsgUtil.printEnchantment(shop, chatSheetPrinter);
    chatSheetPrinter.printFooter();
  }

  /**
   * Send a sellSuccess message for a player.
   *
   * @param seller Target player
   * @param shop Target shop
   * @param amount Trading item amounts.
   */
  @Override
  public void sendSellSuccess(
      @NotNull final QUser seller,
      @NotNull final Shop shop,
      final int amount,
      final double total,
      final double tax) {

    final ChatSheetPrinter chatSheetPrinter = new ChatSheetPrinter(seller);
    chatSheetPrinter.printHeader();
    chatSheetPrinter.printLine(plugin.text().of(seller, "menu.successfully-sold").forLocale());
    chatSheetPrinter.printLine(
        plugin
            .text()
            .of(
                seller,
                "menu.item-name-and-price",
                amount,
                Util.getItemStackName(shop.getItem()),
                format(total, shop))
            .forLocale());
    if (showTax) {
      if (tax != 0) {
        if (!seller.equals(shop.getOwner())) {
          chatSheetPrinter.printLine(
              plugin.text().of(seller, "menu.sell-tax", format(tax, shop)).forLocale());
        } else {
          chatSheetPrinter.printLine(plugin.text().of(seller, "menu.sell-tax-self").forLocale());
        }
      }
    }
    MsgUtil.printEnchantment(shop, chatSheetPrinter);
    chatSheetPrinter.printFooter();
  }

  /**
   * Send a shop infomation to a player.
   *
   * @param p Target player
   * @param shop The shop
   */
  @SuppressWarnings("removal")
  @Override
  public void sendShopInfo(@NotNull final Player p, @NotNull final Shop shop) {

    try {
      if (!shop.playerAuthorize(p.getUniqueId(), BuiltInShopPermission.SHOW_INFORMATION)
          && !plugin.perm().hasPermission(p, "quickshop.other.use")) {
        return;
      }
      if (Util.fireCancellableEvent(new ShopInfoPanelEvent(shop, p.getUniqueId()))) {
        Log.debug("ShopInfoPanelEvent cancelled by some plugin");
        return;
      }
      final Location shopLoc = shop.bukkitLocation();
      final String infoKey =
          p.getUniqueId()
              + "|"
              + shopLoc.getWorld().getName()
              + ":"
              + shopLoc.getBlockX()
              + ","
              + shopLoc.getBlockY()
              + ","
              + shopLoc.getBlockZ();
      final boolean throttled = infoRateLimit.contains(infoKey);
      // Always (re)add so every click slides the expiry forward: a player spam-clicking the
      // same shop is throttled indefinitely and sees the info panel exactly once until they
      // stop clicking for longer than the configured cooldown.
      infoRateLimit.add(infoKey);
      if (throttled) {
        Log.debug("Shop info panel skipped: same shop clicked too fast by " + p.getName());
        return;
      }
      final ProxiedLocale locale = plugin.text().findRelativeLanguages(p);
      // Potentially faster with an array?
      final ItemStack items = shop.getItem();
      final ChatSheetPrinter chatSheetPrinter = new ChatSheetPrinter(p);
      chatSheetPrinter.printHeader();
      chatSheetPrinter.printLine(plugin.text().of(p, "menu.shop-information").forLocale());
      chatSheetPrinter.printLine(
          plugin.text().of(p, "menu.owner", shop.ownerName(locale)).forLocale());
      // Enabled
      if (shop.playerAuthorize(p.getUniqueId(), BuiltInShopPermission.PREVIEW_SHOP)
          || plugin.perm().hasPermission(p, "quickshop.other.preview")) {
        ItemStack previewItemStack = shop.getItem().clone();
        final ItemPreviewComponentPrePopulateEvent previewComponentPrePopulateEvent =
            new ItemPreviewComponentPrePopulateEvent(previewItemStack, p);
        previewComponentPrePopulateEvent.callEvent();
        previewItemStack = previewComponentPrePopulateEvent.getItemStack();
        Component previewComponent =
            plugin
                .text()
                .of(p, "menu.preview", Component.text(previewItemStack.getAmount()))
                .forLocale()
                .clickEvent(
                    ClickEvent.runCommand(
                        MsgUtil.fillArgs(
                            "/{0} {1} {2}",
                            plugin.getMainCommand(),
                            plugin.getCommandPrefix("silentpreview"),
                            shop.getRuntimeRandomUniqueId().toString())));
        previewComponent =
            plugin.platform().setItemStackHoverEvent(previewComponent, shop.getItem());
        final ItemPreviewComponentPopulateEvent itemPreviewComponentPopulateEvent =
            new ItemPreviewComponentPopulateEvent(previewComponent, p);
        itemPreviewComponentPopulateEvent.callEvent();
        previewComponent = itemPreviewComponentPopulateEvent.getComponent();
        chatSheetPrinter.printLine(
            plugin
                .text()
                .of(p, "menu.item", Util.getItemStackName(shop.getItem()))
                .forLocale()
                .append(Component.text("   "))
                .append(previewComponent));
      } else {
        final ItemStack previewItemStack = shop.getItem().clone();
        final ItemPreviewComponentPrePopulateEvent previewComponentPrePopulateEvent =
            new ItemPreviewComponentPrePopulateEvent(previewItemStack, p);
        previewComponentPrePopulateEvent.callEvent();
        chatSheetPrinter.printLine(
            plugin
                .text()
                .of(
                    p,
                    "menu.item",
                    plugin
                        .platform()
                        .setItemStackHoverEvent(
                            Util.getItemStackName(previewComponentPrePopulateEvent.getItemStack()),
                            previewComponentPrePopulateEvent.getItemStack()))
                .forLocale());
      }

      if (Util.isTool(items.getType())
          && plugin.getConfig().getBoolean("shop.info-panel.show-durability")) {
        chatSheetPrinter.printLine(
            plugin
                .text()
                .of(
                    p,
                    "menu.damage-percent-remaining",
                    Component.text(Util.getToolPercentage(items)))
                .forLocale());
      }
      if (shop.isSelling()) {
        if (shop.getRemainingStock() == -1) {
          chatSheetPrinter.printLine(
              plugin
                  .text()
                  .of(p, "menu.stock", plugin.text().of(p, "signs.unlimited").forLocale())
                  .forLocale());
        } else {
          chatSheetPrinter.printLine(
              plugin
                  .text()
                  .of(p, "menu.stock", Component.text(shop.getRemainingStock()))
                  .forLocale());
        }
      } else {
        if (shop.getRemainingSpace() == -1) {
          chatSheetPrinter.printLine(
              plugin
                  .text()
                  .of(p, "menu.space", plugin.text().of(p, "signs.unlimited").forLocale())
                  .forLocale());
        } else {
          chatSheetPrinter.printLine(
              plugin
                  .text()
                  .of(p, "menu.space", Component.text(shop.getRemainingSpace()))
                  .forLocale());
        }
      }
      if (shop.getItem().getAmount() == 1) {
        chatSheetPrinter.printLine(
            plugin
                .text()
                .of(
                    p,
                    "menu.price-per",
                    Util.getItemStackName(shop.getItem()),
                    format(shop.getPrice(), shop))
                .forLocale());
      } else {
        chatSheetPrinter.printLine(
            plugin
                .text()
                .of(
                    p,
                    "menu.price-per-stack",
                    Util.getItemStackName(shop.getItem()),
                    format(shop.getPrice(), shop),
                    shop.getItem().getAmount())
                .forLocale());
      }
      if (shop.isBuying()) {
        chatSheetPrinter.printLine(plugin.text().of(p, "menu.this-shop-is-buying").forLocale());
      } else {
        chatSheetPrinter.printLine(plugin.text().of(p, "menu.this-shop-is-selling").forLocale());
      }

      final boolean respectItemFlag = plugin.getConfig().getBoolean("respect-item-flag");

      boolean shouldDisplayEnchantments =
          plugin.getConfig().getBoolean("shop.info-panel.show-enchantments");
      boolean shouldDisplayPotionEffects =
          plugin.getConfig().getBoolean("shop.info-panel.show-effects");

      if (respectItemFlag && items.hasItemMeta()) {

        final ItemMeta shopItemMeta = shop.getItem().getItemMeta();
        shouldDisplayEnchantments = !shopItemMeta.hasItemFlag(ItemFlag.HIDE_ENCHANTS);

        ItemFlag hidePotionEffect;
        try {
          hidePotionEffect = ItemFlag.valueOf("HIDE_ADDITIONAL_TOOLTIP");
        } catch (final Exception e) {
          hidePotionEffect =
              ItemFlag.valueOf("HIDE_POTION_EFFECTS"); // Remove this when we dropped 1.20.x support
        }
        shouldDisplayPotionEffects = !shopItemMeta.hasItemFlag(hidePotionEffect);
      }

      if (shouldDisplayEnchantments) {
        MsgUtil.printEnchantment(shop, chatSheetPrinter);
      }
      if (shouldDisplayPotionEffects) {
        if (plugin.getGameVersion().isNewPotionAPI()) {
          if (items.hasItemMeta() && (items.getItemMeta() instanceof final PotionMeta potionMeta)) {
            final List<PotionEffect> effects = new ArrayList<>();
            if (potionMeta.getBasePotionType() != null) {
              effects.addAll(potionMeta.getBasePotionType().getPotionEffects());
            }
            if (potionMeta.hasCustomEffects()) {
              effects.addAll(potionMeta.getCustomEffects());
            }
            for (final PotionEffect potionEffect : effects) {
              final int level = potionEffect.getAmplifier() + 1;
              Component translation;
              try {
                translation = plugin.platform().getTranslation(potionEffect.getType());
              } catch (final Throwable th) {
                translation =
                    MsgUtil.setHandleFailedHover(
                        p, Component.text(potionEffect.getType().getName()));
                plugin
                    .logger()
                    .warn(
                        "Failed to handle translation for PotionEffect {}",
                        potionEffect.getType().getKey(),
                        th);
              }
              chatSheetPrinter.printLine(
                  Component.empty()
                      .color(NamedTextColor.YELLOW)
                      .append(translation)
                      .append(
                          Component.text(
                              " " + (level <= 10 ? RomanNumber.toRoman(level) : level))));
            }
          }
        } else {
          if (items.getItemMeta() instanceof final PotionMeta potionMeta) {
            final PotionData potionData = potionMeta.getBasePotionData();
            final PotionEffectType potionEffectType = potionData.getType().getEffectType();
            if (potionEffectType != null) {
              Component translation;
              try {
                translation = plugin.platform().getTranslation(potionEffectType);
              } catch (final Throwable th) {
                translation =
                    MsgUtil.setHandleFailedHover(p, Component.text(potionEffectType.getName()));
                plugin
                    .logger()
                    .warn(
                        "Failed to handle translation for PotionEffect {}",
                        potionEffectType.getKey(),
                        th);
              }
              chatSheetPrinter.printLine(plugin.text().of(p, "menu.effects").forLocale());
              // Because the bukkit API limit, we can't get the actual effect level
              chatSheetPrinter.printLine(
                  Component.empty().color(NamedTextColor.YELLOW).append(translation));
            }
            if (potionMeta.hasCustomEffects()) {
              for (final PotionEffect potionEffect : potionMeta.getCustomEffects()) {
                final int level = potionEffect.getAmplifier();
                Component translation;
                try {
                  translation = plugin.platform().getTranslation(potionEffect.getType());
                } catch (final Throwable th) {
                  translation =
                      MsgUtil.setHandleFailedHover(
                          p, Component.text(potionEffect.getType().getName()));
                  plugin
                      .logger()
                      .warn(
                          "Failed to handle translation for PotionEffect {}",
                          potionEffect.getType().getKey(),
                          th);
                }
                chatSheetPrinter.printLine(
                    Component.empty()
                        .color(NamedTextColor.YELLOW)
                        .append(translation)
                        .append(
                            Component.text(
                                " " + (level <= 10 ? RomanNumber.toRoman(level) : level))));
              }
            }
          }
        }
      }
      chatSheetPrinter.printFooter();
    } catch (final Exception e) {
      plugin.text().of(p, "shop-information-not-shown-due-an-internal-error").send();
      plugin.logger().warn("Unable to show shop information panel to player {}", p.getName(), e);
    }
  }

  private void notifyBought(
      @NotNull final QUser seller,
      @NotNull final Shop shop,
      final int amount,
      final int stock,
      @NotNull final QSEconomyTransaction transaction) {

    Util.asyncThreadRun(
        () -> {
          final List<Function<String, Component>> sendList = new ArrayList<>();
          final String date = dateTimeFormatter.format(LocalDateTime.now());
          Function<String, Component> notify;
          final double ownerPayment = transaction.ownerPayment().doubleValue();
          final double tax = transaction.toTax().doubleValue();
          if (showTax) {
            notify =
                langCode ->
                    plugin
                        .text()
                        .of(
                            "player-bought-from-your-store-tax",
                            seller,
                            amount * shop.getItem().getAmount(),
                            Util.getItemStackName(shop.getItem()),
                            this.formatter.format(ownerPayment, shop),
                            this.formatter.format(tax, shop),
                            date)
                        .forLocale(langCode);
          } else {
            notify =
                langCode ->
                    plugin
                        .text()
                        .of(
                            "player-bought-from-your-store",
                            seller,
                            amount * shop.getItem().getAmount(),
                            Util.getItemStackName(shop.getItem()),
                            this.formatter.format(ownerPayment, shop),
                            date)
                        .forLocale(langCode);
          }
          final Function<String, Component> finalNotify = notify;
          notify =
              langCode ->
                  plugin
                      .platform()
                      .setItemStackHoverEvent(finalNotify.apply(langCode), shop.getItem());
          sendList.add(notify);
          // Transfers the item from A to B
          if (stock == amount) {
            Function<String, Component> stockWarn;
            if (shop.getShopName() == null) {
              stockWarn =
                  langCode ->
                      plugin
                          .text()
                          .of(
                              "shop-out-of-stock",
                              shop.bukkitLocation().getBlockX(),
                              shop.bukkitLocation().getBlockY(),
                              shop.bukkitLocation().getBlockZ(),
                              Util.getItemStackName(shop.getItem()))
                          .forLocale(langCode);
            } else {
              stockWarn =
                  langCode ->
                      plugin
                          .text()
                          .of(
                              "shop-out-of-stock-name",
                              shop.getShopName(),
                              Util.getItemStackName(shop.getItem()))
                          .forLocale(langCode);
            }
            final Function<String, Component> finalStockWarn = stockWarn;
            stockWarn =
                langCode ->
                    plugin
                        .platform()
                        .setItemStackHoverEvent(finalStockWarn.apply(langCode), shop.getItem());
            sendList.add(stockWarn);
          }
          sendStockMessages(shop, sendList);
        });
  }

  private void sendStockMessages(
      @NotNull final Shop shop, final List<Function<String, Component>> messages) {

    if (sendStockMessageToStaff) {
      for (final UUID recv : shop.playersCanAuthorize(BuiltInShopPermission.RECEIVE_ALERT)) {
        final String recvLang = plugin.text().findRelativeLanguages(recv, true).getLocale();
        for (final Function<String, Component> component : messages) {
          MsgUtil.send(shop, recv, component.apply(recvLang));
        }
      }
    } else {
      final String langCode =
          plugin.text().findRelativeLanguages(shop.getOwner(), true).getLocale();
      for (final Function<String, Component> component : messages) {
        MsgUtil.send(shop, shop.getOwner(), component.apply(langCode));
      }
    }
  }

  @Override
  @NotNull
  public BlockState makeShopSign(
      @NotNull final Block container,
      @NotNull final Block signBlock,
      @Nullable final Material signMaterial) {

    final boolean signIsWatered = signBlock.getType() == Material.WATER;
    signBlock.setType(signMaterial == null ? Util.getSignMaterial() : signMaterial);
    final BlockState signBlockState = signBlock.getState(false);
    final BlockData signBlockData = signBlockState.getBlockData();
    if (signIsWatered && (signBlockData instanceof final Waterlogged waterable)) {
      waterable.setWaterlogged(true); // Looks like sign directly put in water
    }
    if (signBlockData instanceof final WallSign wallSignBlockData) {
      final BlockFace bf = container.getFace(signBlock);
      if (bf != null) {
        wallSignBlockData.setFacing(bf);
        signBlockState.setBlockData(wallSignBlockData);
      }
    } else {
      plugin
          .logger()
          .warn(
              "Sign material {} not a WallSign, make sure you using correct sign material.",
              signBlockState.getType().name());
    }

    signBlockState.update(true);
    return signBlockState;
  }

  private int buyingShopAllCalc(
      @NotNull final EconomyProvider eco, @NotNull final Shop shop, @NotNull final Player p) {

    int amount;
    final int shopHaveSpaces = Util.countSpace(shop.getInventory(), shop);
    final int invHaveItems = Util.countItems(new BukkitInventoryWrapper(p.getInventory()), shop);
    // Check if shop owner has enough money
    final double ownerBalance =
        eco.balance(shop.getOwner(), shop.bukkitLocation().getWorld().getName(), shop.getCurrency())
            .doubleValue();
    final double shopTaxRate =
        taxManager.provider().calculateTax(shop, QUserImpl.createFullFilled(p)).shopRate();
    final double priceWithTax = CalculateUtil.multiply(shop.getPrice(), 1 + shopTaxRate);
    final int ownerCanAfford;
    if (shop.getPrice() != 0) {
      ownerCanAfford = (int) (ownerBalance / priceWithTax);
    } else {
      ownerCanAfford = Integer.MAX_VALUE;
    }
    if (!shop.isUnlimited()) {
      amount = Math.min(shopHaveSpaces, invHaveItems);
      amount = Math.min(amount, ownerCanAfford);
    } else {
      amount = Util.countItems(new BukkitInventoryWrapper(p.getInventory()), shop);
      // even if the shop is unlimited, the config option pay-unlimited-shop-owners is set to
      // true,
      // the unlimited shop owner should have enough money.
      if (payUnlimitedShopOwner) {
        amount = Math.min(amount, ownerCanAfford);
      }
    }
    if (amount < 1) { // typed 'all' but the auto set amount is 0
      if (shopHaveSpaces == 0) {
        // when typed 'all' but the shop doesn't have any empty space
        plugin
            .text()
            .of(
                p,
                "shop-has-no-space",
                Component.text(shopHaveSpaces),
                Util.getItemStackName(shop.getItem()))
            .send();
        return 0;
      }
      if (ownerCanAfford == 0 && (!shop.isUnlimited() || payUnlimitedShopOwner)) {
        // when typed 'all' but the shop owner doesn't have enough money to buy at least 1
        // item (and shop isn't unlimited or pay-unlimited is true)
        plugin
            .text()
            .of(
                p,
                "the-owner-cant-afford-to-buy-from-you",
                plugin
                    .getShopManager()
                    .format(priceWithTax, shop.bukkitLocation().getWorld(), shop.getCurrency()),
                plugin
                    .getShopManager()
                    .format(ownerBalance, shop.bukkitLocation().getWorld(), shop.getCurrency()))
            .send();
        return 0;
      }
      // when typed 'all' but player doesn't have any items to sell
      plugin
          .text()
          .of(
              p,
              "you-dont-have-that-many-items",
              Component.text(amount),
              Util.getItemStackName(shop.getItem()))
          .send();
      return 0;
    }
    return amount;
  }

  @Override
  @Nullable
  public Shop getShopIncludeAttachedViaCache(@Nullable final Location loc) {

    if (loc == null) {
      Log.debug("Location is null.");
      return null;
    }
    if (!this.useShopCache) {
      return getShopIncludeAttached(loc);
    }
    return shopCache.get(ShopCacheNamespacedKey.INCLUDE_ATTACHED, loc, true);
  }

  /**
   * Returns a new shop iterator object, allowing iteration over shops easily, instead of sorting
   * through a 3D map.
   *
   * @return a new shop iterator object, removal is not supported.
   */
  @Override
  @NotNull
  public Iterator<Shop> getShopIterator() {

    return getAllShops().iterator();
  }

  @Override
  @NotNull
  public PriceLimiter getPriceLimiter() {

    return this.priceLimiter;
  }

  /**
   * Gets a shop in a specific location
   *
   * @param loc The location to get the shop from
   * @return The shop at that location
   */
  @Override
  @Nullable
  public Shop getShop(@NotNull final Location loc) {

    return getShop(loc, !useShopableChecks);
  }

  @Override
  @Nullable
  public Shop getShopViaCache(@NotNull final Location loc) {

    if (!this.useShopCache) {
      return getShop(loc);
    }
    return shopCache.get(ShopCacheNamespacedKey.SINGLE, loc, true);
  }

  @Override
  public void deleteShop(@NotNull final Shop shop) {

    if (inDeletion.contains(shop.getShopId())) {

      // if we're already in deletion, don't do anything
      return;
    }

    if (this.debugShopDeletion) {
      plugin
          .logger()
          .info(
              "[ShopDeletionDebug] Deleting shop {} (owner={}, location={}, thread={})",
              shop.getShopId(),
              shop.getOwner(),
              shop.bukkitLocation(),
              Thread.currentThread().getName(),
              new Throwable("Shop deletion stacktrace"));
    }

    inDeletion.add(shop.getShopId());
    ShopDeleteEvent shopDeleteEvent = new ShopDeleteEvent(shop, false);
    if (shopDeleteEvent.callCancellableEvent()) {
      inDeletion.remove(shop.getShopId());
      Log.debug("Shop delete was cancelled by 3rd-party plugin");
      return;
    }
    for (final Sign s : shop.getSigns()) {
      s.getBlock().setType(Material.AIR);
    }

    final Block shopBlock = shop.getShopBlock();
    if (shopBlock.getState(false) instanceof final TileState state) {
      state.getPersistentDataContainer().remove(CHEST_SHOP);
      state.getPersistentDataContainer().remove(CHEST_SHOP_OWNER);
    }
    refundShop(shop);
    unloadShop(shop);
    unregisterShop(shop, true);
    shopDeleteEvent = shopDeleteEvent.clone(Phase.POST);
    shopDeleteEvent.callEvent();
    inDeletion.remove(shop.getShopId());
  }

  private void actionTrade(
      @NotNull final Player p, final Info info, @NotNull final String message) {

    Util.ensureThread(false);
    if (plugin.getEconomyManager().provider() == null) {
      MsgUtil.sendDirectMessage(
          p,
          Component.text(
                  "Error: Economy system not loaded, type /quickshop main command to get details.")
              .color(NamedTextColor.RED));
      return;
    }
    final EconomyProvider eco = plugin.getEconomyManager().provider();

    // Get the shop they interacted with
    final Shop shop = plugin.getShopManager().getShop(info.getLocation());
    // It's not valid anymore
    if (shop == null || !Util.canBeShop(info.getLocation().getBlock())) {
      plugin.text().of(p, "chest-was-removed").send();
      return;
    }
    if (p.getGameMode() == GameMode.CREATIVE && disableCreativePurchase) {
      plugin.text().of(p, "trading-in-creative-mode-is-disabled").send();
      return;
    }
    final int amount;
    if (info.hasChanged(shop)) {
      plugin.text().of(p, "shop-has-changed").send();
      return;
    }
    if (shop.isBuying()) {
      if (CommonUtil.isInteger(message)) {
        amount = Integer.parseInt(message);
      } else {
        if (message.equalsIgnoreCase(tradeAllKeyword)) {
          amount = buyingShopAllCalc(eco, shop, p);
        } else {
          // instead of output cancelled message (when typed neither integer or 'all'), just let
          // player know that there should be positive number or 'all'
          plugin.text().of(p, "not-a-integer", message).send();
          Log.debug("Receive the chat " + message + " and it format failed: " + message);
          return;
        }
      }
      actionBuying(p, new BukkitInventoryWrapper(p.getInventory()), eco, info, shop, amount);

    } else if (shop.isSelling()) {
      if (CommonUtil.isInteger(message)) {
        amount = Integer.parseInt(message);
      } else {
        if (message.equalsIgnoreCase(tradeAllKeyword)) {
          amount = sellingShopAllCalc(eco, shop, p);
        } else {
          // instead of output cancelled message, just let player know that there should be positive
          // number or 'all'
          plugin.text().of(p, "not-a-integer", message).send();
          Log.debug("Receive the chat " + message + " and it format failed: " + message);
          return;
        }
      }
      actionSelling(p, new BukkitInventoryWrapper(p.getInventory()), eco, info, shop, amount);
    } else {
      plugin.text().of(p, "shop-purchase-cancelled").send();
      plugin.logger().warn("Shop data broken? Loc: {}", shop.bukkitLocation());
    }
  }

  @Override
  public ReloadResult reloadModule() {

    Util.asyncThreadRun(this::init);
    return ReloadResult.builder().status(ReloadStatus.SCHEDULED).build();
  }

  private int sellingShopAllCalc(
      @NotNull final EconomyProvider eco, @NotNull final Shop shop, @NotNull final Player p) {

    int amount;
    final int shopHaveItems = shop.getRemainingStock();
    final int invHaveSpaces = Util.countSpace(new BukkitInventoryWrapper(p.getInventory()), shop);
    if (!shop.isUnlimited()) {
      amount = Math.min(shopHaveItems, invHaveSpaces);
    } else {
      // should check not having items but having empty slots, cause player is trying to buy
      // items from the shop.
      amount = Util.countSpace(new BukkitInventoryWrapper(p.getInventory()), shop);
    }
    // typed 'all', check if player has enough money than price * amount
    final double price = shop.getPrice();
    final QUser buyerQUser = QUserImpl.createFullFilled(p);
    final double interactorTaxRate =
        taxManager.provider().calculateTax(shop, buyerQUser).interactorRate();
    final double priceWithTax = CalculateUtil.multiply(price, 1 + interactorTaxRate);
    final double balance =
        eco.balance(buyerQUser, shop.bukkitLocation().getWorld().getName(), shop.getCurrency())
            .doubleValue();
    amount = Math.min(amount, (int) Math.floor(balance / priceWithTax));
    if (amount < 1) { // typed 'all' but the auto set amount is 0
      // when typed 'all' but player can't buy any items
      if (!shop.isUnlimited() && shopHaveItems < 1) {
        // but also the shop's stock is 0
        plugin
            .text()
            .of(
                p,
                "shop-stock-too-low",
                Component.text(shop.getRemainingStock()),
                Util.getItemStackName(shop.getItem()))
            .send();
        return 0;
      } else {
        // when if player's inventory is full
        if (invHaveSpaces <= 0) {
          plugin.text().of(p, "not-enough-space", Component.text(invHaveSpaces)).send();
          return 0;
        }
        plugin
            .text()
            .of(
                p,
                "you-cant-afford-to-buy",
                plugin
                    .getShopManager()
                    .format(priceWithTax, shop.bukkitLocation().getWorld(), shop.getCurrency()),
                plugin
                    .getShopManager()
                    .format(balance, shop.bukkitLocation().getWorld(), shop.getCurrency()))
            .send();
      }
      return 0;
    }
    return amount;
  }

  public static class InteractiveManager implements ShopManager.InteractiveManager {

    private final Map<UUID, Info> actions = Maps.newConcurrentMap();
    private final QuickShop plugin;

    public InteractiveManager(final QuickShop plugin) {

      this.plugin = plugin;
    }

    @Override
    public int size() {

      return this.actions.size();
    }

    @Override
    public boolean isEmpty() {

      return this.actions.isEmpty();
    }

    @Nullable
    @Override
    public Info put(final UUID uuid, final Info info) {

      sendRequest(uuid);
      return this.actions.put(uuid, info);
    }

    @Nullable
    @Override
    public Info remove(final UUID uuid) {

      sendCancel(uuid);
      return this.actions.remove(uuid);
    }

    @Override
    public void reset() {

      this.actions
          .keySet()
          .forEach(
              uuid -> {
                final Player player = Bukkit.getPlayer(uuid);
                if (player != null) {
                  if (plugin.getBungeeListener() != null) {
                    plugin.getBungeeListener().notifyForCancel(player);
                  }
                }
              });
      this.actions.clear();
    }

    public Map<UUID, Info> getActions() {

      return actions;
    }

    @Override
    public Info get(final UUID uuid) {

      return this.actions.get(uuid);
    }

    @Override
    public boolean containsKey(final UUID uuid) {

      return this.actions.containsKey(uuid);
    }

    @Override
    public boolean containsValue(final Info info) {

      return this.actions.containsValue(info);
    }

    private void sendCancel(final UUID uuid) {

      if (plugin.getBungeeListener() != null) {
        final Player p = Bukkit.getPlayer(uuid);
        if (p != null) {
          Log.debug("Cancel chat forward for player " + p.getName());
          plugin.getBungeeListener().notifyForCancel(p);
        }
      }
    }

    private void sendRequest(final UUID uuid) {

      if (plugin.getBungeeListener() != null) {
        final Player p = Bukkit.getPlayer(uuid);
        if (p != null) {
          Log.debug("Request chat forward for player " + p.getName());
          plugin.getBungeeListener().notifyForForward(p);
        }
      }
    }
  }

  @Nullable
  public QUser getCacheTaxAccount() {

    return this.cacheTaxAccount;
  }

  public QUser getCacheUnlimitedShopAccount() {

    return this.cacheUnlimitedShopAccount;
  }
}
