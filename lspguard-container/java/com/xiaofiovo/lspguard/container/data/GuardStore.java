package com.xiaofiovo.lspguard.container.data;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.xiaofiovo.lspguard.container.container.ContainerApp;
import com.xiaofiovo.lspguard.container.core.AppSummary;
import com.xiaofiovo.lspguard.container.core.CrashRecord;
import com.xiaofiovo.lspguard.container.core.GuardType;
import com.xiaofiovo.lspguard.container.core.ScopeInfo;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class GuardStore {

    private static final String DB_NAME = "guard.db";
    private static final int DB_VERSION = 2;
    private static final String PREFS = "config";
    private static final int RECORD_LIMIT = 500;

    private static GuardStore sInstance;

    private final Context mContext;
    private final Helper mHelper;
    private final SharedPreferences mPrefs;

    public static final class Stats {
        public int total;
        public int today;
        public int apps;
        public long lastTime;
    }

    private GuardStore(Context context) {
        mContext = context.getApplicationContext();
        mHelper = new Helper(mContext);
        mPrefs = mContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static synchronized GuardStore get(Context context) {
        if (sInstance == null) {
            sInstance = new GuardStore(context);
        }
        return sInstance;
    }

    public long addRecord(CrashRecord record) {
        SQLiteDatabase db = mHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("package", record.packageName);
        values.put("process", record.processName);
        values.put("thread", record.threadName);
        values.put("type", record.type);
        values.put("message", record.message);
        values.put("stack", record.stack);
        values.put("time", record.time);
        long id = db.insert("records", null, values);
        db.execSQL("DELETE FROM records WHERE id NOT IN "
            + "(SELECT id FROM records ORDER BY id DESC LIMIT " + RECORD_LIMIT + ")");
        return id;
    }

    public void touchScope(String packageName) {
        if (packageName == null) {
            return;
        }
        SQLiteDatabase db = mHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            Cursor cursor = db.rawQuery("SELECT count FROM scopes WHERE package=?", new String[]{packageName});
            try {
                if (cursor.moveToFirst()) {
                    ContentValues values = new ContentValues();
                    values.put("last_seen", System.currentTimeMillis());
                    values.put("count", cursor.getInt(0) + 1);
                    db.update("scopes", values, "package=?", new String[]{packageName});
                } else {
                    ContentValues values = new ContentValues();
                    values.put("package", packageName);
                    values.put("last_seen", System.currentTimeMillis());
                    values.put("count", 1);
                    db.insert("scopes", null, values);
                }
            } finally {
                cursor.close();
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public List<CrashRecord> getRecords(int limit, String filter) {
        return getRecords(limit, filter, null);
    }

    public List<CrashRecord> getRecords(int limit, String filter, String packageName) {
        List<CrashRecord> result = new ArrayList<CrashRecord>();
        StringBuilder where = new StringBuilder();
        List<String> args = new ArrayList<String>();
        String typeSelection = typeSelection(filter);
        if (typeSelection != null) {
            where.append(typeSelection);
        }
        if (packageName != null && packageName.length() > 0) {
            if (where.length() > 0) {
                where.append(" AND ");
            }
            where.append("package=?");
            args.add(packageName);
        }
        SQLiteDatabase db = mHelper.getReadableDatabase();
        Cursor cursor = db.query("records", null,
            where.length() == 0 ? null : where.toString(),
            args.isEmpty() ? null : args.toArray(new String[0]),
            null, null, "time DESC", String.valueOf(limit));
        try {
            while (cursor.moveToNext()) {
                CrashRecord record = new CrashRecord();
                record.id = cursor.getLong(cursor.getColumnIndexOrThrow("id"));
                record.packageName = cursor.getString(cursor.getColumnIndexOrThrow("package"));
                record.processName = cursor.getString(cursor.getColumnIndexOrThrow("process"));
                record.threadName = cursor.getString(cursor.getColumnIndexOrThrow("thread"));
                record.type = cursor.getString(cursor.getColumnIndexOrThrow("type"));
                record.message = cursor.getString(cursor.getColumnIndexOrThrow("message"));
                record.stack = cursor.getString(cursor.getColumnIndexOrThrow("stack"));
                record.time = cursor.getLong(cursor.getColumnIndexOrThrow("time"));
                result.add(record);
            }
        } finally {
            cursor.close();
        }
        return result;
    }

    private static String typeSelection(String filter) {
        if (filter == null || "all".equals(filter)) {
            return null;
        }
        if ("crash".equals(filter)) {
            return "type='" + GuardType.CRASH + "'";
        }
        if ("startup".equals(filter)) {
            return "type='" + GuardType.STARTUP + "'";
        }
        if ("thread".equals(filter)) {
            return "type='" + GuardType.THREAD + "'";
        }
        if ("native".equals(filter)) {
            return "type='" + GuardType.NATIVE + "'";
        }
        if ("exit".equals(filter)) {
            return "type='" + GuardType.EXIT + "'";
        }
        if ("ui".equals(filter)) {
            return "type='" + GuardType.UI_EXIT + "'";
        }
        if ("looper".equals(filter)) {
            return "type='" + GuardType.LOOPER_QUIT + "'";
        }
        if ("other".equals(filter)) {
            return "type NOT IN ('" + GuardType.CRASH + "','" + GuardType.STARTUP + "','"
                + GuardType.THREAD + "','" + GuardType.NATIVE + "','" + GuardType.EXIT
                + "','" + GuardType.UI_EXIT + "','" + GuardType.LOOPER_QUIT + "')";
        }
        return null;
    }

    public List<AppSummary> getInterceptedApps() {
        List<AppSummary> result = new ArrayList<AppSummary>();
        SQLiteDatabase db = mHelper.getReadableDatabase();
        Cursor cursor = db.rawQuery(
            "SELECT package, COUNT(*) AS total, MAX(time) AS last_time,"
                + " SUM(CASE WHEN type='CRASH' THEN 1 ELSE 0 END) AS crash_count,"
                + " SUM(CASE WHEN type='STARTUP' THEN 1 ELSE 0 END) AS startup_count,"
                + " SUM(CASE WHEN type='THREAD' THEN 1 ELSE 0 END) AS thread_count,"
                + " SUM(CASE WHEN type='NATIVE' THEN 1 ELSE 0 END) AS native_count,"
                + " SUM(CASE WHEN type='EXIT' THEN 1 ELSE 0 END) AS exit_count,"
                + " SUM(CASE WHEN type='UI_EXIT' THEN 1 ELSE 0 END) AS ui_exit_count,"
                + " SUM(CASE WHEN type='LOOPER_QUIT' THEN 1 ELSE 0 END) AS looper_count"
                + " FROM records GROUP BY package", null);
        try {
            while (cursor.moveToNext()) {
                AppSummary app = new AppSummary();
                app.packageName = cursor.getString(0);
                app.total = cursor.getInt(1);
                app.lastTime = cursor.getLong(2);
                app.crashCount = cursor.getInt(3);
                app.startupCount = cursor.getInt(4);
                app.threadCount = cursor.getInt(5);
                app.nativeCount = cursor.getInt(6);
                app.exitCount = cursor.getInt(7);
                app.uiExitCount = cursor.getInt(8);
                app.looperCount = cursor.getInt(9);
                app.otherCount = Math.max(0, app.total - app.crashCount - app.startupCount
                    - app.threadCount - app.nativeCount - app.exitCount - app.uiExitCount
                    - app.looperCount);
                result.add(app);
            }
        } finally {
            cursor.close();
        }
        return result;
    }

    public List<ScopeInfo> getScopes() {
        List<ScopeInfo> result = new ArrayList<ScopeInfo>();
        SQLiteDatabase db = mHelper.getReadableDatabase();
        Cursor cursor = db.query("scopes", new String[]{"package", "last_seen", "count"},
            null, null, null, null, "last_seen DESC");
        try {
            while (cursor.moveToNext()) {
                result.add(new ScopeInfo(cursor.getString(0), cursor.getLong(1), cursor.getInt(2)));
            }
        } finally {
            cursor.close();
        }
        return result;
    }

    public void clearRecords() {
        SQLiteDatabase db = mHelper.getWritableDatabase();
        db.delete("records", null, null);
    }

    public void upsertContainer(ContainerApp app) {
        SQLiteDatabase db = mHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("package", app.packageName);
        values.put("label", app.label);
        values.put("version_name", app.versionName);
        values.put("version_code", app.versionCode);
        values.put("launcher", app.launcherActivity);
        values.put("application_class", app.applicationClass);
        values.put("apk", app.apkPath);
        values.put("data_dir", app.dataDir);
        values.put("native_dir", app.nativeLibDir);
        values.put("icon", app.iconPath);
        values.put("imported", app.importedTime);
        values.put("last_launch", app.lastLaunchTime);
        values.put("launch_count", app.launchCount);
        values.put("min_sdk", app.minSdk);
        values.put("target_sdk", app.targetSdk);
        values.put("app_theme", app.applicationTheme);
        values.put("activity_count", app.activityCount);
        values.put("permission_count", app.permissionCount);
        values.put("permissions", app.permissions);
        values.put("abi", app.abi);
        values.put("has_native", app.hasNativeLibs ? 1 : 0);
        db.insertWithOnConflict("containers", null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public List<ContainerApp> getContainers() {
        List<ContainerApp> result = new ArrayList<ContainerApp>();
        SQLiteDatabase db = mHelper.getReadableDatabase();
        Cursor cursor = db.query("containers", null, null, null, null, null,
            "imported DESC");
        try {
            while (cursor.moveToNext()) {
                result.add(readContainer(cursor));
            }
        } finally {
            cursor.close();
        }
        return result;
    }

    public ContainerApp getContainer(String packageName) {
        if (packageName == null) {
            return null;
        }
        SQLiteDatabase db = mHelper.getReadableDatabase();
        Cursor cursor = db.query("containers", null, "package=?",
            new String[]{packageName}, null, null, null, "1");
        try {
            if (cursor.moveToFirst()) {
                return readContainer(cursor);
            }
        } finally {
            cursor.close();
        }
        return null;
    }

    public void deleteContainer(String packageName) {
        if (packageName == null) {
            return;
        }
        SQLiteDatabase db = mHelper.getWritableDatabase();
        db.delete("containers", "package=?", new String[]{packageName});
        db.delete("records", "package=?", new String[]{packageName});
    }

    public void touchContainerLaunch(String packageName) {
        if (packageName == null) {
            return;
        }
        SQLiteDatabase db = mHelper.getWritableDatabase();
        db.execSQL("UPDATE containers SET last_launch=?, launch_count=launch_count+1 "
            + "WHERE package=?", new Object[]{System.currentTimeMillis(), packageName});
    }

    public int getCrashCount(String packageName) {
        if (packageName == null) {
            return 0;
        }
        SQLiteDatabase db = mHelper.getReadableDatabase();
        Cursor cursor = db.rawQuery(
            "SELECT COUNT(*) FROM records WHERE package=? AND type IN (?,?,?)",
            new String[]{packageName, GuardType.CRASH, GuardType.STARTUP, GuardType.THREAD});
        try {
            if (cursor.moveToFirst()) {
                return cursor.getInt(0);
            }
        } finally {
            cursor.close();
        }
        return 0;
    }

    public int getContainerCount() {
        SQLiteDatabase db = mHelper.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT COUNT(*) FROM containers", null);
        try {
            if (cursor.moveToFirst()) {
                return cursor.getInt(0);
            }
        } finally {
            cursor.close();
        }
        return 0;
    }

    private static ContainerApp readContainer(Cursor cursor) {
        ContainerApp app = new ContainerApp();
        app.packageName = cursor.getString(cursor.getColumnIndexOrThrow("package"));
        app.label = cursor.getString(cursor.getColumnIndexOrThrow("label"));
        app.versionName = cursor.getString(cursor.getColumnIndexOrThrow("version_name"));
        app.versionCode = cursor.getLong(cursor.getColumnIndexOrThrow("version_code"));
        app.launcherActivity = cursor.getString(cursor.getColumnIndexOrThrow("launcher"));
        app.applicationClass = cursor.getString(cursor.getColumnIndexOrThrow("application_class"));
        app.apkPath = cursor.getString(cursor.getColumnIndexOrThrow("apk"));
        app.dataDir = cursor.getString(cursor.getColumnIndexOrThrow("data_dir"));
        app.nativeLibDir = cursor.getString(cursor.getColumnIndexOrThrow("native_dir"));
        app.iconPath = cursor.getString(cursor.getColumnIndexOrThrow("icon"));
        app.importedTime = cursor.getLong(cursor.getColumnIndexOrThrow("imported"));
        app.lastLaunchTime = cursor.getLong(cursor.getColumnIndexOrThrow("last_launch"));
        app.launchCount = cursor.getInt(cursor.getColumnIndexOrThrow("launch_count"));
        app.minSdk = cursor.getInt(cursor.getColumnIndexOrThrow("min_sdk"));
        app.targetSdk = cursor.getInt(cursor.getColumnIndexOrThrow("target_sdk"));
        app.applicationTheme = cursor.getInt(cursor.getColumnIndexOrThrow("app_theme"));
        app.activityCount = cursor.getInt(cursor.getColumnIndexOrThrow("activity_count"));
        app.permissionCount = cursor.getInt(cursor.getColumnIndexOrThrow("permission_count"));
        app.permissions = cursor.getString(cursor.getColumnIndexOrThrow("permissions"));
        app.abi = cursor.getString(cursor.getColumnIndexOrThrow("abi"));
        app.hasNativeLibs = cursor.getInt(cursor.getColumnIndexOrThrow("has_native")) != 0;
        return app;
    }

    public Stats getStats() {
        Stats stats = new Stats();
        SQLiteDatabase db = mHelper.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT COUNT(*) FROM records", null);
        try {
            if (cursor.moveToFirst()) {
                stats.total = cursor.getInt(0);
            }
        } finally {
            cursor.close();
        }
        cursor = db.rawQuery("SELECT COUNT(*) FROM records WHERE time>=?",
            new String[]{String.valueOf(startOfToday())});
        try {
            if (cursor.moveToFirst()) {
                stats.today = cursor.getInt(0);
            }
        } finally {
            cursor.close();
        }
        cursor = db.rawQuery("SELECT COUNT(*) FROM scopes", null);
        try {
            if (cursor.moveToFirst()) {
                stats.apps = cursor.getInt(0);
            }
        } finally {
            cursor.close();
        }
        cursor = db.rawQuery("SELECT MAX(time) FROM records", null);
        try {
            if (cursor.moveToFirst()) {
                stats.lastTime = cursor.getLong(0);
            }
        } finally {
            cursor.close();
        }
        return stats;
    }

    private static long startOfToday() {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTimeInMillis();
    }

    public boolean isEnabled() {
        return mPrefs.getBoolean("enabled", true);
    }

    public void setEnabled(boolean enabled) {
        mPrefs.edit().putBoolean("enabled", enabled).commit();
    }

    public boolean isInterceptExit() {
        return mPrefs.getBoolean("intercept_exit", true);
    }

    public void setInterceptExit(boolean value) {
        mPrefs.edit().putBoolean("intercept_exit", value).commit();
    }

    public boolean isInterceptAll() {
        return mPrefs.getBoolean("intercept_all", true);
    }

    public void setInterceptAll(boolean value) {
        mPrefs.edit().putBoolean("intercept_all", value).commit();
    }

    public boolean isInterceptUiExit() {
        return mPrefs.getBoolean("intercept_ui_exit", true);
    }

    public void setInterceptUiExit(boolean value) {
        mPrefs.edit().putBoolean("intercept_ui_exit", value).commit();
    }

    public boolean isInterceptLooperQuit() {
        return mPrefs.getBoolean("intercept_looper_quit", true);
    }

    public void setInterceptLooperQuit(boolean value) {
        mPrefs.edit().putBoolean("intercept_looper_quit", value).commit();
    }

    public boolean isNativeRecovery() {
        return mPrefs.getBoolean("native_recovery", false);
    }

    public void setNativeRecovery(boolean value) {
        mPrefs.edit().putBoolean("native_recovery", value).commit();
    }

    public boolean isNotifyEnabled() {
        return mPrefs.getBoolean("notify_enabled", true);
    }

    public void setNotifyEnabled(boolean value) {
        mPrefs.edit().putBoolean("notify_enabled", value).commit();
    }

    public long getLastUpdateCheck() {
        return mPrefs.getLong("last_update_check", 0L);
    }

    public void setLastUpdateCheck(long value) {
        mPrefs.edit().putLong("last_update_check", value).commit();
    }

    public boolean isDisabled(String packageName) {
        return getDisabledPackages().contains(packageName);
    }

    public void setDisabled(String packageName, boolean disabled) {
        Set<String> packages = getDisabledPackages();
        if (disabled) {
            packages.add(packageName);
        } else {
            packages.remove(packageName);
        }
        mPrefs.edit().putStringSet("disabled_packages", packages).commit();
    }

    public Set<String> getDisabledPackages() {
        return new HashSet<String>(mPrefs.getStringSet("disabled_packages", new HashSet<String>()));
    }

    private static final class Helper extends SQLiteOpenHelper {
        Helper(Context context) {
            super(context, DB_NAME, null, DB_VERSION);
        }

        @Override
        public void onCreate(SQLiteDatabase db) {
            db.execSQL("CREATE TABLE records ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "package TEXT NOT NULL,"
                + "process TEXT,"
                + "thread TEXT,"
                + "type TEXT,"
                + "message TEXT,"
                + "stack TEXT,"
                + "time INTEGER)");
            db.execSQL("CREATE INDEX idx_records_time ON records(time DESC)");
            db.execSQL("CREATE TABLE scopes ("
                + "package TEXT PRIMARY KEY,"
                + "last_seen INTEGER,"
                + "count INTEGER)");
            createContainers(db);
        }

        @Override
        public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
            if (oldVersion < 2) {
                createContainers(db);
            }
        }

        private static void createContainers(SQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS containers ("
                + "package TEXT PRIMARY KEY,"
                + "label TEXT,"
                + "version_name TEXT,"
                + "version_code INTEGER,"
                + "launcher TEXT,"
                + "application_class TEXT,"
                + "apk TEXT,"
                + "data_dir TEXT,"
                + "native_dir TEXT,"
                + "icon TEXT,"
                + "imported INTEGER,"
                + "last_launch INTEGER,"
                + "launch_count INTEGER,"
                + "min_sdk INTEGER,"
                + "target_sdk INTEGER,"
                + "app_theme INTEGER,"
                + "activity_count INTEGER,"
                + "permission_count INTEGER,"
                + "permissions TEXT,"
                + "abi TEXT,"
                + "has_native INTEGER)");
        }
    }
}
