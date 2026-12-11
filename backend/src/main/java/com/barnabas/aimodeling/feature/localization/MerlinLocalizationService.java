package com.barnabas.aimodeling.feature.localization;

import com.barnabas.aimodeling.model.localization.LocalizationChange;
import com.barnabas.aimodeling.model.localization.LocalizationDefinitionResponse;
import com.barnabas.aimodeling.model.localization.LocalizationDefinitionState;
import com.barnabas.aimodeling.model.localization.LocalizationDefinitionUpdateRequest;
import com.barnabas.aimodeling.model.localization.LocalizationDefinitionUpdateResponse;
import com.barnabas.aimodeling.model.localization.LocalizationFileRef;
import com.barnabas.aimodeling.model.localization.LocalizationParent;
import com.barnabas.aimodeling.model.localization.LocalizationTableFilter;
import com.barnabas.aimodeling.model.localization.LocalizationTableRequest;
import com.barnabas.aimodeling.model.localization.LocalizationTableResponse;
import com.barnabas.aimodeling.model.localization.LocalizationTableUpdateRequest;
import com.barnabas.aimodeling.platform.merlin.MerlinRestExecutor;
import com.barnabas.aimodeling.platform.merlin.config.MerlinProperties;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContext;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;

@Service
public class MerlinLocalizationService {

    private final RestClient defaultRestClient;
    private final MerlinProperties properties;
    private final MerlinRestExecutor restExecutor;

    public MerlinLocalizationService(@Qualifier("defaultRestClient") RestClient defaultRestClient,
                                     MerlinProperties properties,
                                     MerlinRestExecutor restExecutor) {
        this.defaultRestClient = defaultRestClient;
        this.properties = properties;
        this.restExecutor = restExecutor;
    }

    private MerlinContext ctx() {
        return MerlinContextHolder.get();
    }

    private String localizationBaseUri() {
        return properties.getBaseUrl()
                + "/secure/workspace/localization/"
                + ctx().getWorkspaceId()
                + "/"
                + ctx().getEditingId();
    }

