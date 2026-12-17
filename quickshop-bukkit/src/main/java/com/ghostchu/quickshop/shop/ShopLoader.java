package com.ghostchu.quickshop.shop;

import static com.ghostchu.quickshop.api.CommonUtil.legacyYamlKeyToNamespacedKey;
import static com.ghostchu.quickshop.api.shop.meta.ShopExtraHolder.EXTRA_VERSION_KEY;

import com.ghostchu.quickshop.QuickShop;
import com.ghostchu.quickshop.api.database.bean.DataRecord;
import com.ghostchu.quickshop.api.database.bean.InfoRecord;
import com.ghostchu.quickshop.api.database.bean.ShopRecord;
import com.ghostchu.quickshop.api.economy.benefit.BenefitProvider;
import com.ghostchu.quickshop.api.obj.QUser;
import com.ghostchu.quickshop.api.shop.IShopType;
import com.ghostchu.quickshop.api.shop.Shop;
import com.ghostchu.quickshop.api.shop.state.ShopState;
import com.ghostchu.quickshop.common.util.CommonUtil;
import com.ghostchu.quickshop.common.util.JsonUtil;
import com.ghostchu.quickshop.common.util.Timer;
import com.ghostchu.quickshop.economy.QSBenefitProvider;
import com.ghostchu.quickshop.shop.cache.SimpleShopInventoryCountCache;
import com.ghostchu.quickshop.util.Util;
import com.ghostchu.quickshop.util.logger.Log;
import com.ghostchu.quickshop.util.paste.item.SubPasteItem;
import com.google.common.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/** A class allow plugin load shops fast and simply. */
public class ShopLoader implements SubPasteItem {

  private final QuickShop plugin;
  private final ExecutorService executorService;
  /* This may contains broken shop, must use null check before load it. */
  private int errors;

  /**
   * The shop load allow plugin load shops fast and simply.
   *
   * @param plugin Plugin main class
   */
  public ShopLoader(@NotNull final QuickShop plugin) {

    this.plugin = plugin;
    int parallelism = plugin.getConfig().getInt("database.loader-threads", -1);
    if (parallelism <= 0) parallelism = CommonUtil.multiProcessorThreadRecommended();
    this.executorService = Executors.newWorkStealingPool(parallelism);
  }

  public void loadShops() {

    loadShops(null);
  }

  /**
   * Load all shops in the specified world
   *
   * @param worldName The world name, null if load all shops
   */
  public void loadShops(@Nullable final String worldName) {

    if (worldName != null) {
      if (Bukkit.getWorld(worldName) == null) {
        plugin.logger().warn("World {} not exists, skip loading shops in this world.", worldName);
        return;
      }
      if (Util.isDatabaseLoadingBlacklisted(worldName)) {
        plugin
            .logger()
            .info(
                "World {} is blacklisted or not whitelisted, skip loading shops in this world.",
                worldName);
        return;
      }
    }
    final boolean deleteCorruptShops =
        plugin.getConfig().getBoolean("debug.delete-corrupt-shops", false);

    plugin.logger().info("Loading shops from database...");
    final Timer dbFetchTimer = new Timer(true);
    final List<ShopRecord> records =
        plugin.getDatabaseHelper().listShops(worldName, deleteCorruptShops);
    plugin
        .logger()
        .info(
            "Used {}ms to fetch {} shops from database.",
            dbFetchTimer.stopAndGetTimePassed(),
            records.size());
    plugin.logger().info("Loading shops into memory...");
    final Timer shopTotalTimer = new Timer(true);
    final AtomicInteger successCounter = new AtomicInteger(0);
    final AtomicInteger chunkNotLoaded = new AtomicInteger(0);
    final List<Shop> shopsLoadInNextTick = new CopyOnWriteArrayList<>();
    final CompletableFuture<?>[] futures = new CompletableFuture<?>[records.size()];
    for (int i = 0; i < records.size(); i++) {
      final ShopRecord record = records.get(i);
      futures[i] =
          loadShopFromShopRecord(
                  worldName,
                  record,
                  deleteCorruptShops,
                  shopsLoadInNextTick,
                  successCounter,
                  chunkNotLoaded)
              .exceptionally(
                  e -> {
                    plugin.logger().warn("Failed to load shop {}", record, e);
                    return null;
                  });
    }
    CompletableFuture.allOf(futures).join();
    Util.mainThreadRun(
        () ->
            shopsLoadInNextTick.forEach(
                shop -> {
                  try {
                    plugin.getShopManager().loadShop(shop);
                  } catch (final Throwable e) {
                    plugin.logger().error("Failed to load shop {}.", shop.getShopId(), e);
                  }
                }));
    plugin
        .logger()
        .info(
            "Used {}ms to load {} shops into memory ({} shops will be loaded after chunks/world loaded).",
            shopTotalTimer.stopAndGetTimePassed(),
            successCounter.get(),
            chunkNotLoaded.get());
  }

