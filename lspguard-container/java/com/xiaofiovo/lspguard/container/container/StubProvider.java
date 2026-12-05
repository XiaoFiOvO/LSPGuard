package com.xiaofiovo.lspguard.container.container;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;

import com.xiaofiovo.lspguard.container.data.GuardStore;

/**
 * A cheap process-entry provider. ContentProviders are created before Application.onCreate,
 * so installing the hooks here closes the tiny window between process start and the first
 * container activity.
 */
public final class StubProvider extends ContentProvider {

    @Override
    public boolean onCreate() {
        Context context = getContext();
        if (context != null) {
            GuardStore.get(context);
            ContainerManager.get(context);
            ContainerCrashHandler.install(context);
            ContainerHooks.install(context);
        }
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        return null;
    }

    @Override
    public String getType(Uri uri) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection,
                      String[] selectionArgs) {
        return 0;
    }
}
