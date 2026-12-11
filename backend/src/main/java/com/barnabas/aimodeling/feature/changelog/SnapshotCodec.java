package com.barnabas.aimodeling.feature.changelog;

import com.barnabas.aimodeling.feature.rule.RuleCanonicalizer;
import com.barnabas.aimodeling.model.changelog.journal.FileSnapshot;
import com.barnabas.aimodeling.model.rule.Rule;
import com.barnabas.aimodeling.model.rule.RuleGroup;
import com.barnabas.aimodeling.model.structuralrule.DefinitionInfo;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

public class SnapshotCodec {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static String structurePayload(FileSnapshot snapshot) throws Exception {
        return MAPPER.writeValueAsString(Map.of("elements", snapshot.elements()));
    }

    public static String rulesPayload(FileSnapshot snapshot) throws Exception {
        return MAPPER.writeValueAsString(Map.of("rules", snapshot.rules(), "groups", snapshot.groups()));
    }

    public static String definitionPayload(FileSnapshot snapshot) throws Exception {
        return MAPPER.writeValueAsString(snapshot.definition());
    }

    public static FileSnapshot parse(String filePath, String structureJson, String rulesJson, String definitionJson)
            throws Exception {
        List<Map<String, Object>> elements = List.of();
        if (structureJson != null) {
            JsonNode node = MAPPER.readTree(structureJson).path("elements");
            if (node.isArray()) {
                elements = MAPPER.convertValue(node, new TypeReference<List<Map<String, Object>>>() {
                });
            }
        }
        List<Rule> rules = List.of();
        List<RuleGroup> groups = List.of();
        if (rulesJson != null) {
            JsonNode root = MAPPER.readTree(rulesJson);
            if (root.path("rules").isArray()) {
                rules = RuleCanonicalizer.canonicalizeAll(MAPPER.convertValue(root.path("rules"),
                        new TypeReference<List<Rule>>() {
                        }));
            }
            if (root.path("groups").isArray()) {
                groups = MAPPER.convertValue(root.path("groups"), new TypeReference<List<RuleGroup>>() {
                });
            }
        }
        DefinitionInfo definition = null;
        if (definitionJson != null && !"null".equals(definitionJson)) {
            definition = MAPPER.readValue(definitionJson, DefinitionInfo.class);
        }
        return new FileSnapshot(filePath, elements, rules, groups, definition);
    }
}
