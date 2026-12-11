package com.barnabas.aimodeling.feature.rule.serializer;

import com.barnabas.aimodeling.feature.product.InScopeElements;
import com.barnabas.aimodeling.model.product.Element;
import com.barnabas.aimodeling.model.product.ProductEntry;
import com.barnabas.aimodeling.model.rule.NodeDetail;
import com.barnabas.aimodeling.model.rule.Rule;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

@Service
public class RuleGlossRenderer {

    private static final Map<String, String> CONTROL_WORD = new HashMap<>();
    private static final Map<String, String> COMPARISON_WORD = new HashMap<>();
    private static final Map<String, String> ARITHMETIC_WORD = new HashMap<>();
    static {
        CONTROL_WORD.put("ImpliesOperatorNode", "implies");
        CONTROL_WORD.put("ActivatesOperatorNode", "activates");
        CONTROL_WORD.put("NotWithOperatorNode", "not with");
        CONTROL_WORD.put("OnlyWithOperatorNode", "only with");
        CONTROL_WORD.put("RemovesOperatorNode", "removes");
        CONTROL_WORD.put("ReadOnlyOperatorNode", "sets write-protection");
        CONTROL_WORD.put("EquivalenceOperatorNode", "corresponds");
        CONTROL_WORD.put("MakeMandatoryOperatorNode", "sets as mandatory");
        CONTROL_WORD.put("SetInvisibleOperatorNode", "sets invisible");
        CONTROL_WORD.put("SetUserInputOperatorNode", "sets as user input");
        CONTROL_WORD.put("ImpliesAsDefaultOperatorNode", "implies as default");

        COMPARISON_WORD.put("EqualsOperatorNode", "equal");
        COMPARISON_WORD.put("NotEqualOperatorNode", "unequal");
        COMPARISON_WORD.put("GreaterThanOperatorNode", "greater than");
        COMPARISON_WORD.put("GreaterThanOrEqualOperatorNode", "greater than or equal to");
        COMPARISON_WORD.put("LessThanOperatorNode", "less than");
        COMPARISON_WORD.put("LessThanOrEqualOperatorNode", "less than or equal to");

        ARITHMETIC_WORD.put("SumOperatorNode", "addition");
        ARITHMETIC_WORD.put("SubOperatorNode", "subtraction");
        ARITHMETIC_WORD.put("MulOperatorNode", "multiplication");
        ARITHMETIC_WORD.put("DivisionOperatorNode", "division");
        ARITHMETIC_WORD.put("SqrtOperatorNode", "square root");
        ARITHMETIC_WORD.put("SquareOperatorNode", "square");
        ARITHMETIC_WORD.put("RoundUpOperatorNode", "round up");
        ARITHMETIC_WORD.put("RoundDownOperatorNode", "round off");
        ARITHMETIC_WORD.put("ConcatOperatorNode", "concat");
        ARITHMETIC_WORD.put("MSumOperatorNode", "sum across instances");
        ARITHMETIC_WORD.put("MMinOperatorNode", "minimum across instances");
        ARITHMETIC_WORD.put("MMaxOperatorNode", "maximum across instances");
        ARITHMETIC_WORD.put("MAverageOperatorNode", "average across instances");
        ARITHMETIC_WORD.put("MCountOperatorNode", "count across instances");
    }

    public String glossRule(Rule rule, InScopeElements scope) {
        return new GlossWorker(id -> nameForId(scope, id)).gloss(rule);
    }

    public String glossRuleWithInlineNames(Rule rule) {
        return new GlossWorker(id -> id).gloss(rule);
    }

    private static String nameForId(InScopeElements scope, String id) {
        Element element = scope.elementById(id);
        if (element != null && element.name() != null) {
            return element.name();
        }
        ProductEntry product = scope.productById(id);
        if (product != null && product.name() != null) {
            return product.name();
        }
        return null;
    }

    private static final class GlossWorker {

        private final Function<String, String> nameResolver;

        GlossWorker(Function<String, String> nameResolver) {
            this.nameResolver = nameResolver;
        }

        private String gloss(Rule rule) {
            RuleGraph g = new RuleGraph(rule);
            NodeDetail anchor = g.findFirstControlOp();
            if (anchor != null) {
                return glossControl(anchor, g);
            }
            NodeDetail equals = g.findFirstByType("EqualsOperatorNode");
            if (equals != null) {
                return glossAssignmentFromEquals(equals, g);
            }
            return "(no readable form)";
        }

        private String glossControl(NodeDetail ctrl, RuleGraph g) {
            String word = CONTROL_WORD.getOrDefault(ctrl.type(), ctrl.type());
            String left = glossLeftOfControl(ctrl, g);
            String right = glossRightOfControl(ctrl, g);
            return left + " " + word + " " + right;
        }

        private String glossLeftOfControl(NodeDetail ctrl, RuleGraph g) {
            NodeDetail incoming = g.firstPredecessor(ctrl.id());
            if (incoming == null) return "";
            return glossLeftOperand(incoming, g);
        }

