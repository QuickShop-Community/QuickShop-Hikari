package com.ghostchu.quickshop.api;

import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;

/**
 * Utilities to help QuickShop quickly check server supported features
 *
 * @author Ghost_chu and sandtechnology
 */
public enum GameVersion {
  v1_20_R1(new String[] {"1.20", "1.20.1"}, true, true, true, true, false),
  v1_20_R2(new String[] {"1.20.2", "1.20.3"}, true, true, true, true, false),
  v1_20_R3(new String[] {"1.20.4", "1.20.5"}, true, true, true, true, true),
  v1_20_R4(new String[] {"1.20.6"}, true, true, true, true, true),
  v1_21_R1(new String[] {"1.21", "1.21.1"}, true, false, true, true, true),
  v1_21_R2(new String[] {"1.21.2", "1.21.3"}, true, false, true, true, true),
  v1_21_R3(new String[] {"1.21.4"}, true, false, true, true, true),
  v1_21_R4(new String[] {"1.21.5"}, true, false, true, true, true),
  v1_21_R5(new String[] {"1.21.6"}, true, false, true, true, true),
  v1_21_R6(new String[] {"1.21.7", "1.21.8", "1.21.9"}, true, false, true, true, true),
  v1_21_R9(new String[] {"1.21.10"}, true, false, true, true, true),
  v1_21_R10(new String[] {"1.21.11"}, true, false, true, true, true),
  v26_1(new String[] {"26.1", "26.1.1", "26.1.2"}, true, false, true, true, true),
  v26_2(new String[] {"26.2"}, true, false, true, true, true),
  v26_3(new String[] {"26.3"}, true, false, true, true, true),
  v26_4(new String[] {"26.4", "26.4.1"}, true, false, true, true, true),
  UNKNOWN(new String[0], true, false, false, true, true);
  private final String[] mcVersion;

  /** CoreSupports - Check does QuickShop most features supports this server version */
  private final boolean coreSupports;

  /** EndOfLife - It will disable update checker or some else checks */
  private final boolean endOfLife;

  /**
   * VirtualDisplaySupports - Check does QuickShop VirtualDisplayItem feature this server version
   */
  private final boolean virtualDisplaySupports;

  /** NewNmsName - Use 1.17+ nms class name mapping */
  private final boolean newNmsName;

  private final boolean newPotionAPI;

  GameVersion(
      final String[] mcVersion,
      final boolean coreSupports,
      final boolean endOfLife,
      final boolean virtualDisplaySupports,
      final boolean newNmsName,
      final boolean newPotionAPI) {

    this.mcVersion = mcVersion;
    this.coreSupports = coreSupports;
    this.endOfLife = endOfLife;
    this.virtualDisplaySupports = virtualDisplaySupports;
    this.newNmsName = newNmsName;
    this.newPotionAPI = newPotionAPI;
  }

  /**
   * Matches the version that QuickShop supports or not
   *
   * @param nmsVersion The Minecraft NMS version
   * @return The object contains supports details for GameVersion
   */
  @NotNull
  public static GameVersion get(@NotNull final String nmsVersion) {

    return get(nmsVersion, null);
  }

  public static GameVersion get(
      @NotNull final String nmsVersion, final Consumer<Boolean> fallback) {

    for (final GameVersion version : GameVersion.values()) {
      if (version.name().equals(nmsVersion.trim())) {

        if (fallback != null) {
          fallback.accept(false);
        }
        return version;
      }

      for (final String str : version.mcVersion) {
        if (str.trim().equalsIgnoreCase(nmsVersion.trim())) {
          if (fallback != null) {
            fallback.accept(false);
          }
          return version;
        }
      }
    }

    if (fallback != null) {
      fallback.accept(true);
    }
    return v1_21_R10;
  }

  public String[] getMcVersion() {

    return this.mcVersion;
  }

  /** CoreSupports - Check does QuickShop most features supports this server version */
  public boolean isCoreSupports() {

    return this.coreSupports;
  }

  /** EndOfLife - It will disable update checker or some else checks */
  public boolean isEndOfLife() {

    return this.endOfLife;
  }

  /**
   * VirtualDisplaySupports - Check does QuickShop VirtualDisplayItem feature this server version
   */
  public boolean isVirtualDisplaySupports() {

    return this.virtualDisplaySupports;
  }

  /** NewNmsName - Use 1.17+ nms class name mapping */
  public boolean isNewNmsName() {

    return this.newNmsName;
  }

  public boolean isNewPotionAPI() {

    return this.newPotionAPI;
  }

  /**
   * Gets the highest Minecraft game version supported by QuickShop.
   *
   * @return The highest supported game version, or UNKNOWN if none are supported.
   */
  @NotNull
  public static GameVersion getHighestSupportedVersion() {

    final GameVersion[] versions = GameVersion.values();

    for (int i = versions.length - 1; i >= 0; i--) {
      final GameVersion version = versions[i];

      if (version != UNKNOWN && version.isCoreSupports()) {
        return version;
      }
    }

    return UNKNOWN;
  }

  /**
   * Gets the highest supported Minecraft version string.
   *
   * @return The highest supported Minecraft version, or "UNKNOWN".
   */
  @NotNull
  public static String getHighestSupportedMinecraftVersion() {

    final GameVersion version = getHighestSupportedVersion();
    final String[] versions = version.getMcVersion();

    return versions.length == 0 ? "UNKNOWN" : versions[versions.length - 1];
  }
}
