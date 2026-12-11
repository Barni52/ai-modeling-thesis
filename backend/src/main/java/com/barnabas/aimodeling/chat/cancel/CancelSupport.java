package com.barnabas.aimodeling.chat.cancel;

import java.io.InterruptedIOException;

public final class CancelSupport {

    private CancelSupport() {
    }

    public static boolean isCancellation(Throwable t) {
        Throwable current = t;
        int guard = 0;
        while (current != null && guard < 32) {
            if (current instanceof TurnCancelledException
                    || current instanceof InterruptedException
                    || current instanceof InterruptedIOException) {
                return true;
            }
            current = current.getCause();
            guard++;
        }
        return false;
    }
}