        private String glossLeftOperand(NodeDetail node, RuleGraph g) {
            if (isMerger(node.type())) {
                List<String> parts = new ArrayList<>();
                for (NodeDetail operand : g.allPredecessors(node.id())) {
                    parts.add(glossLeftOperand(operand, g));
                }
                return joinLogic(logicWord(node.type()), parts);
            }
            NodeDetail cmpPred = g.firstPredecessor(node.id());
            if (cmpPred != null && isComparison(cmpPred.type())) {
                NodeDetail cmpLeft = g.firstPredecessor(cmpPred.id());
                String cmpWord = COMPARISON_WORD.getOrDefault(cmpPred.type(), cmpPred.type());
                return "(" + glossLeaf(cmpLeft) + " " + cmpWord + " " + glossLeaf(node) + ")";
            }
            return glossLeaf(node);
        }

        private String glossRightOfControl(NodeDetail ctrl, RuleGraph g) {
            List<NodeDetail> succs = g.allSuccessors(ctrl.id());
            if (succs.isEmpty()) return "";
            if (succs.size() == 1) {
                return glossRightOperand(succs.get(0), g);
            }
            List<String> parts = new ArrayList<>();
            for (NodeDetail succ : succs) {
                parts.add(glossRightOperand(succ, g));
            }
            return "(" + String.join(", ", parts) + ")";
        }

        private String glossRightOperand(NodeDetail node, RuleGraph g) {
            if (isSplitter(node.type())) {
                List<String> parts = new ArrayList<>();
                for (NodeDetail target : g.allSuccessors(node.id())) {
                    parts.add(glossRightOperand(target, g));
                }
                return joinLogic(logicWord(node.type()), parts);
            }
            NodeDetail eqSucc = g.firstSuccessor(node.id());
            if (eqSucc != null && "EqualsOperatorNode".equals(eqSucc.type())) {
                return glossAssignmentFromEquals(eqSucc, g);
            }
            return glossLeaf(node);
        }

        private String glossAssignmentFromEquals(NodeDetail eqNode, RuleGraph g) {
            NodeDetail varNode = g.firstPredecessor(eqNode.id());
            NodeDetail valueNode = g.firstSuccessor(eqNode.id());
            String varStr = varNode == null ? "" : glossLeaf(varNode);
            String valueStr = valueNode == null ? "" : glossValueSubtree(valueNode, g);
            return "set " + varStr + " to " + valueStr;
        }

        private String glossValueSubtree(NodeDetail node, RuleGraph g) {
            if ("ConstantOperatorNode".equals(node.type())) {
                return glossConstant(node);
            }
            if (isArithmetic(node.type()) || isAggregate(node.type())) {
                return glossArithmetic(node, g);
            }
            return glossLeaf(node);
        }

        private String glossArithmetic(NodeDetail opNode, RuleGraph g) {
            String word = ARITHMETIC_WORD.getOrDefault(opNode.type(), opNode.type());
            List<String> parts = new ArrayList<>();
            for (var conn : g.outgoing(opNode.id())) {
                NodeDetail child = g.byId(conn.id());
                if (child != null) {
                    parts.add(glossValueSubtree(child, g));
                }
            }
            return word + " (" + String.join(", ", parts) + ")";
        }

        private String glossLeaf(NodeDetail node) {
            if (node == null) return "(missing)";
            if ("ConstantOperatorNode".equals(node.type())) return glossConstant(node);
            if (node.refId() == null) return "(" + node.type() + ")";
            return glossRef(node);
        }

        private String glossRef(NodeDetail node) {
            String id = node.refId();
            String name = nameResolver.apply(id);
            String safeName = name == null ? id : name;
            String quoted = "\"" + safeName + "\"";
            if (Boolean.TRUE.equals(node.negated())) {
                return "not " + quoted;
            }
            return quoted;
        }

        private String glossConstant(NodeDetail node) {
            String value = node.value();
            if (value == null) return "value";
            if ("STRING".equals(node.valueType())) {
                return "\"" + value + "\"";
            }
            return value;
        }
    }

    private static String joinLogic(String word, List<String> parts) {
        if ("one-from".equals(word)) {
            return "one-from (" + String.join(", ", parts) + ")";
        }
        return "(" + String.join(" " + word + " ", parts) + ")";
    }

    private static String logicWord(String type) {
        if (type.startsWith("And")) return "and";
        if (type.startsWith("Or")) return "or";
        if (type.startsWith("Xor")) return "one-from";
        return type;
    }

    private static boolean isMerger(String type) {
        return "AndMergerNode".equals(type) || "OrMergerNode".equals(type) || "XorMergerNode".equals(type);
    }

    private static boolean isSplitter(String type) {
        return "AndSplitterNode".equals(type) || "OrSplitterNode".equals(type) || "XorSplitterNode".equals(type);
    }

    private static boolean isComparison(String type) {
        return switch (type) {
            case "EqualsOperatorNode", "NotEqualOperatorNode",
                 "GreaterThanOperatorNode", "GreaterThanOrEqualOperatorNode",
                 "LessThanOperatorNode", "LessThanOrEqualOperatorNode" -> true;
            default -> false;
        };
    }

    private static boolean isArithmetic(String type) {
        return switch (type) {
            case "SumOperatorNode", "SubOperatorNode", "MulOperatorNode",
                 "DivisionOperatorNode", "SqrtOperatorNode", "SquareOperatorNode",
                 "RoundUpOperatorNode", "RoundDownOperatorNode", "ConcatOperatorNode" -> true;
            default -> false;
        };
    }

    private static boolean isAggregate(String type) {
        return switch (type) {
            case "MSumOperatorNode", "MMinOperatorNode", "MMaxOperatorNode",
                 "MAverageOperatorNode", "MCountOperatorNode" -> true;
            default -> false;
        };
    }
}