  private CompletableFuture<Void> loadShopFromShopRecord(
      final String worldName,
      final ShopRecord shopRecord,
      final boolean deleteCorruptShops,
      final List<Shop> shopsLoadInNextTick,
      final AtomicInteger successCounter,
      final AtomicInteger chunkNotLoaded) {

    return CompletableFuture.supplyAsync(
        () -> {
          final InfoRecord infoRecord = shopRecord.getInfoRecord();
          final DataRecord dataRecord = shopRecord.getDataRecord();
          final Timer singleShopLoadingTimer = new Timer(true);
          final ShopLoadResult result = loadSingleShop(shopRecord, worldName, shopsLoadInNextTick);
          switch (result) {
            case LOADED -> successCounter.incrementAndGet();
            case LOAD_AFTER_CHUNK_LOADED -> chunkNotLoaded.incrementAndGet();
            case WORLD_NOT_MATCH_SKIPPED -> {
              // Do nothing
            }
            case FAILED -> {
              if (deleteCorruptShops) {
                plugin
                    .getDatabaseHelper()
                    .removeShopMap(
                        infoRecord.getWorld(),
                        infoRecord.getX(),
                        infoRecord.getY(),
                        infoRecord.getZ());
                plugin
                    .logger()
                    .warn("Shop {} is corrupted, removed from database.", infoRecord.getShopId());
              }
            }
          }
          Log.timing("Shop loading completed: " + result.name(), singleShopLoadingTimer);
          return null;
        },
        this.executorService);
  }

