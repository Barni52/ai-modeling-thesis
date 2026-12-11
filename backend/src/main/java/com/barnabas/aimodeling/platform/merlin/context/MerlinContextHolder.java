package com.barnabas.aimodeling.platform.merlin.context;

public final class MerlinContextHolder {

    private static final ThreadLocal<MerlinContext> CURRENT = new ThreadLocal<>();

    private MerlinContextHolder() {
    }

    public static MerlinContext get() {
        MerlinContext ctx = CURRENT.get();
        if (ctx == null) {
            throw new IllegalStateException("No MerlinContext bound to the current thread");
        }
        return ctx;
    }

    public static void set(MerlinContext ctx) {
        CURRENT.set(ctx);
    }

    public static void clear() {
        CURRENT.remove();
    }
}
