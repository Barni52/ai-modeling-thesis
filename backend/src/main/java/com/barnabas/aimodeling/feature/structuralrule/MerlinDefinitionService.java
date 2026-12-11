package com.barnabas.aimodeling.feature.structuralrule;

import com.barnabas.aimodeling.model.structuralrule.BasedOnEntry;
import com.barnabas.aimodeling.model.structuralrule.ConsistsOfCardinality;
import com.barnabas.aimodeling.model.structuralrule.ConsistsOfEntry;
import com.barnabas.aimodeling.model.structuralrule.DefinitionInfo;
import com.barnabas.aimodeling.model.structuralrule.DefinitionResponse;
import com.barnabas.aimodeling.model.structuralrule.InfluenceEntry;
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
import java.util.Map;

@Service
public class MerlinDefinitionService {

    private final RestClient defaultRestClient;
    private final MerlinProperties properties;
    private final MerlinRestExecutor restExecutor;

    public MerlinDefinitionService(@Qualifier("defaultRestClient") RestClient defaultRestClient,
                                   MerlinProperties properties,
                                   MerlinRestExecutor restExecutor) {
        this.defaultRestClient = defaultRestClient;
        this.properties = properties;
        this.restExecutor = restExecutor;
    }

    private MerlinContext ctx() {
        return MerlinContextHolder.get();
    }

