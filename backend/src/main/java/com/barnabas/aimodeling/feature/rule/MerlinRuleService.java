package com.barnabas.aimodeling.feature.rule;

import com.barnabas.aimodeling.model.rule.Rule;
import com.barnabas.aimodeling.model.rule.RuleBulkRequest;
import com.barnabas.aimodeling.model.rule.RuleGroup;
import com.barnabas.aimodeling.model.rule.RuleInsert;
import com.barnabas.aimodeling.model.rule.RulesResponse;
import com.barnabas.aimodeling.platform.merlin.MerlinRestExecutor;
import com.barnabas.aimodeling.platform.merlin.config.MerlinProperties;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContext;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;

@Service
public class MerlinRuleService {

    private final RestClient defaultRestClient;
    private final MerlinProperties properties;
    private final MerlinRestExecutor restExecutor;

    public MerlinRuleService(@Qualifier("defaultRestClient") RestClient defaultRestClient,
                             MerlinProperties properties,
                             MerlinRestExecutor restExecutor) {
        this.defaultRestClient = defaultRestClient;
        this.properties = properties;
        this.restExecutor = restExecutor;
    }

    private MerlinContext ctx() {
        return MerlinContextHolder.get();
    }

    public void addRule(Rule rule) {
        String afterRuleId = null;
        RulesResponse existing = fetchRules();
        if (existing != null && existing.rules() != null && !existing.rules().isEmpty()) {
            afterRuleId = existing.rules().get(existing.rules().size() - 1).id();
        }
        addRuleAfter(rule, afterRuleId);
    }

    public void addRuleAfter(Rule rule, String afterRuleId) {
        postBulk(new RuleBulkRequest(
            List.of(),
            List.of(),
            List.of(),
            List.of(new RuleInsert(afterRuleId, rule)),
            List.of(),
            List.of()
        ));
    }

    public void deleteRuleById(String ruleId) {
        postBulk(new RuleBulkRequest(
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            List.of(ruleId)
        ));
    }

    public void addGroup(RuleGroup group) {
        postBulk(new RuleBulkRequest(
            List.of(group),
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            List.of()
        ));
    }

    public void updateGroup(RuleGroup group) {
        postBulk(new RuleBulkRequest(
            List.of(),
            List.of(group),
            List.of(),
            List.of(),
            List.of(),
            List.of()
        ));
    }

    public void deleteGroupById(String groupId) {
        postBulk(new RuleBulkRequest(
            List.of(),
            List.of(),
            List.of(groupId),
            List.of(),
            List.of(),
            List.of()
        ));
    }

    public RulesResponse fetchRules() {
        String ruleUri = properties.getBaseUrl() + "/secure/workspace/" + ctx().entityUrlSegment() + "/"
                + ctx().getWorkspaceId() + "/" + ctx().getEditingId() + "/" + ctx().getTabId() + "/rules";

        RulesResponse response = restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.get()
                .uri(ruleUri)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("clientkey", "MMODEL")
                .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                .retrieve()
                .body(RulesResponse.class);
        });
        return response == null ? null
                : new RulesResponse(RuleCanonicalizer.canonicalizeAll(response.rules()), response.groups());
    }

    private void postBulk(RuleBulkRequest payload) {
        String bulkUri = properties.getBaseUrl() + "/secure/workspace/" + ctx().entityUrlSegment() + "/"
                + ctx().getWorkspaceId() + "/" + ctx().getEditingId() + "/" + ctx().getTabId() + "/rules/bulk";

        restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.post()
                .uri(bulkUri)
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
