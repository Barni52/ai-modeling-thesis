package com.barnabas.aimodeling.feature.workspace;

import com.barnabas.aimodeling.feature.file.MerlinFileService;

import com.barnabas.aimodeling.model.workspace.NavigatorElementsResponse;
import com.barnabas.aimodeling.model.workspace.ProjectEntry;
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
public class MerlinProjectService {

    private final RestClient defaultRestClient;
    private final MerlinProperties properties;
    private final MerlinRestExecutor restExecutor;
    private final MerlinFileService fileService;

    public MerlinProjectService(@Qualifier("defaultRestClient") RestClient defaultRestClient,
                                MerlinProperties properties,
                                MerlinRestExecutor restExecutor,
                                MerlinFileService fileService) {
        this.defaultRestClient = defaultRestClient;
        this.properties = properties;
        this.restExecutor = restExecutor;
        this.fileService = fileService;
    }

    private MerlinContext ctx() {
        return MerlinContextHolder.get();
    }

    public void createProject(String name) {
        String createProjectUri = properties.getBaseUrl() + "/secure/workspace/editing/" + ctx().getWorkspaceId()
                + "/createProject";

        Map<String, String> payload = Map.of(
                "name", name
        );

        restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.post()
                    .uri(createProjectUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toEntity(String.class);
        });
    }

    public void deleteProject(String projectId) {
        String deleteProjectUri = properties.getBaseUrl() + "/secure/workspace/editing/" + ctx().getWorkspaceId()
                + "/deleteProject";

        Map<String, String> payload = Map.of(
                "projectId", projectId
        );

        restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.post()
                    .uri(deleteProjectUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toEntity(String.class);
        });
    }

    public String getProjectIdFromName(String projectName) {
        NavigatorElementsResponse elements = fileService.getWorkspaceElements();

        if (elements != null && elements.projects() != null) {
            for (ProjectEntry project : elements.projects()) {
                if (projectName.equals(project.name())) {
                    return project.uuid();
                }
            }
        }

        throw new RuntimeException("Project not found: " + projectName);
    }
}