    public DefinitionInfo getDefinition() {
        String uri = definitionUri();

        DefinitionResponse response = restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.get()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .retrieve()
                    .body(DefinitionResponse.class);
        });

        DefinitionInfo info = response == null ? null : response.definitionInfo();
        return new DefinitionInfo(
                info == null || info.basedOn() == null ? List.of() : info.basedOn(),
                info == null || info.influences() == null ? List.of() : info.influences(),
                info == null || info.consistsOf() == null ? List.of() : info.consistsOf()
        );
    }

    public void addBasedOn(String basedOnId) {
        DefinitionInfo current = getDefinition();
        boolean alreadyPresent = current.basedOn().stream()
                .anyMatch(e -> basedOnId.equals(e.basedOnId()));
        if (alreadyPresent) {
            return;
        }
        List<BasedOnEntry> updated = new ArrayList<>(current.basedOn());
        updated.add(new BasedOnEntry(basedOnId));
        putDefinition(new DefinitionInfo(updated, current.influences(), current.consistsOf()));
    }

    public ConsistsOfEntry addConsistsOf(String consistsOfId,
                                         Boolean automaticBuildOut,
                                         Integer minCount,
                                         Integer maxCount,
                                         Integer defaultCount,
                                         Boolean addSubProductsSeparately,
                                         Boolean ruleBased) {
        requireNonNegative("minCount", minCount);
        requireNonNegative("maxCount", maxCount);
        requireNonNegative("defaultCount", defaultCount);

        DefinitionInfo current = getDefinition();
        ConsistsOfEntry existing = current.consistsOf().stream()
                .filter(e -> consistsOfId.equals(e.consistsOfId()))
                .findFirst()
                .orElse(null);

        ConsistsOfEntry merged = mergeConsistsOf(consistsOfId, existing, automaticBuildOut,
                minCount, maxCount, defaultCount, addSubProductsSeparately, ruleBased);
        validateEffectiveCardinality(merged);

        if (existing != null && merged.equals(existing)) {
            return existing;
        }

        List<ConsistsOfEntry> updated = new ArrayList<>(current.consistsOf());
        if (existing == null) {
            updated.add(merged);
        } else {
            updated.set(updated.indexOf(existing), merged);
        }
        putDefinition(new DefinitionInfo(current.basedOn(), current.influences(), updated));
        return merged;
    }

    private ConsistsOfEntry mergeConsistsOf(String consistsOfId,
                                            ConsistsOfEntry existing,
                                            Boolean automaticBuildOut,
                                            Integer minCount,
                                            Integer maxCount,
                                            Integer defaultCount,
                                            Boolean addSubProductsSeparately,
                                            Boolean ruleBased) {
        ConsistsOfCardinality base;
        if (existing == null) {
            base = new ConsistsOfCardinality(false, 0, null, null, null, null, null);
        } else if (existing.cardinality() != null) {
            base = existing.cardinality();
        } else {
            base = new ConsistsOfCardinality(false, null, null, null, null, null, null);
        }

        ConsistsOfCardinality cardinality = new ConsistsOfCardinality(
                addSubProductsSeparately != null ? addSubProductsSeparately : base.addSubProductsSeparately(),
                minCount != null ? minCount : base.minValue(),
                maxCount != null ? maxCount : base.maxValue(),
                defaultCount != null ? defaultCount : base.defaultValue(),
                minCount != null ? null : base.minVariable(),
                maxCount != null ? null : base.maxVariable(),
                defaultCount != null ? null : base.defaultVariable()
        );

        boolean effectiveAutomaticBuildOut = automaticBuildOut != null
                ? automaticBuildOut
                : existing == null || existing.automaticBuildOut();
        boolean effectiveRuleBased = ruleBased != null
                ? ruleBased
                : existing != null && existing.ruleBased();

        return new ConsistsOfEntry(consistsOfId, effectiveAutomaticBuildOut, cardinality, effectiveRuleBased);
    }

    private void requireNonNegative(String name, Integer value) {
        if (value != null && value < 0) {
            throw new IllegalArgumentException(name + " must be >= 0 (got " + value + ")");
        }
    }

    private void validateEffectiveCardinality(ConsistsOfEntry entry) {
        if (entry.ruleBased()) {
            return;
        }
        ConsistsOfCardinality cardinality = entry.cardinality();
        Integer min = cardinality.minVariable() == null ? cardinality.minValue() : null;
        Integer max = cardinality.maxVariable() == null ? cardinality.maxValue() : null;
        Integer defaultValue = cardinality.defaultVariable() == null ? cardinality.defaultValue() : null;
        if (min != null && max != null && max < min) {
            throw new IllegalArgumentException("Effective cardinality is invalid: max (" + max
                    + ") is less than min (" + min + "). Pass minCount and/or maxCount so that max >= min.");
        }
        if (min != null && defaultValue != null && defaultValue < min) {
            throw new IllegalArgumentException("Effective cardinality is invalid: default (" + defaultValue
                    + ") is less than min (" + min + "). Pass defaultCount and/or minCount so that min <= default.");
        }
        if (max != null && defaultValue != null && defaultValue > max) {
            throw new IllegalArgumentException("Effective cardinality is invalid: default (" + defaultValue
                    + ") is greater than max (" + max + "). Pass defaultCount and/or maxCount so that default <= max.");
        }
    }

    public void addInfluence(String influenceeId) {
        DefinitionInfo current = getDefinition();
        boolean alreadyPresent = current.influences().stream()
                .anyMatch(e -> influenceeId.equals(e.influenceeId()));
        if (alreadyPresent) {
            return;
        }
        List<InfluenceEntry> updated = new ArrayList<>(current.influences());
        updated.add(new InfluenceEntry(influenceeId));
        putDefinition(new DefinitionInfo(current.basedOn(), updated, current.consistsOf()));
    }

    public boolean removeBasedOn(String basedOnId) {
        DefinitionInfo current = getDefinition();
        List<BasedOnEntry> updated = new ArrayList<>(current.basedOn());
        if (!updated.removeIf(e -> basedOnId.equals(e.basedOnId()))) {
            return false;
        }
        putDefinition(new DefinitionInfo(updated, current.influences(), current.consistsOf()));
        return true;
    }

    public boolean removeConsistsOf(String consistsOfId) {
        DefinitionInfo current = getDefinition();
        List<ConsistsOfEntry> updated = new ArrayList<>(current.consistsOf());
        if (!updated.removeIf(e -> consistsOfId.equals(e.consistsOfId()))) {
            return false;
        }
        putDefinition(new DefinitionInfo(current.basedOn(), current.influences(), updated));
        return true;
    }

    public boolean removeInfluence(String influenceeId) {
        DefinitionInfo current = getDefinition();
        List<InfluenceEntry> updated = new ArrayList<>(current.influences());
        if (!updated.removeIf(e -> influenceeId.equals(e.influenceeId()))) {
            return false;
        }
        putDefinition(new DefinitionInfo(current.basedOn(), updated, current.consistsOf()));
        return true;
    }

    public void replaceDefinition(DefinitionInfo payload) {
        putDefinition(payload);
    }

    private void putDefinition(DefinitionInfo payload) {
        String uri = definitionUri();

        restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.put()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("definitionInfo", payload))
                    .retrieve()
                    .toEntity(String.class);
        });
    }

    private String definitionUri() {
        return properties.getBaseUrl()
                + "/secure/workspace/" + ctx().entityUrlSegment() + "/"
                + ctx().getWorkspaceId()
                + "/"
                + ctx().getEditingId()
                + "/definition";
    }
}
