package com.barnabas.aimodeling.feature.changelog;

import com.barnabas.aimodeling.model.changelog.PropChange;
import com.barnabas.aimodeling.model.changelog.journal.FileSnapshot;
import com.barnabas.aimodeling.model.changelog.journal.TurnFileDiff;
import com.barnabas.aimodeling.model.rule.Connection;
import com.barnabas.aimodeling.model.rule.NodeDetail;
import com.barnabas.aimodeling.model.rule.Rule;
import com.barnabas.aimodeling.model.rule.RuleGroup;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

public class TurnDiffCalculator {

    private static final Set<String> IGNORED_KEYS = Set.of();

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static TurnFileDiff diff(FileSnapshot before, FileSnapshot after) {
        boolean createdInTurn = before == null;
        FileSnapshot baseline = before == null
                ? new FileSnapshot(after.filePath(), List.of(), List.of(), List.of(), null)
                : before;

        Map<String, Map<String, Object>> beforeElements = elementsById(baseline.elements());
        Map<String, Map<String, Object>> afterElements = elementsById(after.elements());
        List<String> addedElementIds = new ArrayList<>();
        List<String> changedElementIds = new ArrayList<>();
        List<String> removedElementIds = new ArrayList<>();
        Map<String, List<PropChange>> changedProps = new LinkedHashMap<>();
        for (Map.Entry<String, Map<String, Object>> entry : afterElements.entrySet()) {
            Map<String, Object> beforeElement = beforeElements.get(entry.getKey());
            if (beforeElement == null) {
                addedElementIds.add(entry.getKey());
                continue;
            }
            List<PropChange> propChanges = propChanges(beforeElement, entry.getValue());
            if (!propChanges.isEmpty()) {
                changedElementIds.add(entry.getKey());
                changedProps.put(entry.getKey(), propChanges);
            }
        }
        for (String id : beforeElements.keySet()) {
            if (!afterElements.containsKey(id)) {
                removedElementIds.add(id);
            }
        }

        Map<String, Rule> beforeRules = rulesById(baseline.rules());
        Map<String, Rule> afterRules = rulesById(after.rules());
        List<String> addedRuleIds = new ArrayList<>();
        List<String> changedRuleIds = new ArrayList<>();
        List<String> removedRuleIds = new ArrayList<>();
        for (Map.Entry<String, Rule> entry : afterRules.entrySet()) {
            Rule beforeRule = beforeRules.get(entry.getKey());
            if (beforeRule == null) {
                addedRuleIds.add(entry.getKey());
            } else if (!Objects.equals(beforeRule, entry.getValue())) {
                changedRuleIds.add(entry.getKey());
            }
        }
        for (String id : beforeRules.keySet()) {
            if (!afterRules.containsKey(id)) {
                removedRuleIds.add(id);
            }
        }
        reconcileRecreatedRules(addedRuleIds, removedRuleIds, beforeRules, afterRules);

        Map<String, RuleGroup> beforeGroups = groupsById(baseline.groups());
        Map<String, RuleGroup> afterGroups = groupsById(after.groups());
        List<String> addedGroupIds = new ArrayList<>();
        List<String> changedGroupIds = new ArrayList<>();
        List<String> removedGroupIds = new ArrayList<>();
        for (Map.Entry<String, RuleGroup> entry : afterGroups.entrySet()) {
            RuleGroup beforeGroup = beforeGroups.get(entry.getKey());
            if (beforeGroup == null) {
                addedGroupIds.add(entry.getKey());
            } else if (!Objects.equals(beforeGroup, entry.getValue())) {
                changedGroupIds.add(entry.getKey());
            }
        }
        for (String id : beforeGroups.keySet()) {
            if (!afterGroups.containsKey(id)) {
                removedGroupIds.add(id);
            }
        }

        return new TurnFileDiff(createdInTurn,
                addedElementIds, changedElementIds, removedElementIds, changedProps,
                addedRuleIds, changedRuleIds, removedRuleIds,
                addedGroupIds, changedGroupIds, removedGroupIds);
    }

