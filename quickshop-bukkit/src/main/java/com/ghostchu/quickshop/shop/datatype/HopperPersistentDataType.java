package com.ghostchu.quickshop.shop.datatype;

import com.ghostchu.quickshop.util.MsgUtil;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.util.UUID;
import org.bukkit.persistence.PersistentDataAdapterContext;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

public class HopperPersistentDataType implements PersistentDataType<String, HopperPersistentData> {

  public static final HopperPersistentDataType INSTANCE = new HopperPersistentDataType();

  private static final Gson GSON =
      new GsonBuilder().excludeFieldsWithoutExposeAnnotation().create();

  @Override
  public @NotNull Class<String> getPrimitiveType() {

    return String.class;
  }

  @Override
  public @NotNull Class<HopperPersistentData> getComplexType() {

    return HopperPersistentData.class;
  }

  @NotNull
  @Override
  public String toPrimitive(
      @NotNull final HopperPersistentData complex,
      @NotNull final PersistentDataAdapterContext context) {

    try {
      return GSON.toJson(complex);
    } catch (Exception th) {
      MsgUtil.debugStackTrace(th.getStackTrace());
      return "";
    }
  }

  @NotNull
  @Override
  public HopperPersistentData fromPrimitive(
      @NotNull final String primitive, @NotNull final PersistentDataAdapterContext context) {

    try {
      return GSON.fromJson(primitive, HopperPersistentData.class);
    } catch (Exception th) {
      MsgUtil.debugStackTrace(th.getStackTrace());
      return new HopperPersistentData(new UUID(0, 0));
    }
  }
}