    public LocalizationDefinitionResponse getDefinition() {
        String uri = localizationBaseUri() + "/definition";
        return restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.get()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .retrieve()
                    .body(LocalizationDefinitionResponse.class);
        });
    }

    public LocalizationDefinitionUpdateResponse addLocale(String locale) {
        LocalizationDefinitionResponse current = getDefinition();
        requireAvailable(locale, current.availableLocales(), "locale");
        List<String> locales = selectedLocalesOf(current);
        if (locales.contains(locale)) {
            return new LocalizationDefinitionUpdateResponse(current.availableTypes());
        }
        locales.add(locale);
        return putDefinition(current, locales, selectedTypesOf(current));
    }

    public LocalizationDefinitionUpdateResponse removeLocale(String locale) {
        LocalizationDefinitionResponse current = getDefinition();
        List<String> locales = selectedLocalesOf(current);
        if (!locales.remove(locale)) {
            return new LocalizationDefinitionUpdateResponse(current.availableTypes());
        }
        return putDefinition(current, locales, selectedTypesOf(current));
    }

    public LocalizationDefinitionUpdateResponse addType(String type) {
        LocalizationDefinitionResponse current = getDefinition();
        requireAvailable(type, current.availableTypes(), "translation type");
        List<String> types = selectedTypesOf(current);
        if (types.contains(type)) {
            return new LocalizationDefinitionUpdateResponse(current.availableTypes());
        }
        types.add(type);
        return putDefinition(current, selectedLocalesOf(current), types);
    }

    public LocalizationDefinitionUpdateResponse removeType(String type) {
        LocalizationDefinitionResponse current = getDefinition();
        List<String> types = selectedTypesOf(current);
        if (!types.remove(type)) {
            return new LocalizationDefinitionUpdateResponse(current.availableTypes());
        }
        return putDefinition(current, selectedLocalesOf(current), types);
    }

    public LocalizationDefinitionUpdateResponse setSelection(List<LocalizationFileRef> files,
                                                             List<String> locales,
                                                             List<String> types) {
        LocalizationDefinitionResponse current = getDefinition();
        if (locales != null) {
            for (String locale : locales) {
                requireAvailable(locale, current.availableLocales(), "locale");
            }
        }
        if (types != null) {
            for (String type : types) {
                requireAvailable(type, current.availableTypes(), "translation type");
            }
        }
        List<LocalizationFileRef> selectedFiles = files != null ? files : selectedFilesOf(current);
        List<String> selectedLocales = locales != null ? locales : selectedLocalesOf(current);
        List<String> selectedTypes = types != null ? types : selectedTypesOf(current);
        return sendDefinition(new LocalizationDefinitionUpdateRequest(
                selectedFiles, availableLocalesOf(current), selectedFiles, selectedLocales, selectedTypes));
    }

    public LocalizationTableResponse getTable(String locale,
                                              String text,
                                              String completeness,
                                              List<String> types,
                                              boolean includeInvisibles,
                                              List<LocalizationParent> parents) {
        LocalizationTableFilter filter = new LocalizationTableFilter(
                text, completeness, types, includeInvisibles ? "SHOW" : "HIDE");
        LocalizationTableRequest request = new LocalizationTableRequest(
                locale, filter, parents == null ? List.of() : parents);
        String uri = localizationBaseUri() + "/translatables/table";
        return restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.post()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(LocalizationTableResponse.class);
        });
    }

    public void updateTranslations(List<LocalizationChange> changes) {
        LocalizationTableUpdateRequest request = new LocalizationTableUpdateRequest(changes);
        String uri = localizationBaseUri() + "/translatables/table/update";
        restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.post()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .toEntity(String.class);
        });
    }

    private LocalizationDefinitionUpdateResponse putDefinition(LocalizationDefinitionResponse current,
                                                               List<String> selectedLocales,
                                                               List<String> selectedTypes) {
        List<LocalizationFileRef> selectedFiles = selectedFilesOf(current);
        return sendDefinition(new LocalizationDefinitionUpdateRequest(
                selectedFiles, availableLocalesOf(current), selectedFiles, selectedLocales, selectedTypes));
    }

    private LocalizationDefinitionUpdateResponse sendDefinition(LocalizationDefinitionUpdateRequest payload) {
        String uri = localizationBaseUri() + "/definition";
        return restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.put()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(LocalizationDefinitionUpdateResponse.class);
        });
    }

    private static void requireAvailable(String value, List<String> available, String kind) {
        if (available == null || !available.contains(value)) {
            throw new IllegalArgumentException("Unknown " + kind + " '" + value + "'. Available: "
                    + (available == null || available.isEmpty() ? "(none)" : String.join(", ", available))
                    + ". Call getTranslationDefinition to see what this workspace offers.");
        }
    }

    private static List<String> availableLocalesOf(LocalizationDefinitionResponse r) {
        return r.availableLocales() == null ? new ArrayList<>() : new ArrayList<>(r.availableLocales());
    }

    private static List<String> selectedLocalesOf(LocalizationDefinitionResponse r) {
        LocalizationDefinitionState s = r.state();
        return s == null || s.selectedLocales() == null ? new ArrayList<>() : new ArrayList<>(s.selectedLocales());
    }

    private static List<String> selectedTypesOf(LocalizationDefinitionResponse r) {
        LocalizationDefinitionState s = r.state();
        return s == null || s.selectedTypes() == null ? new ArrayList<>() : new ArrayList<>(s.selectedTypes());
    }

    private static List<LocalizationFileRef> selectedFilesOf(LocalizationDefinitionResponse r) {
        LocalizationDefinitionState s = r.state();
        return s == null || s.selectedFiles() == null ? new ArrayList<>() : new ArrayList<>(s.selectedFiles());
    }
}
