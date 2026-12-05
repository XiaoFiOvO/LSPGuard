package com.xiaofiovo.lspguard.container.core;

public final class GuardType {

    public static final String CRASH = "CRASH";
    public static final String STARTUP = "STARTUP";
    public static final String THREAD = "THREAD";
    public static final String NATIVE = "NATIVE";
    public static final String EXIT = "EXIT";
    public static final String UI_EXIT = "UI_EXIT";
    public static final String LOOPER_QUIT = "LOOPER_QUIT";

    private GuardType() {
    }

    public static boolean isCrashLike(String type) {
        return CRASH.equals(type) || STARTUP.equals(type)
            || THREAD.equals(type) || NATIVE.equals(type);
    }

    public static boolean isExit(String type) {
        return EXIT.equals(type) || UI_EXIT.equals(type) || LOOPER_QUIT.equals(type);
    }

    public static boolean isKnown(String type) {
        return isCrashLike(type) || isExit(type);
    }
}
