package com.ghostchu.quickshop.database;

import cc.carm.lib.easysql.api.SQLQuery;
import com.ghostchu.quickshop.QuickShop;
import com.ghostchu.quickshop.common.util.CommonUtil;
import com.ghostchu.quickshop.util.Util;
import com.ghostchu.quickshop.util.logger.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.jetbrains.annotations.NotNull;

public class DatabaseIOUtil {

  private final SimpleDatabaseHelperV2 helper;

  public DatabaseIOUtil(final SimpleDatabaseHelperV2 helper) {

    this.helper = helper;
  }

  public boolean performBackup(final String reason) {

    try {
      if (!QuickShop.getInstance().getConfig().getBoolean("backup-policy." + reason, true)) {
        Log.debug("The backup " + reason + " has been disabled in configuration.");
        return true;
      }

      File backupFile = new File(QuickShop.getInstance().getDataFolder(), "backup");
      if (!backupFile.exists()) {
        if (!backupFile.mkdirs()) {
          QuickShop.getInstance().logger().warn("[DB Backup] Failed to create backup directory");
          return false;
        }
      }
      backupFile = new File(backupFile, reason);
      if (!backupFile.exists()) {
        if (!backupFile.mkdirs()) {
          QuickShop.getInstance()
              .logger()
              .warn("[DB Backup] Failed to create backup sub-reason directory");
          return false;
        }
      }
      backupFile = new File(backupFile, System.currentTimeMillis() + ".zip");
      try {
        exportTables(backupFile);
        return true;
      } catch (final SQLException | IOException e) {
        QuickShop.getInstance().logger().warn("[DB Backup] Failed to create backup", e);
        return false;
      }
    } catch (final Throwable throwable) {
      QuickShop.getInstance().logger().warn("[DB Backup] Unexpected error", throwable);
      return false;
    }
  }

  public void exportTables(@NotNull final File zipFile) throws SQLException, IOException {
    // zipFile.getParentFile().mkdirs();
    zipFile.createNewFile();
    try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(zipFile))) {
      for (final DataTables table : DataTables.values()) {
        Log.debug("Exporting table " + table.name());
        final File tableCsv = new File(Util.getCacheFolder(), table.getName() + ".csv");
        tableCsv.deleteOnExit();
        try (SQLQuery query = table.createQuery().build().execute()) {
          final ResultSet result = query.getResultSet();
          writeToCSV(result, tableCsv);
          Log.debug("Exported table " + table.name() + " to " + tableCsv.getAbsolutePath());
        }
        Log.debug("Adding table " + table.name() + " to zip file");
        out.putNextEntry(new ZipEntry(table.getName() + ".csv"));
        Files.copy(tableCsv.toPath(), out);
        out.closeEntry();
        Log.debug("Added table " + table.name() + " to zip file");
      }
    }
  }

  public void importTables(@NotNull final File zipFile)
      throws SQLException, ClassNotFoundException {
    // Import from CSV
    for (final DataTables table : DataTables.values()) {
      Log.debug("Purging table " + table.getName());
      table.purgeTable();
      Log.debug("Importing table " + table.getName() + " from " + zipFile.getAbsolutePath());
      importFromCSV(zipFile, table);
      Log.debug("Imported table " + table.getName() + " from " + zipFile.getAbsolutePath());
    }
  }

  public void importFromCSV(@NotNull final File zipFile, @NotNull final DataTables table)
      throws SQLException, ClassNotFoundException {

    Log.debug("Loading CsvDriver...");
    Class.forName("org.relique.jdbc.csv.CsvDriver");
    try (Connection conn = DriverManager.getConnection("jdbc:relique:csv:zip:" + zipFile);
        Statement stmt =
            conn.createStatement(ResultSet.TYPE_SCROLL_SENSITIVE, ResultSet.CONCUR_READ_ONLY);
        ResultSet results = stmt.executeQuery("SELECT * FROM " + table.logicalName())) {
      final ResultSetMetaData metaData = results.getMetaData();
      final String[] columns = new String[metaData.getColumnCount()];
      for (int i = 0; i < columns.length; i++) {
        columns[i] = metaData.getColumnName(i + 1);
      }
      Log.debug("Parsed " + columns.length + " columns: " + CommonUtil.array2String(columns));
      while (results.next()) {
        final Object[] values = new String[columns.length];
        for (int i = 0; i < values.length; i++) {
          Log.debug("Copying column: " + columns[i]);

          values[i] = results.getObject(columns[i]);
        }
        Log.debug(
            "Inserting row: "
                + CommonUtil.array2String(
                    Arrays.stream(values).map(Object::toString).toArray(String[]::new)));
        table.createInsert().setColumnNames(columns).setParams(values).execute();
      }
    }
  }

  public void writeToCSV(@NotNull final ResultSet set, @NotNull final File csvFile)
      throws SQLException, IOException {

    if (!csvFile.getParentFile().exists()) {
      csvFile.getParentFile().mkdirs();
    }
    if (!csvFile.exists()) {
      csvFile.createNewFile();
    }
    try (PrintStream stream = new PrintStream(csvFile)) {
      Log.debug("Writing to CSV file: " + csvFile.getAbsolutePath());
      TableZipCsvBackup.writeToCSV(set, stream);
    }
  }

  public SimpleDatabaseHelperV2 getHelper() {

    return this.helper;
  }

  @Override
  public boolean equals(final Object o) {

    if (o == this) return true;
    if (!(o instanceof DatabaseIOUtil)) return false;
    final DatabaseIOUtil other = (DatabaseIOUtil) o;
    return Objects.equals(this.getHelper(), other.getHelper());
  }

  @Override
  public int hashCode() {

    return Objects.hash(this.getHelper());
  }

  @Override
  public String toString() {

    return "DatabaseIOUtil(helper=" + this.getHelper() + ")";
  }
}
