package com.barnabas.aimodeling.feature.regressiontest;

import com.barnabas.aimodeling.chat.cancel.TurnCancelledException;
import com.barnabas.aimodeling.model.regressiontest.AsyncJobStartResponse;
import com.barnabas.aimodeling.model.regressiontest.AsyncJobStatusResponse;
import com.barnabas.aimodeling.model.regressiontest.RegressionTestRunRequest;
import com.barnabas.aimodeling.model.regressiontest.RegressionTestRunResponse;
import com.barnabas.aimodeling.platform.merlin.MerlinRestExecutor;
import com.barnabas.aimodeling.platform.merlin.config.MerlinProperties;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContext;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
public class MerlinRegressionTestService {

    private static final long POLL_INTERVAL_MS = 1_000L;
    private static final long MAX_WAIT_MS = 120_000L;

    private static final String STATUS_DONE = "DONE";
    private static final String DEFAULT_LOCALE = "en";

    private static final MediaType TEXT_PLAIN_UTF_8 = new MediaType(MediaType.TEXT_PLAIN, StandardCharsets.UTF_8);

    private final RestClient defaultRestClient;
    private final MerlinProperties properties;
    private final MerlinRestExecutor restExecutor;

    public MerlinRegressionTestService(@Qualifier("defaultRestClient") RestClient defaultRestClient,
                                       MerlinProperties properties,
                                       MerlinRestExecutor restExecutor) {
        this.defaultRestClient = defaultRestClient;
        this.properties = properties;
        this.restExecutor = restExecutor;
    }

    private MerlinContext ctx() {
        return MerlinContextHolder.get();
    }

    public String getContent() {
        String uri = contentUri();

        String content = restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.get()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .accept(MediaType.TEXT_PLAIN)
                    .retrieve()
                    .body(String.class);
        });
        return content == null ? "" : content;
    }

    public void updateContent(String content) {
        String uri = contentUri();

        restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.put()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(TEXT_PLAIN_UTF_8)
                    .body(content)
                    .retrieve()
                    .toEntity(String.class);
        });
    }

    public AsyncJobStartResponse startRun(String path, String locale) {
        String uri = runUri() + "/" + locale;

        return restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.post()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new RegressionTestRunRequest(List.of(path)))
                    .retrieve()
                    .body(AsyncJobStartResponse.class);
        });
    }

    public AsyncJobStartResponse publishSandbox() {
        String uri = properties.getBaseUrl() + "/secure/workspace/remotes/" + ctx().getWorkspaceId()
                + "/publishSandbox";

        return restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.post()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .retrieve()
                    .body(AsyncJobStartResponse.class);
        });
    }

    public AsyncJobStatusResponse getStatus(String pollingUrl) {
        String uri = resolveCoreUrl(pollingUrl);

        return restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.get()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .retrieve()
                    .body(AsyncJobStatusResponse.class);
        });
    }

    public RegressionTestRunResponse fetchResults(String jobId) {
        String uri = runUri() + "/" + jobId;

        return restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.get()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .retrieve()
                    .body(RegressionTestRunResponse.class);
        });
    }

    public void publishSandboxAndWait() {
        awaitJobDone(publishSandbox(), "Publish sandbox");
    }

    public RegressionTestRunResponse runAndWait(String path) {
        publishSandboxAndWait();
        AsyncJobStartResponse start = startRun(path, DEFAULT_LOCALE);
        awaitJobDone(start, "Regression test");
        return fetchResults(start.jobId());
    }

    private void awaitJobDone(AsyncJobStartResponse start, String jobName) {
        if (start == null || start.jobId() == null || start.pollingUrl() == null) {
            throw new IllegalStateException(jobName + " did not return a jobId and pollingUrl");
        }

        long deadline = System.currentTimeMillis() + MAX_WAIT_MS;
        while (System.currentTimeMillis() < deadline) {
            if (ctx().isCancelled()) {
                throw new TurnCancelledException(ctx().getWorkspaceId());
            }
            AsyncJobStatusResponse status = getStatus(start.pollingUrl());
            if (status != null && STATUS_DONE.equals(status.status())) {
                return;
            }
            sleep(POLL_INTERVAL_MS);
        }
        throw new IllegalStateException(
                jobName + " job " + start.jobId() + " did not finish within " + (MAX_WAIT_MS / 1000) + "s");
    }

    private String contentUri() {
        return properties.getBaseUrl()
                + "/secure/workspace/regressiontests/"
                + ctx().getWorkspaceId()
                + "/" + ctx().getEditingId();
    }

    private String runUri() {
        return properties.getBaseUrl()
                + "/secure/regressiontests/"
                + ctx().getWorkspaceId()
                + "/regressiontests";
    }

    private String resolveCoreUrl(String url) {
        if (url.startsWith("http://") || url.startsWith("https://")) {
            return url;
        }
        if (url.startsWith("/")) {
            String base = properties.getBaseUrl();
            int restIdx = base.indexOf("/rest");
            String hostAndContext = restIdx > 0 ? base.substring(0, restIdx) : base;
            return hostAndContext + url;
        }
        return properties.getBaseUrl() + "/" + url;
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Regression test polling was interrupted", e);
        }
    }
}
