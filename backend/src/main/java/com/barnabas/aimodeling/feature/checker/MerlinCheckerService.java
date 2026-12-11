package com.barnabas.aimodeling.feature.checker;

import com.barnabas.aimodeling.chat.cancel.TurnCancelledException;
import com.barnabas.aimodeling.model.checker.CheckerJobResponse;
import com.barnabas.aimodeling.model.checker.CheckerRunRequest;
import com.barnabas.aimodeling.model.checker.CheckerStartResponse;
import com.barnabas.aimodeling.platform.merlin.MerlinRestExecutor;
import com.barnabas.aimodeling.platform.merlin.config.MerlinProperties;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContext;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class MerlinCheckerService {

    private static final long POLL_INTERVAL_MS = 1_000L;
    private static final long MAX_WAIT_MS = 120_000L;

    private static final String STATE_FINISHED = "FINISHED";
    private static final String STATE_CRASHED = "CRASHED";

    private final RestClient defaultRestClient;
    private final MerlinProperties properties;
    private final MerlinRestExecutor restExecutor;

    public MerlinCheckerService(@Qualifier("defaultRestClient") RestClient defaultRestClient,
                                MerlinProperties properties,
                                MerlinRestExecutor restExecutor) {
        this.defaultRestClient = defaultRestClient;
        this.properties = properties;
        this.restExecutor = restExecutor;
    }

    private MerlinContext ctx() {
        return MerlinContextHolder.get();
    }

    public String startCheck(String locale) {
        String uri = checkUri();

        CheckerStartResponse response = restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.post()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new CheckerRunRequest(locale))
                    .retrieve()
                    .body(CheckerStartResponse.class);
        });

        if (response == null || response.jobId() == null) {
            throw new IllegalStateException("Workspace checker did not return a jobId");
        }
        return response.jobId();
    }

    public CheckerJobResponse getJob(String jobId) {
        String uri = checkUri() + "/" + jobId;

        return restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.get()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .retrieve()
                    .body(CheckerJobResponse.class);
        });
    }

    public CheckerJobResponse runCheckersAndWait(String locale) {
        String jobId = startCheck(locale);

        long deadline = System.currentTimeMillis() + MAX_WAIT_MS;
        while (System.currentTimeMillis() < deadline) {
            if (ctx().isCancelled()) {
                throw new TurnCancelledException(ctx().getWorkspaceId());
            }
            CheckerJobResponse job = getJob(jobId);
            String state = job == null ? null : job.state();
            if (STATE_FINISHED.equals(state)) {
                return job;
            }
            if (STATE_CRASHED.equals(state)) {
                throw new IllegalStateException("Workspace checker job " + jobId + " ended in state CRASHED");
            }
            sleep(POLL_INTERVAL_MS);
        }
        throw new IllegalStateException(
                "Workspace checker job " + jobId + " did not finish within " + (MAX_WAIT_MS / 1000) + "s");
    }

    private String checkUri() {
        return properties.getBaseUrl()
                + "/secure/workspace/checkers/check/"
                + ctx().getWorkspaceId();
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Workspace checker polling was interrupted", e);
        }
    }
}