  private ShopLoadResult loadSingleShop(
      final ShopRecord shopRecord,
      @Nullable final String worldName,
      @NotNull final List<Shop> shopsLoadInNextTick) {

    final InfoRecord infoRecord = shopRecord.getInfoRecord();
    final DataRecord dataRecord = shopRecord.getDataRecord();

    // World check
    if (worldName != null) {
      if (!worldName.equals(infoRecord.getWorld())) {
        return ShopLoadResult.WORLD_NOT_MATCH_SKIPPED;
      }
      if (Util.isDatabaseLoadingBlacklisted(worldName)) {
        return ShopLoadResult.WORLD_NOT_MATCH_SKIPPED;
      }
    }
    if (Bukkit.getWorld(infoRecord.getWorld()) == null) {
      return ShopLoadResult.LOAD_AFTER_CHUNK_LOADED;
    }
    // Shop basic check
    if (dataRecord.getInventoryWrapper() == null) {
      return ShopLoadResult.FAILED;
    }
    if (dataRecord.getInventorySymbolLink() != null
        && !dataRecord.getInventoryWrapper().isEmpty()
        && plugin.getInventoryWrapperRegistry().get(dataRecord.getInventoryWrapper()) == null) {
      Log.debug("InventoryWrapperProvider not exists! Shop won't be loaded!");
      return ShopLoadResult.FAILED;
    }

    final int x = infoRecord.getX();
    final int y = infoRecord.getY();
    final int z = infoRecord.getZ();
    final Shop shop;
    final DataRawDatabaseInfo rawInfo = new DataRawDatabaseInfo(dataRecord);
    final Location location = new Location(Bukkit.getWorld(infoRecord.getWorld()), x, y, z);

    final SimpleShopInventoryCountCache countCache =
        shopRecord.getCachedSpace() == 0 && shopRecord.getCachedStock() == 0
            ? new SimpleShopInventoryCountCache() // cached stock & space both being 0 means no
            // external cache existed, create uninitialized
            // cache
            : new SimpleShopInventoryCountCache(
                shopRecord.getCachedStock(), shopRecord.getCachedSpace(), true);

    final ItemStack stack =
        (rawInfo.getNewItem() == null) ? rawInfo.getItem() : rawInfo.getNewItem();
    try {
      shop =
          new ContainerShop(
              plugin,
              infoRecord.getShopId(),
              location,
              rawInfo.getPrice(),
              stack,
              rawInfo.getOwner(),
              rawInfo.isUnlimited(),
              rawInfo.getType(),
              rawInfo.getState(),
              rawInfo.getExtraMap(),
              rawInfo.getCurrency(),
              rawInfo.isHologram(),
              rawInfo.getTaxAccount(),
              rawInfo.getInvWrapper(),
              rawInfo.getInvSymbolLink(),
              rawInfo.getName(),
              rawInfo.getPermissions(),
              rawInfo.getBenefits(),
              countCache);
    } catch (final Exception e) {
      if (e instanceof IllegalStateException) {
        plugin.logger().warn("Failed to load the shop, skipping...", e);
      }
      exceptionHandler(e, location);
      return ShopLoadResult.FAILED;
    }
    // Dirty check
    if (rawInfo.isNeedUpdate()) {
      shop.setDirty();
    }
    // Null check
    if (shopNullCheck(shop)) {
      return ShopLoadResult.FAILED;
    }
    // Load to RAM
    plugin
        .getShopManager()
        .registerShop(shop, false); // persist=false to load to memory (it already persisted)
    if (Util.isLoaded(location)) {
      // Load to World
      // plugin.getShopManager().loadShop(shop); // Patch the shops won't load around the spawn
      shopsLoadInNextTick.add(shop);
    } else {
      return ShopLoadResult.LOAD_AFTER_CHUNK_LOADED;
    }
    return ShopLoadResult.LOADED;
  }

  private void exceptionHandler(
      @NotNull final Exception ex, @Nullable final Location shopLocation) {

    errors++;
    @NotNull final Logger logger = plugin.logger();
    logger.warn("##########FAILED TO LOAD SHOP##########");
    logger.warn("  >> Error Info:");
    logger.warn(ex.getMessage());
    logger.warn("  >> Error Trace");
    logger.warn("Stacktrace: ", ex);
    logger.warn("  >> Target Location Info");
    logger.warn("Location: {}", shopLocation);
    String blockType = "N/A";
    if (shopLocation != null) {
      if (Util.isLoaded(shopLocation)) {
        blockType = shopLocation.getBlock().getType().name();
      } else {
        blockType = "Not loaded yet";
      }
    } else {
      logger.warn("Block: {}", "Location is null");
    }
    logger.warn("Block: {}", blockType);
    logger.warn("#######################################");
    if (errors > 10) {
      logger.error(
          "QuickShop detected too many errors when loading shops, you should backup your shop database and ask the developer for help");
    }
  }

  private boolean shopNullCheck(@Nullable final Shop shop) {

    if (shop == null) {
      Log.debug("Shop object is null");
      return true;
    }
    if (shop.getItem() == null) {
      Log.debug("Shop itemStack is null");
      return true;
    }
    if (shop.getItem().getType() == Material.AIR) {
      Log.debug("Shop itemStack type can't be AIR");
      return true;
    }
    if (shop.getItem().getAmount() <= 0) {
      Log.debug("Shop itemStack amount can't be 0");
      return true;
    }
    if (shop.bukkitLocation() == null) {
      Log.debug("Shop location is null");
      return true;
    }
    if (shop.getOwner() == null) {
      Log.debug("Shop owner is null");
      return true;
    }
    return false;
  }

