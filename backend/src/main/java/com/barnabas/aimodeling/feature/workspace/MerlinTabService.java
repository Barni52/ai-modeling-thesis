package com.barnabas.aimodeling.feature.workspace;

import com.barnabas.aimodeling.model.workspace.WorkspaceTabsResponse;
import com.barnabas.aimodeling.platform.merlin.MerlinRestExecutor;
import com.barnabas.aimodeling.platform.merlin.config.MerlinProperties;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContext;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class MerlinTabService {

    private final RestClient defaultRestClient;
    private final MerlinProperties properties;
    private final MerlinRestExecutor restExecutor;

    public MerlinTabService(@Qualifier("defaultRestClient") RestClient defaultRestClient,
                            MerlinProperties properties,
                            MerlinRestExecutor restExecutor) {
        this.defaultRestClient = defaultRestClient;
        this.properties = properties;
        this.restExecutor = restExecutor;
    }

    private MerlinContext ctx() {
        return MerlinContextHolder.get();
    }

    public void fetchTab() {
        String tabsUri =
                properties.getBaseUrl() + "/secure/workspace/" + ctx().entityUrlSegment() + "/"
                        + ctx().getWorkspaceId() + "/" + ctx().getEditingId() + "/tabs";

        WorkspaceTabsResponse tabsResponse = restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.get()
                    .uri(tabsUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .retrieve()
                    .body(WorkspaceTabsResponse.class);
        });

        assert tabsResponse != null;
        ctx().setTabId(tabsResponse.tabs().getFirst().id());
    }
}
