package com.xiaofiovo.lspguard.container.core;

public final class ScopeInfo {
    public String packageName;
    public long lastSeen;
    public int count;

    public ScopeInfo(String packageName, long lastSeen, int count) {
        this.packageName = packageName;
        this.lastSeen = lastSeen;
        this.count = count;
    }
}
