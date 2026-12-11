package com.barnabas.aimodeling.platform.merlin;

import com.barnabas.aimodeling.platform.merlin.auth.MerlinTokenRegistry;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContext;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import com.barnabas.aimodeling.platform.sse.ProgressEvent;
import com.barnabas.aimodeling.platform.sse.ProgressPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;

import java.util.Objects;
import java.util.function.Supplier;

@Component
public class MerlinRestExecutor {

    private static final Logger log = LoggerFactory.getLogger(MerlinRestExecutor.class);
    private static final long REFRESH_WAIT_MS = 5_000L;
    private static final long POLL_INTERVAL_MS = 100L;

    private final MerlinTokenRegistry tokenRegistry;
    private final ProgressPublisher publisher;

    public MerlinRestExecutor(MerlinTokenRegistry tokenRegistry, ProgressPublisher publisher) {
        this.tokenRegistry = tokenRegistry;
        this.publisher = publisher;
    }

    public <T> T execute(Supplier<T> call) {
        MerlinContext ctx = MerlinContextHolder.get();
        try {
            return call.get();
        } catch (HttpClientErrorException.Unauthorized e) {
            String staleToken = ctx.getToken();
            publisher.publish(ctx.getTokenSourceWorkspaceId(), ProgressEvent.of("auth.tokenStale", null));
            long deadline = System.currentTimeMillis() + REFRESH_WAIT_MS;
            while (System.currentTimeMillis() < deadline) {
                String refreshed = tokenRegistry.get(ctx.getTokenSourceWorkspaceId());
                if (refreshed != null && !Objects.equals(staleToken, refreshed)) {
                    log.info("Auth token refreshed during Merlin call; retrying once");
                    ctx.setToken(refreshed);
                    return call.get();
                }
                try {
                    Thread.sleep(POLL_INTERVAL_MS);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
            log.warn("Token refresh did not arrive within {}ms; failing Merlin call", REFRESH_WAIT_MS);
            throw e;
        }
    }
}
