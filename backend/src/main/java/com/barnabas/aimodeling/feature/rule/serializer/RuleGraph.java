package com.barnabas.aimodeling.feature.rule.serializer;

import com.barnabas.aimodeling.model.rule.Connection;
import com.barnabas.aimodeling.model.rule.NodeDetail;
import com.barnabas.aimodeling.model.rule.Rule;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

class RuleGraph {

    private static final List<String> CONTROL_OP_TYPES = List.of(
            "ImpliesOperatorNode",
            "ActivatesOperatorNode",
            "NotWithOperatorNode",
            "OnlyWithOperatorNode",
            "RemovesOperatorNode",
            "ReadOnlyOperatorNode",
            "EquivalenceOperatorNode",
            "MakeMandatoryOperatorNode",
            "SetInvisibleOperatorNode",
            "SetUserInputOperatorNode",
            "ImpliesAsDefaultOperatorNode"
    );

    final Map<String, NodeDetail> byId = new HashMap<>();
    final Map<String, List<Connection>> outgoing;
    final Map<String, List<Connection>> incoming = new HashMap<>();
    final Map<String, Integer> orderIndex = new HashMap<>();
    final List<NodeDetail> ordered;

    RuleGraph(Rule rule) {
        this.ordered = rule.nodeDetails();
        for (int i = 0; i < ordered.size(); i++) {
            NodeDetail nd = ordered.get(i);
            byId.put(nd.id(), nd);
            orderIndex.put(nd.id(), i);
        }
        this.outgoing = rule.connections() == null ? Map.of() : rule.connections();
        outgoing.forEach((from, conns) -> {
            for (Connection c : conns) {
                incoming.computeIfAbsent(c.id(), k -> new ArrayList<>())
                        .add(new Connection(from, c.ghost()));
            }
        });
    }

    NodeDetail findFirstControlOp() {
        for (NodeDetail n : ordered) {
            if (CONTROL_OP_TYPES.contains(n.type())) return n;
        }
        return null;
    }

    NodeDetail findFirstByType(String type) {
        for (NodeDetail n : ordered) if (type.equals(n.type())) return n;
        return null;
    }

    NodeDetail byId(String id) {
        return byId.get(id);
    }

    List<Connection> outgoing(String id) {
        return outgoing.getOrDefault(id, List.of());
    }

    NodeDetail firstSuccessor(String id) {
        List<Connection> cs = outgoing.getOrDefault(id, List.of());
        return cs.isEmpty() ? null : byId.get(cs.get(0).id());
    }

    NodeDetail firstPredecessor(String id) {
        List<Connection> cs = incoming.getOrDefault(id, List.of());
        return cs.isEmpty() ? null : byId.get(cs.get(0).id());
    }

    List<NodeDetail> allSuccessors(String id) {
        List<NodeDetail> result = new ArrayList<>();
        for (Connection c : outgoing.getOrDefault(id, List.of())) {
            NodeDetail nd = byId.get(c.id());
            if (nd != null) result.add(nd);
        }
        return result;
    }

    List<NodeDetail> allPredecessors(String id) {
        List<NodeDetail> result = new ArrayList<>();
        for (Connection c : incoming.getOrDefault(id, List.of())) {
            NodeDetail nd = byId.get(c.id());
            if (nd != null) result.add(nd);
        }
        result.sort(Comparator.comparingInt(n -> orderIndex.getOrDefault(n.id(), Integer.MAX_VALUE)));
        return result;
    }
}
