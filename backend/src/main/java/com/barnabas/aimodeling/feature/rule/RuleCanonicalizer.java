package com.barnabas.aimodeling.feature.rule;

import com.barnabas.aimodeling.model.rule.Connection;
import com.barnabas.aimodeling.model.rule.Rule;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class RuleCanonicalizer {

    public static List<Rule> canonicalizeAll(List<Rule> rules) {
        if (rules == null) {
            return null;
        }
        List<Rule> canonical = new ArrayList<>(rules.size());
        for (Rule rule : rules) {
            canonical.add(canonicalize(rule));
        }
        return canonical;
    }

    public static Rule canonicalize(Rule rule) {
        if (rule == null || rule.connections() == null || rule.connections().isEmpty()) {
            return rule;
        }
        Comparator<String> byNodeOrder = byNodeOrder(rule.nodes());
        List<Map.Entry<String, List<Connection>>> sources = new ArrayList<>(rule.connections().entrySet());
        sources.sort(Map.Entry.<String, List<Connection>>comparingByKey(byNodeOrder));
        Map<String, List<Connection>> connections = new LinkedHashMap<>();
        for (Map.Entry<String, List<Connection>> source : sources) {
            List<Connection> targets = new ArrayList<>(source.getValue());
            targets.sort(Comparator.comparing(Connection::id, byNodeOrder));
            connections.put(source.getKey(), targets);
        }
        return new Rule(rule.id(), rule.nodes(), connections, rule.disabled(), rule.nodeDetails());
    }

    private static Comparator<String> byNodeOrder(List<String> nodes) {
        Map<String, Integer> order = new HashMap<>();
        if (nodes != null) {
            for (int i = 0; i < nodes.size(); i++) {
                order.putIfAbsent(nodes.get(i), i);
            }
        }
        return Comparator.comparingInt((String id) -> order.getOrDefault(id, Integer.MAX_VALUE))
                .thenComparing(Comparator.<String>naturalOrder());
    }
}
