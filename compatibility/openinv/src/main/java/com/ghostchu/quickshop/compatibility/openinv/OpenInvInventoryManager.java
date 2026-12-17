package com.ghostchu.quickshop.compatibility.openinv;

import com.ghostchu.quickshop.api.inventory.InventoryWrapper;
import com.ghostchu.quickshop.api.inventory.InventoryWrapperManager;
import com.lishid.openinv.IOpenInv;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

public class OpenInvInventoryManager implements InventoryWrapperManager {

  private final IOpenInv openInv;
  private final Main plugin;

  public OpenInvInventoryManager(final IOpenInv openinv, final Main plugin) {

    this.openInv = openinv;
    this.plugin = plugin;
  }

  /**
   * Locate an Inventory with symbol link NOTICE: This can be call multiple times, and maybe
   * multiple InventoryWrapper will exist in same time. You must be sure all wrapper can be process
   * any request in any time.
   *
   * @param symbolLink symbol link that created by InventoryWrapperManager#mklink
   * @return Symbol link
   * @throws IllegalArgumentException If symbol link invalid
   */
  @Override
  public @NotNull InventoryWrapper locate(@NotNull final String symbolLink)
      throws IllegalArgumentException {

    return new EnderChestWrapper(UUID.fromString(symbolLink), this.openInv, plugin);
  }

  /**
   * Create a symbol link for storage.
   *
   * @param wrapper Storage wrapper
   * @return Symbol Link that used for locate the Inventory
   * @throws IllegalArgumentException If cannot create symbol link for target Inventory.
   */
  @Override
  public @NotNull String mklink(@NotNull final InventoryWrapper wrapper)
      throws IllegalArgumentException {

    if (wrapper instanceof EnderChestWrapper wrap) {
      return wrap.getUuid().toString();
    }
    throw new IllegalArgumentException(
        "Cannot create symbol link for target Inventory: " + wrapper.getClass().getName());
  }
}