  @Override
  @NotNull
  public String genBody() {

    return "<p>Errors: " + errors + "</p>";
  }

  @Override
  @NotNull
  public String getTitle() {

    return "Shop Loader";
  }

  public enum ShopLoadResult {
    LOADED,
    LOAD_AFTER_CHUNK_LOADED,
    WORLD_NOT_MATCH_SKIPPED,
    FAILED;
  }

  public static class DataRawDatabaseInfo {

    private QUser owner;
    private String name;
    private IShopType type;
    private ShopState state;
    private String currency;
    private double price;
    private boolean unlimited;
    private boolean hologram;
    private QUser taxAccount;
    private Map<UUID, String> permissions;
    private final Map<Key, String> extraMap = new HashMap<>();
    private String invWrapper;
    private String invSymbolLink;
    private long createTime;
    private ItemStack item;
    private ItemStack newItem;
    private boolean needUpdate = false;

    private BenefitProvider benefits;
    private SimpleShopInventoryCountCache inventoryCountCache;

    DataRawDatabaseInfo(@NotNull final DataRecord dataRecord) {

      this.owner = dataRecord.getOwner();
      this.price = dataRecord.getPrice();
      this.type = QuickShop.getInstance().getShopManager().shopTypeOrDefault(dataRecord.getType());
      this.state =
          QuickShop.getInstance().getShopManager().shopStateOrDefault(dataRecord.getState());
      this.unlimited = dataRecord.isUnlimited();
      final String extraStr = dataRecord.getExtra();
      this.name = dataRecord.getName();
      // handle old shops
      this.currency = dataRecord.getCurrency();
      this.hologram = dataRecord.isHologram();
      this.taxAccount = dataRecord.getTaxAccount();
      this.invSymbolLink = dataRecord.getInventorySymbolLink();
      this.invWrapper = dataRecord.getInventoryWrapper();
      this.benefits = QSBenefitProvider.deserialize(dataRecord.getBenefit());
      final String permissionJson = dataRecord.getPermissions();

      if (!CommonUtil.isEmptyString(permissionJson) && CommonUtil.isJson(permissionJson)) {
        final Type typeToken = new TypeToken<Map<UUID, String>>() {}.getType();
        this.permissions = new HashMap<>(JsonUtil.getGson().fromJson(permissionJson, typeToken));
      } else {
        this.permissions = new HashMap<>();
      }

      if (dataRecord.getEncoded() == null) {
        Log.debug("Shop :" + name + " doesn't have encoded item. Cannot load.");
      }

      boolean encodedLoaded = false;
      if (dataRecord.getEncoded() != null && !dataRecord.getEncoded().isEmpty()) {
        Log.debug("Shop has correct encoded item type, loaded as usual.");

        this.item = QuickShop.getInstance().platform().decodeStack(dataRecord.getEncoded());
        this.newItem = item;

        encodedLoaded = true;
      }

      if (!encodedLoaded || this.item == null) {
        Log.debug("Attempting to migrate shop to new encoded type....");

        this.item = deserializeItem(dataRecord.getItem());
        this.newItem = item;
        needUpdate = true;
      }

      this.extraMap.putAll(deserializeExtraMap(extraStr));
    }

    @Nullable
    private ItemStack deserializeItem(@NotNull final String itemConfig) {

      try {
        return Util.deserialize(itemConfig);
      } catch (final Exception e) {
        QuickShop.getInstance()
            .logger()
            .warn(
                "Failed load shop data, because target config can't deserialize the ItemStack", e);
        Log.debug("Failed to load data to the ItemStack: " + itemConfig);
        return null;
      }
    }

