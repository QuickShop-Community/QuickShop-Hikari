package com.ghostchu.quickshop.shop.cache;

import com.ghostchu.quickshop.api.shop.Shop;
import java.lang.ref.WeakReference;
import org.jetbrains.annotations.Nullable;

public class BoxedShop {

  @Nullable private final WeakReference<Shop> shopWeakRef;

  public BoxedShop(@Nullable final Shop shop) {

    if (shop != null) {
      this.shopWeakRef = new WeakReference<>(shop);
    } else {
      shopWeakRef = null;
    }
  }

  @Nullable
  public Shop getShop() {

    return shopWeakRef == null ? null : shopWeakRef.get();
  }

  public boolean isValid() {

    if (shopWeakRef != null) {
      final Shop shop = shopWeakRef.get();
      if (shop != null) {
        return shop.isValid();
      }
    }
    return false;
  }
}
