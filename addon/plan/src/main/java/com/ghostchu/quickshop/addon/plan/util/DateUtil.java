package com.ghostchu.quickshop.addon.plan.util;

import java.util.Calendar;
import java.util.Date;
import org.jetbrains.annotations.NotNull;

public class DateUtil {

  @NotNull
  public static Date daysAgo(final int ago) {

    final Calendar cal = Calendar.getInstance();
    cal.add(Calendar.DAY_OF_MONTH, -ago);
    return cal.getTime();
  }
}
