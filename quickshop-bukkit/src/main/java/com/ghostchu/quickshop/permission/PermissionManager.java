package com.ghostchu.quickshop.permission;

import com.ghostchu.quickshop.QuickShop;
import com.ghostchu.quickshop.api.obj.QUser;
import com.ghostchu.quickshop.api.permission.PermissionProvider;
import com.ghostchu.quickshop.permission.impl.BukkitPermsProvider;
import com.ghostchu.quickshop.util.Util;
import com.ghostchu.quickshop.util.logger.Log;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

public class PermissionManager {

  private final QuickShop plugin;

  private final PermissionProvider provider;

  /**
   * The manager to call permission providers
   *
   * @param plugin Instance
   */
  public PermissionManager(final QuickShop plugin) {

    this.plugin = plugin;
    provider = new BukkitPermsProvider();
    plugin.logger().info("Selected permission provider: {}", provider.getName());
  }

  /**
   * Check the permission for sender
   *
   * @param sender The CommandSender you want check
   * @param permission The permission node wait to check
   * @return The result of check
   */
  public boolean hasPermission(
      @NotNull final CommandSender sender, @NotNull final String permission) {

    try {
      final boolean result = provider.hasPermission(sender, permission);
      Log.permission(sender.getName() + ": " + permission + "->" + result);
      return result;
    } catch (final Exception th) {
      plugin
          .logger()
          .warn(
              "Failed to processing permission response, This might or not a bug, we not sure, but you can report to both permission provider plugin author or QuickShop devs about this error",
              th);
      return false;
    }
  }

  /**
   * Check the permission for sender
   *
   * @param sender The CommandSender you want check
   * @param permission The permission node wait to check
   * @return The result of check
   */
  public boolean hasPermission(@NotNull final QUser sender, @NotNull final String permission) {

    try {
      final boolean result = provider.hasPermission(sender, permission);
      if (Util.isDevMode()) {
        Log.permission(sender.getDisplay() + " : " + permission + " -> " + result);
      }
      return result;
    } catch (final Exception th) {
      plugin
          .logger()
          .warn(
              "Failed to processing permission response, This might or not a bug, we not sure, but you can report to both permission provider plugin author or QuickShop devs about this error",
              th);
      return false;
    }
  }

  public QuickShop getPlugin() {

    return this.plugin;
  }

  public PermissionProvider getProvider() {

    return this.provider;
  }
}
