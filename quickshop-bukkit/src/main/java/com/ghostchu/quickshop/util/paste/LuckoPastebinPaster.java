package com.ghostchu.quickshop.util.paste;

import com.ghostchu.quickshop.QuickShop;
import com.ghostchu.quickshop.common.util.JsonUtil;
import java.io.IOException;
import java.util.Objects;
import kong.unirest.HttpResponse;
import kong.unirest.Unirest;
import org.jetbrains.annotations.NotNull;

/**
 * Paste the paste through <a href="https://pastes.dev/">https://pastes.dev/</a> API: <a
 * href="https://api.pastes.dev/">https://api.pastes.dev/</a> Website Author: Lucko (<a
 * href="https://github.com/lucko">https://github.com/lucko</a>)
 *
 * @author Ghost_chu
 */
public class LuckoPastebinPaster implements PasteInterface {

  private static final String API_URL = "https://api.pastes.dev";
  private static final String CONTACT_URL =
      "https://github.com/QuickShop-Community/QuickShop-Hikari";
  private static final String CONTENT_TYPE = "text/html";

  private static String userAgent() {

    final QuickShop plugin = QuickShop.getInstance();
    final String version = (plugin == null ? "unknown" : plugin.getVersion());
    return "QuickShop-Hikari/" + version + " (" + CONTACT_URL + ")";
  }

  @Override
  @NotNull
  public String pasteTheText(@NotNull final String text) throws Exception {

    return upload(text);
  }

  @Override
  public String pasteTheTextJson(@NotNull final String text) throws Exception {

    return upload(text);
  }

  private String upload(@NotNull final String text) throws Exception {

    final HttpResponse<String> response =
        Unirest.post(API_URL + "/post")
            .headerReplace("User-Agent", userAgent())
            .headerReplace("Content-Type", CONTENT_TYPE)
            .body(text)
            .asString();
    if (!response.isSuccess()) {
      throw new IOException(
          response.getStatus() + " " + response.getStatusText() + ": " + response.getBody());
    }
    final Response req = JsonUtil.getGson().fromJson(response.getBody(), Response.class);
    if (req == null || req.getKey() == null) {
      throw new IOException("Invalid paste response: " + response.getBody());
    }
    return API_URL + "/" + req.getKey();
  }

  static class Response {

    private String key;

    public Response() {}

    public String getKey() {

      return this.key;
    }

    public void setKey(final String key) {

      this.key = key;
    }

    @Override
    public boolean equals(final Object o) {

      if (o == this) return true;
      if (!(o instanceof LuckoPastebinPaster.Response)) return false;
      final LuckoPastebinPaster.Response other = (LuckoPastebinPaster.Response) o;
      return Objects.equals(this.getKey(), other.getKey());
    }

    @Override
    public int hashCode() {

      return Objects.hash(this.getKey());
    }

    @Override
    public String toString() {

      return "LuckoPastebinPaster.Response(key=" + this.getKey() + ")";
    }
  }
}
