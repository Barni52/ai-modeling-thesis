package com.barnabas.aimodeling.feature.rule.grammar;

import com.barnabas.aimodeling.model.rule.ArithmeticOperator;
import com.barnabas.aimodeling.model.rule.CalculationDirection;
import com.barnabas.aimodeling.model.rule.ConstantValueType;
import com.barnabas.aimodeling.model.rule.NodeDetail;
// Date rules disabled — see DATE-RULES-DISABLED in RuleExpressionVisitor. Restore on re-enable:
// import com.barnabas.aimodeling.model.structure.DateMode;
// import com.barnabas.aimodeling.model.structure.DateOperator;
import com.barnabas.aimodeling.model.rule.NodeKind;
import com.barnabas.aimodeling.model.rule.RuleElementRef;

import java.util.List;

public final class NodeDetailFactory {

    private NodeDetailFactory() {}

    public static NodeDetail refNode(String nodeId, RuleElementRef ref) {
        return refNode(nodeId, ref, false);
    }

    public static NodeDetail refNode(String nodeId, RuleElementRef ref, boolean negated) {
        if (ref.isVariable()) {
            return new NodeDetail(
                    nodeId,
                    "ConditionalNumericVariableNode",
                    ref.id(),
                    null, null, null,
                    null, null, null, null, null, null, null, null, null,
                    null, null, null
            );
        }
        return new NodeDetail(
                nodeId,
                ref.kind().nodeType(),
                ref.id(),
                "NORMAL",
                negated,
                ref.kind() == NodeKind.FEATURE ? "NOT_AN_OPTION" : null,
                null, null, null, null, null, null, null, null, null,
                null, null, null
        );
    }

    public static NodeDetail simpleOperatorNode(String nodeId, String nodeType) {
        return new NodeDetail(nodeId, nodeType, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null);
    }

    public static NodeDetail multiModuleOperatorNode(String nodeId, String nodeType) {
        return new NodeDetail(nodeId, nodeType, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, 0.0);
    }

    public static NodeDetail impliesAsDefaultNode(String nodeId) {
        return new NodeDetail(nodeId, "ImpliesAsDefaultOperatorNode",
                null, null, null, null,
                null, null, null, null, null, null, null, null, null,
                "ON_BUILD_IN", "OVERWRITE_LOCKED", null);
    }

    public static NodeDetail arithmeticOperatorNode(String nodeId,
                                                    ArithmeticOperator op,
                                                    List<String> operandNodeIds,
                                                    CalculationDirection direction) {
        return switch (op) {
            case SUM, MUL -> new NodeDetail(nodeId, op.nodeType(), null, null, null, null,
                    direction.name(), null, null, null, null, null, null, null, null, null, null, null);
            case SUB -> new NodeDetail(nodeId, op.nodeType(), null, null, null, null,
                    null, operandNodeIds.get(0), operandNodeIds.get(1), null, null, null,
                    null, null, null, null, null, null);
            case DIVISION -> new NodeDetail(nodeId, op.nodeType(), null, null, null, null,
                    null, null, null, operandNodeIds.get(0), operandNodeIds.get(1), null,
                    null, null, null, null, null, null);
            case CONCAT -> new NodeDetail(nodeId, op.nodeType(), null, null, null, null,
                    null, null, null, null, null, operandNodeIds, null, null, null, null, null, null);
            case SQRT, SQUARE, ROUND_UP, ROUND_DOWN -> simpleOperatorNode(nodeId, op.nodeType());
        };
    }

    public static NodeDetail constantOperatorNode(String nodeId, String value, ConstantValueType valueType) {
        return new NodeDetail(nodeId, "ConstantOperatorNode", null, null, null, null,
                null, null, null, null, null, null, null, value, valueType.name(), null, null, null);
    }

    /*
    // DATE-RULES-DISABLED — see RuleExpressionVisitor.
    public static NodeDetail dateOperatorNode(String nodeId, DateOperator op, DateMode mode) {
      return new NodeDetail(nodeId, op.nodeType(), null, null, null, null,
              null, null, null, null, null, null, mode.name(), null, null);
    }
    */
}
