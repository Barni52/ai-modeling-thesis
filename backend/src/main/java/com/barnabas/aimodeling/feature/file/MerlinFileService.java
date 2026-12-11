package com.barnabas.aimodeling.feature.file;

import com.barnabas.aimodeling.model.file.EntityType;
import com.barnabas.aimodeling.model.file.FileEntry;
import com.barnabas.aimodeling.model.file.OpenFileResponse;
import com.barnabas.aimodeling.model.workspace.NavigatorElementsResponse;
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
public class MerlinFileService {

    private final RestClient defaultRestClient;
    private final MerlinProperties properties;
    private final MerlinRestExecutor restExecutor;

    public MerlinFileService(@Qualifier("defaultRestClient") RestClient defaultRestClient,
                             MerlinProperties properties,
                             MerlinRestExecutor restExecutor) {
        this.defaultRestClient = defaultRestClient;
        this.properties = properties;
        this.restExecutor = restExecutor;
    }

    private MerlinContext ctx() {
        return MerlinContextHolder.get();
    }

    public void createFile(String location, String fileType) {
        String createFileUri = properties.getBaseUrl() + "/secure/workspace/editing/" + ctx().getWorkspaceId()
                + "/createFile";

        Map<String, String> payload = Map.of(
                "fileType", fileType,
                "location", location
        );

        restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.post()
                    .uri(createFileUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toEntity(String.class);
        });
    }

    public void deleteFile(String location) {
        String deleteFileUri = properties.getBaseUrl() + "/secure/workspace/editing/" + ctx().getWorkspaceId()
                + "/deleteFile";

        Map<String, String> payload = Map.of(
                "location", location
        );

        restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.post()
                    .uri(deleteFileUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toEntity(String.class);
        });
    }

    public void moveFile(String sourceLocation, String destinationLocation) {
        String moveFileUri = properties.getBaseUrl() + "/secure/workspace/editing/" + ctx().getWorkspaceId()
                + "/moveFile";

        Map<String, String> payload = Map.of(
                "sourceLocation", sourceLocation,
                "destinationLocation", destinationLocation
        );

        restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.post()
                    .uri(moveFileUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toEntity(String.class);
        });
    }

    public boolean fileExists(String path) {
        NavigatorElementsResponse elements = getWorkspaceElements();
        if (elements != null && elements.files() != null) {
            for (FileEntry file : elements.files()) {
                if (path.equals(file.path())) {
                    return true;
                }
            }
        }
        return false;
    }

    public void saveFile() {
        String saveUri = properties.getBaseUrl() + "/secure/workspace/editing/" + ctx().getWorkspaceId() + "/"
                + ctx().getEditingId() + "/save";

        restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.put()
                    .uri(saveUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .toEntity(String.class);
        });
    }

    public String openFile(String path) {
        ctx().setEntityType(resolveEntityType(path));

        String openFileUri = properties.getBaseUrl() + "/secure/workspace/editing/" + ctx().getWorkspaceId()
                + "/openFile";

        Map<String, String> payload = Map.of(
                "path", path
        );

        OpenFileResponse openFileResponse = restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.post()
                    .uri(openFileUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(OpenFileResponse.class);
        });
        assert openFileResponse != null;
        ctx().setEditingId(openFileResponse.editingId());
        return openFileResponse.editingId();
    }

    public void closeFile() {
        closeFile(ctx().getEditingId());
    }

    public void closeFile(String editingId) {
        if (editingId == null || editingId.isBlank()) {
            return;
        }
        String closeUri = properties.getBaseUrl() + "/secure/workspace/editing/" + ctx().getWorkspaceId() + "/"
                + editingId + "/close";

        restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.post()
                    .uri(closeUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .toEntity(String.class);
        });
    }

    private EntityType resolveEntityType(String path) {
        NavigatorElementsResponse elements = getWorkspaceElements();
        if (elements != null && elements.files() != null) {
            for (FileEntry file : elements.files()) {
                if (path.equals(file.path())) {
                    return EntityType.fromFileType(file.type());
                }
            }
        }
        return EntityType.PRODUCT;
    }

    public NavigatorElementsResponse getWorkspaceElements() {
        String elementsUri = properties.getBaseUrl() + "/secure/workspace/navigator/" + ctx().getWorkspaceId()
                + "/elements";

        return restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.get()
                    .uri(elementsUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .retrieve()
                    .body(NavigatorElementsResponse.class);
        });
    }
}