    @NotNull
    private Map<Key, String> deserializeExtraMap(@NotNull final String extraString) {

      final Map<Key, String> map = new HashMap<>();
      if (extraString.contains(EXTRA_VERSION_KEY.asString())) {

        final Type type = new TypeToken<Map<String, String>>() {}.getType();

        final Map<String, String> extraMap = new HashMap<>();
        extraMap.putAll(JsonUtil.getGson().fromJson(extraString, type));

        for (final Map.Entry<String, String> entry : extraMap.entrySet()) {

          map.put(Key.key(entry.getKey()), entry.getValue());
        }
        return map;
      }

      final YamlConfiguration yaml = new YamlConfiguration();
      try {
        yaml.loadFromString(extraString);
      } catch (final InvalidConfigurationException ignore) {
        Log.debug(
            "Failed to load extra data during conversion from YamlConfiguration: " + extraString);
        return map;
      }

      yaml.getValues(true)
          .forEach(
              (key, value) -> {
                if (value == null || value instanceof ConfigurationSection) {
                  return;
                }

                final String convertedKey = legacyYamlKeyToNamespacedKey(key);
                final String stringValue = String.valueOf(value);

                map.put(Key.key(convertedKey), stringValue);
              });

      return map;
    }

    @Override
    public String toString() {

      return JsonUtil.getGson().toJson(this);
    }

    public QUser getOwner() {

      return this.owner;
    }

    public String getName() {

      return this.name;
    }

    public IShopType getType() {

      return this.type;
    }

    public ShopState getState() {

      return this.state;
    }

    public String getCurrency() {

      return this.currency;
    }

    public double getPrice() {

      return this.price;
    }

    public boolean isUnlimited() {

      return this.unlimited;
    }

    public boolean isHologram() {

      return this.hologram;
    }

    public QUser getTaxAccount() {

      return this.taxAccount;
    }

    public Map<UUID, String> getPermissions() {

      return this.permissions;
    }

    public Map<Key, String> getExtraMap() {

      return this.extraMap;
    }

    public String getInvWrapper() {

      return this.invWrapper;
    }

    public String getInvSymbolLink() {

      return this.invSymbolLink;
    }

    public long getCreateTime() {

      return this.createTime;
    }

    public ItemStack getItem() {

      return this.item;
    }

    public ItemStack getNewItem() {

      return this.newItem;
    }

    public boolean isNeedUpdate() {

      return this.needUpdate;
    }

    public BenefitProvider getBenefits() {

      return this.benefits;
    }

    public SimpleShopInventoryCountCache getInventoryCountCache() {

      return this.inventoryCountCache;
    }

    public void setOwner(final QUser owner) {

      this.owner = owner;
    }

    public void setName(final String name) {

      this.name = name;
    }

    public void setType(final IShopType type) {

      this.type = type;
    }

    public void setState(final ShopState state) {

      this.state = state;
    }

    public void setCurrency(final String currency) {

      this.currency = currency;
    }

    public void setPrice(final double price) {

      this.price = price;
    }

    public void setUnlimited(final boolean unlimited) {

      this.unlimited = unlimited;
    }

    public void setHologram(final boolean hologram) {

      this.hologram = hologram;
    }

    public void setTaxAccount(final QUser taxAccount) {

      this.taxAccount = taxAccount;
    }

    public void setPermissions(final Map<UUID, String> permissions) {

      this.permissions = permissions;
    }

    public void setInvWrapper(final String invWrapper) {

      this.invWrapper = invWrapper;
    }

    public void setInvSymbolLink(final String invSymbolLink) {

      this.invSymbolLink = invSymbolLink;
    }

    public void setCreateTime(final long createTime) {

      this.createTime = createTime;
    }

    public void setItem(final ItemStack item) {

      this.item = item;
    }

    public void setNewItem(final ItemStack newItem) {

      this.newItem = newItem;
    }

    public void setNeedUpdate(final boolean needUpdate) {

      this.needUpdate = needUpdate;
    }

    public void setBenefits(final BenefitProvider benefits) {

      this.benefits = benefits;
    }

    public void setInventoryCountCache(final SimpleShopInventoryCountCache inventoryCountCache) {

      this.inventoryCountCache = inventoryCountCache;
    }
  }
}
