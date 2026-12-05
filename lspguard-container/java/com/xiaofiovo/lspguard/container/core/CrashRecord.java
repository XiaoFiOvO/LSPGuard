package com.xiaofiovo.lspguard.container.core;

public final class CrashRecord {
    public long id;
    public String packageName;
    public String processName;
    public String threadName;
    public String type;
    public String message;
    public String stack;
    public long time;

    public CrashRecord() {
    }

    public CrashRecord(String packageName, String processName, String threadName,
                       String type, String message, String stack, long time) {
        this.packageName = packageName;
        this.processName = processName;
        this.threadName = threadName;
        this.type = type;
        this.message = message;
        this.stack = stack;
        this.time = time;
    }
}
