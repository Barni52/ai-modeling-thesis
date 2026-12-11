package com.barnabas.aimodeling.feature.config;

import com.barnabas.aimodeling.model.config.TenantConfigLocalesResponse;
import com.barnabas.aimodeling.model.config.TenantConfigPagesResponse;
import com.barnabas.aimodeling.platform.merlin.MerlinRestExecutor;
import com.barnabas.aimodeling.platform.merlin.config.MerlinProperties;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContext;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class MerlinTenantConfigService {

    private final RestClient defaultRestClient;
    private final MerlinProperties properties;
    private final MerlinRestExecutor restExecutor;

    public MerlinTenantConfigService(@Qualifier("defaultRestClient") RestClient defaultRestClient,
                                     MerlinProperties properties,
                                     MerlinRestExecutor restExecutor) {
        this.defaultRestClient = defaultRestClient;
        this.properties = properties;
        this.restExecutor = restExecutor;
    }

    private MerlinContext ctx() {
        return MerlinContextHolder.get();
    }

    public TenantConfigPagesResponse getPages(String uiLocale) {
        String uri = properties.getBaseUrl() + "/secure/workspace/tenantconfig/pages/" + uiLocale;
        return restExecutor.execute(() -> get(uri).body(TenantConfigPagesResponse.class));
    }

    public JsonNode getSchema(String pageId) {
        String uri = properties.getBaseUrl() + "/secure/workspace/tenantconfig/pages/" + pageId + "/schema";
        return restExecutor.execute(() -> get(uri).body(JsonNode.class));
    }

    public JsonNode getTranslations(String pageId, String uiLocale) {
        String uri = properties.getBaseUrl() + "/secure/workspace/tenantconfig/pages/" + pageId + "/translations/"
                + uiLocale;
        return restExecutor.execute(() -> get(uri).body(JsonNode.class));
    }

    public TenantConfigLocalesResponse getMasterLocales() {
        String uri = properties.getBaseUrl() + "/secure/workspace/tenantconfig/locales";
        return restExecutor.execute(() -> get(uri).body(TenantConfigLocalesResponse.class));
    }

    public JsonNode getData(String pageId) {
        String uri = dataUri(pageId);
        return restExecutor.execute(() -> get(uri).body(JsonNode.class));
    }

    public void patchData(String pageId, JsonNode delta) {
        String uri = dataUri(pageId);
        restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.patch()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(delta)
                    .retrieve()
                    .toEntity(String.class);
        });
    }

    private RestClient.ResponseSpec get(String uri) {
        String token = ctx().getToken();
        return defaultRestClient.get()
                .uri(uri)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("clientkey", "MMODEL")
                .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                .retrieve();
    }

    private String dataUri(String pageId) {
        return properties.getBaseUrl()
                + "/secure/workspace/tenantconfig/"
                + ctx().getWorkspaceId()
                + "/"
                + ctx().getEditingId()
                + "/"
                + pageId
                + "/data";
    }
}
