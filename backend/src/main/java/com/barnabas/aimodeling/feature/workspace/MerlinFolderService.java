package com.barnabas.aimodeling.feature.workspace;

import com.barnabas.aimodeling.platform.merlin.MerlinRestExecutor;
import com.barnabas.aimodeling.platform.merlin.config.MerlinProperties;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContext;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Service
public class MerlinFolderService {

    private final RestClient defaultRestClient;
    private final MerlinProperties properties;
    private final MerlinRestExecutor restExecutor;

    public MerlinFolderService(@Qualifier("defaultRestClient") RestClient defaultRestClient,
                               MerlinProperties properties,
                               MerlinRestExecutor restExecutor) {
        this.defaultRestClient = defaultRestClient;
        this.properties = properties;
        this.restExecutor = restExecutor;
    }

    private MerlinContext ctx() {
        return MerlinContextHolder.get();
    }

    public void createFolder(String location) {
        String createFolderUri = properties.getBaseUrl() + "/secure/workspace/editing/" + ctx().getWorkspaceId()
                + "/createFolder";

        Map<String, String> payload = Map.of(
                "location", location
        );

        restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.post()
                    .uri(createFolderUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toEntity(String.class);
        });
    }

    public void deleteFolder(String location) {
        String deleteFolderUri = properties.getBaseUrl() + "/secure/workspace/editing/" + ctx().getWorkspaceId()
                + "/deleteFolder";

        Map<String, String> payload = Map.of(
                "location", location
        );

        restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.post()
                    .uri(deleteFolderUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toEntity(String.class);
        });
    }

    public void moveFolder(String sourceLocation, String destinationLocation) {
        String moveFolderUri = properties.getBaseUrl() + "/secure/workspace/editing/" + ctx().getWorkspaceId()
                + "/moveFolder";

        Map<String, String> payload = Map.of(
                "sourceLocation", sourceLocation,
                "destinationLocation", destinationLocation
        );

        restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.post()
                    .uri(moveFolderUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toEntity(String.class);
        });
    }
}