    private static void reconcileRecreatedRules(List<String> addedRuleIds, List<String> removedRuleIds,
                                                Map<String, Rule> beforeRules, Map<String, Rule> afterRules) {
        if (addedRuleIds.isEmpty() || removedRuleIds.isEmpty()) {
            return;
        }
        Map<String, Deque<String>> removedByContent = new HashMap<>();
        for (String id : removedRuleIds) {
            removedByContent.computeIfAbsent(ruleContentKey(beforeRules.get(id)),
                    key -> new ArrayDeque<>()).add(id);
        }
        Set<String> pairedRemoved = new HashSet<>();
        Iterator<String> added = addedRuleIds.iterator();
        while (added.hasNext()) {
            Deque<String> matches = removedByContent.get(ruleContentKey(afterRules.get(added.next())));
            if (matches != null && !matches.isEmpty()) {
                pairedRemoved.add(matches.removeFirst());
                added.remove();
            }
        }
        removedRuleIds.removeAll(pairedRemoved);
    }

    public static String ruleContentKey(Rule rule) {
        List<String> nodes = rule.nodes() == null ? List.of() : rule.nodes();
        Map<String, String> canonicalIds = new LinkedHashMap<>();
        for (int i = 0; i < nodes.size(); i++) {
            canonicalIds.put(nodes.get(i), String.format("n%04d", i));
        }
        Map<String, List<String>> connections = new TreeMap<>();
        if (rule.connections() != null) {
            for (Map.Entry<String, List<Connection>> entry : rule.connections().entrySet()) {
                List<String> targets = new ArrayList<>();
                for (Connection connection : entry.getValue()) {
                    targets.add(canonicalIds.getOrDefault(connection.id(), connection.id())
                            + (connection.ghost() ? "~ghost" : ""));
                }
                Collections.sort(targets);
                connections.put(canonicalIds.getOrDefault(entry.getKey(), entry.getKey()), targets);
            }
        }
        List<String> details = new ArrayList<>();
        if (rule.nodeDetails() != null) {
            for (NodeDetail detail : rule.nodeDetails()) {
                details.add(renameNodeIds(MAPPER.valueToTree(detail), canonicalIds).toString());
            }
        }
        Collections.sort(details);
        return (Boolean.TRUE.equals(rule.disabled()) ? "disabled" : "enabled")
                + "|" + nodes.size() + "|" + connections + "|" + details;
    }

    private static JsonNode renameNodeIds(JsonNode node, Map<String, String> canonicalIds) {
        if (node.isTextual()) {
            String canonical = canonicalIds.get(node.asText());
            return canonical != null ? TextNode.valueOf(canonical) : node;
        }
        if (node.isArray()) {
            ArrayNode renamed = MAPPER.createArrayNode();
            node.forEach(child -> renamed.add(renameNodeIds(child, canonicalIds)));
            return renamed;
        }
        if (node.isObject()) {
            ObjectNode renamed = MAPPER.createObjectNode();
            node.fieldNames().forEachRemaining(name -> renamed.set(name, renameNodeIds(node.get(name), canonicalIds)));
            return renamed;
        }
        return node;
    }

    private static List<PropChange> propChanges(Map<String, Object> before, Map<String, Object> after) {
        Set<String> keys = new LinkedHashSet<>();
        keys.addAll(before.keySet());
        keys.addAll(after.keySet());
        keys.removeAll(IGNORED_KEYS);
        List<PropChange> changes = new ArrayList<>();
        for (String key : keys) {
            Object beforeValue = before.get(key);
            Object afterValue = after.get(key);
            if (!Objects.equals(beforeValue, afterValue)) {
                changes.add(new PropChange(key, beforeValue, afterValue));
            }
        }
        return changes;
    }

    private static Map<String, Map<String, Object>> elementsById(List<Map<String, Object>> elements) {
        Map<String, Map<String, Object>> byId = new LinkedHashMap<>();
        if (elements != null) {
            for (Map<String, Object> element : elements) {
                Object id = element.get("id");
                if (id != null) {
                    byId.put(id.toString(), element);
                }
            }
        }
        return byId;
    }

    private static Map<String, Rule> rulesById(List<Rule> rules) {
        Map<String, Rule> byId = new LinkedHashMap<>();
        if (rules != null) {
            for (Rule rule : rules) {
                if (rule.id() != null) {
                    byId.put(rule.id(), rule);
                }
            }
        }
        return byId;
    }

    private static Map<String, RuleGroup> groupsById(List<RuleGroup> groups) {
        Map<String, RuleGroup> byId = new LinkedHashMap<>();
        if (groups != null) {
            for (RuleGroup group : groups) {
                if (group.id() != null) {
                    byId.put(group.id(), group);
                }
            }
        }
        return byId;
    }
}
