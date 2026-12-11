package com.barnabas.aimodeling.feature.workspace;

import com.barnabas.aimodeling.model.workspace.RemoteWorkspaceEntry;
import com.barnabas.aimodeling.model.workspace.RemoteWorkspacesResponse;
import com.barnabas.aimodeling.platform.merlin.MerlinRestExecutor;
import com.barnabas.aimodeling.platform.merlin.config.MerlinProperties;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContext;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;

@Service
public class MerlinRemoteWorkspaceService {

    private final RestClient defaultRestClient;
    private final MerlinProperties properties;
    private final MerlinRestExecutor restExecutor;

    public MerlinRemoteWorkspaceService(@Qualifier("defaultRestClient") RestClient defaultRestClient,
                                        MerlinProperties properties,
                                        MerlinRestExecutor restExecutor) {
        this.defaultRestClient = defaultRestClient;
        this.properties = properties;
        this.restExecutor = restExecutor;
    }

    private MerlinContext ctx() {
        return MerlinContextHolder.get();
    }

    public List<RemoteWorkspaceEntry> fetchWorkspaces() {
        String listUri = properties.getBaseUrl() + "/secure/workspace/remotes";

        RemoteWorkspacesResponse response = restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.get()
                    .uri(listUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .retrieve()
                    .body(RemoteWorkspacesResponse.class);
        });
        if (response == null || response.workspaces() == null) {
            return List.of();
        }
        return response.workspaces();
    }
}
