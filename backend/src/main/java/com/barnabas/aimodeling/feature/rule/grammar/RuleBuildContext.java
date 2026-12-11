package com.barnabas.aimodeling.feature.rule.grammar;

import com.barnabas.aimodeling.model.rule.ArithmeticOperator;
import com.barnabas.aimodeling.model.rule.CalculationDirection;
import com.barnabas.aimodeling.model.rule.Connection;
import com.barnabas.aimodeling.model.rule.ConstantValueType;
// Date rules disabled — see DATE-RULES-DISABLED in RuleExpressionVisitor. Restore on re-enable:
// import com.barnabas.aimodeling.model.structure.DateMode;
// import com.barnabas.aimodeling.model.structure.DateOperator;
import com.barnabas.aimodeling.model.rule.NodeDetail;
import com.barnabas.aimodeling.model.rule.Rule;
import com.barnabas.aimodeling.model.rule.RuleElementRef;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class RuleBuildContext {

    private final List<String> nodeIds = new ArrayList<>();
    private final Map<String, NodeDetail> detailsById = new LinkedHashMap<>();
    private final Map<String, List<Connection>> connections = new LinkedHashMap<>();

    public String addRefNode(RuleElementRef ref) {
        return addRefNode(ref, false);
    }

    public String addRefNode(RuleElementRef ref, boolean negated) {
        String id = UUID.randomUUID().toString();
        nodeIds.add(id);
        detailsById.put(id, NodeDetailFactory.refNode(id, ref, negated));
        return id;
    }

    public String addOperatorNode(String nodeType) {
        String id = UUID.randomUUID().toString();
        nodeIds.add(id);
        detailsById.put(id, NodeDetailFactory.simpleOperatorNode(id, nodeType));
        return id;
    }

    public String addMultiModuleNode(String nodeType) {
        String id = UUID.randomUUID().toString();
        nodeIds.add(id);
        detailsById.put(id, NodeDetailFactory.multiModuleOperatorNode(id, nodeType));
        return id;
    }

    public String addImpliesAsDefaultNode() {
        String id = UUID.randomUUID().toString();
        nodeIds.add(id);
        detailsById.put(id, NodeDetailFactory.impliesAsDefaultNode(id));
        return id;
    }

    public String addArithmeticNode(ArithmeticOperator op,
                                    List<String> operandIds,
                                    CalculationDirection direction) {
        String id = UUID.randomUUID().toString();
        nodeIds.add(id);
        detailsById.put(id, NodeDetailFactory.arithmeticOperatorNode(id, op, operandIds, direction));
        return id;
    }

    public String addConstantNode(String value, ConstantValueType type) {
        String id = UUID.randomUUID().toString();
        nodeIds.add(id);
        detailsById.put(id, NodeDetailFactory.constantOperatorNode(id, value, type));
        return id;
    }

    public String reserveNodeId() {
        String id = UUID.randomUUID().toString();
        nodeIds.add(id);
        return id;
    }

    public void setArithmeticDetail(String id,
                                    ArithmeticOperator op,
                                    List<String> operandIds,
                                    CalculationDirection direction) {
        detailsById.put(id, NodeDetailFactory.arithmeticOperatorNode(id, op, operandIds, direction));
    }

    /*
    // DATE-RULES-DISABLED — see RuleExpressionVisitor.
    public void setDateOperatorDetail(String id, DateOperator op, DateMode mode) {
      detailsById.put(id, NodeDetailFactory.dateOperatorNode(id, op, mode));
    }
    */

    public void connect(String from, String to) {
        connections.computeIfAbsent(from, k -> new ArrayList<>()).add(new Connection(to, false));
    }

    public Rule build() {
        List<NodeDetail> orderedDetails = new ArrayList<>(nodeIds.size());
        for (String id : nodeIds) {
            NodeDetail nd = detailsById.get(id);
            if (nd == null) {
                throw new IllegalStateException("Node " + id + " was reserved but never given a NodeDetail");
            }
            orderedDetails.add(nd);
        }
        Map<String, List<Connection>> connectionsCopy = new HashMap<>();
        connections.forEach((k, v) -> connectionsCopy.put(k, List.copyOf(v)));
        return new Rule(
                UUID.randomUUID().toString(),
                List.copyOf(nodeIds),
                connectionsCopy,
                null,
                List.copyOf(orderedDetails)
        );
    }
}
