package com.barnabas.aimodeling.platform.sse;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

@Service
public class SseChannelRegistry implements ProgressPublisher {

    private static final Logger log = LoggerFactory.getLogger(SseChannelRegistry.class);
    private static final long DEFAULT_TIMEOUT_MS = Long.MAX_VALUE;
    private static final long HEARTBEAT_INTERVAL_MS = 15_000L;

    private final Map<String, CopyOnWriteArraySet<SseEmitter>> channels = new ConcurrentHashMap<>();
    private final Map<String, ReentrantLock> channelLocks = new ConcurrentHashMap<>();

    private ReentrantLock lockFor(String channelId) {
        return channelLocks.computeIfAbsent(channelId, k -> new ReentrantLock());
    }

    private final ScheduledExecutorService heartbeat = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "sse-heartbeat");
        t.setDaemon(true);
        return t;
    });

    @PostConstruct
    void startHeartbeat() {
        heartbeat.scheduleAtFixedRate(
                this::sendHeartbeats,
                HEARTBEAT_INTERVAL_MS,
                HEARTBEAT_INTERVAL_MS,
                TimeUnit.MILLISECONDS);
    }

    @PreDestroy
    void shutdown() {
        heartbeat.shutdownNow();
        for (Set<SseEmitter> set : channels.values()) {
            for (SseEmitter e : set) {
                try {
                    e.complete();
                } catch (Exception ignore) {
                }
            }
        }
        channels.clear();
    }

    public SseEmitter subscribe(String channelId) {
        SseEmitter emitter = new SseEmitter(DEFAULT_TIMEOUT_MS);
        channels.computeIfAbsent(channelId, k -> new CopyOnWriteArraySet<>()).add(emitter);
        emitter.onCompletion(() -> remove(channelId, emitter));
        emitter.onTimeout(() -> {
            try {
                emitter.complete();
            } catch (Exception ignore) {
            }
            remove(channelId, emitter);
        });
        emitter.onError(t -> remove(channelId, emitter));
        try {
            emitter.send(SseEmitter.event()
                    .name("connected")
                    .data(ProgressEvent.of("connected", "stream open", Map.of("channelId", channelId))));
        } catch (IOException ex) {
            remove(channelId, emitter);
            try {
                emitter.completeWithError(ex);
            } catch (Exception ignore) {
            }
        }
        return emitter;
    }

    @Override
    public void publish(String channelId, ProgressEvent event) {
        if (channelId == null) {
            return;
        }
        ReentrantLock lock = lockFor(channelId);
        lock.lock();
        try {
            Set<SseEmitter> set = channels.get(channelId);
            if (set == null || set.isEmpty()) {
                return;
            }
            for (SseEmitter e : set) {
                try {
                    e.send(SseEmitter.event().name(event.type()).data(event));
                } catch (Exception ex) {
                    remove(channelId, e);
                    try {
                        e.completeWithError(ex);
                    } catch (Exception ignore) {
                    }
                }
            }
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void complete(String channelId) {
        if (channelId == null) {
            return;
        }
        ReentrantLock lock = lockFor(channelId);
        lock.lock();
        try {
            Set<SseEmitter> set = channels.remove(channelId);
            if (set == null) {
                return;
            }
            for (SseEmitter e : set) {
                try {
                    e.complete();
                } catch (Exception ignore) {
                }
            }
        } finally {
            lock.unlock();
            channelLocks.remove(channelId);
        }
    }

    @Override
    public void error(String channelId, Throwable t) {
        if (channelId == null) {
            return;
        }
        ReentrantLock lock = lockFor(channelId);
        lock.lock();
        try {
            Set<SseEmitter> set = channels.remove(channelId);
            if (set == null) {
                return;
            }
            for (SseEmitter e : set) {
                try {
                    e.completeWithError(t);
                } catch (Exception ignore) {
                }
            }
        } finally {
            lock.unlock();
            channelLocks.remove(channelId);
        }
    }

    private void remove(String channelId, SseEmitter emitter) {
        Set<SseEmitter> set = channels.get(channelId);
        if (set != null) {
            set.remove(emitter);
        }
    }

    private void sendHeartbeats() {
        for (Map.Entry<String, CopyOnWriteArraySet<SseEmitter>> entry : channels.entrySet()) {
            String channelId = entry.getKey();
            for (SseEmitter e : entry.getValue()) {
                try {
                    e.send(SseEmitter.event().comment("keep-alive"));
                } catch (Exception ex) {
                    remove(channelId, e);
                    try {
                        e.completeWithError(ex);
                    } catch (Exception ignore) {
                    }
                }
            }
        }
    }
}
