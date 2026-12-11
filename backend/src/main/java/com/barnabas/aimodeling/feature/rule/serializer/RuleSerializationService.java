package com.barnabas.aimodeling.feature.rule.serializer;

import com.barnabas.aimodeling.feature.product.InScopeElementResolver;
import com.barnabas.aimodeling.feature.product.InScopeElements;
import com.barnabas.aimodeling.feature.rule.grammar.LiteralExtractor;
import com.barnabas.aimodeling.model.product.Element;
import com.barnabas.aimodeling.model.product.ProductEntry;
import com.barnabas.aimodeling.model.rule.BoxColor;
import com.barnabas.aimodeling.model.rule.Connection;
import com.barnabas.aimodeling.model.rule.ConstantValueType;
import com.barnabas.aimodeling.model.rule.NodeDetail;
import com.barnabas.aimodeling.model.rule.Rule;
import com.barnabas.aimodeling.model.rule.RuleGroup;
import com.barnabas.aimodeling.model.rule.RulesResponse;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class RuleSerializationService {

    private static final Pattern UNQUOTED_NAME =
            Pattern.compile("[A-Za-z0-9-]([A-Za-z0-9_-]*[A-Za-z0-9-])?");

    private static final Map<String, String> NODETYPE_TO_TOKEN = new HashMap<>();
    static {
        NODETYPE_TO_TOKEN.put("ImpliesOperatorNode", "->");
        NODETYPE_TO_TOKEN.put("ActivatesOperatorNode", "#");
        NODETYPE_TO_TOKEN.put("NotWithOperatorNode", "<!>");
        NODETYPE_TO_TOKEN.put("OnlyWithOperatorNode", "onlyWith");
        NODETYPE_TO_TOKEN.put("RemovesOperatorNode", "removes");
        NODETYPE_TO_TOKEN.put("ReadOnlyOperatorNode", "readonly");
        NODETYPE_TO_TOKEN.put("EquivalenceOperatorNode", "<->");
        NODETYPE_TO_TOKEN.put("MakeMandatoryOperatorNode", "makeMandatory");
        NODETYPE_TO_TOKEN.put("SetInvisibleOperatorNode", "setInvisible");
        NODETYPE_TO_TOKEN.put("SetUserInputOperatorNode", "setUserInput");
        NODETYPE_TO_TOKEN.put("ImpliesAsDefaultOperatorNode", ":->");
        NODETYPE_TO_TOKEN.put("AndMergerNode", "&merge");
        NODETYPE_TO_TOKEN.put("OrMergerNode", "|merge");
        NODETYPE_TO_TOKEN.put("XorMergerNode", "^merge");
        NODETYPE_TO_TOKEN.put("AndSplitterNode", "&split");
        NODETYPE_TO_TOKEN.put("OrSplitterNode", "|split");
        NODETYPE_TO_TOKEN.put("XorSplitterNode", "^split");
        NODETYPE_TO_TOKEN.put("EqualsOperatorNode", "=");
        NODETYPE_TO_TOKEN.put("NotEqualOperatorNode", "!=");
        NODETYPE_TO_TOKEN.put("GreaterThanOperatorNode", ">");
        NODETYPE_TO_TOKEN.put("GreaterThanOrEqualOperatorNode", ">=");
        NODETYPE_TO_TOKEN.put("LessThanOperatorNode", "<");
        NODETYPE_TO_TOKEN.put("LessThanOrEqualOperatorNode", "<=");
        NODETYPE_TO_TOKEN.put("SumOperatorNode", "+");
        NODETYPE_TO_TOKEN.put("SubOperatorNode", "-");
        NODETYPE_TO_TOKEN.put("MulOperatorNode", "*");
        NODETYPE_TO_TOKEN.put("DivisionOperatorNode", "/");
        NODETYPE_TO_TOKEN.put("SqrtOperatorNode", "sqrt");
        NODETYPE_TO_TOKEN.put("SquareOperatorNode", "**");
        NODETYPE_TO_TOKEN.put("RoundUpOperatorNode", "ceil");
        NODETYPE_TO_TOKEN.put("RoundDownOperatorNode", "floor");
        NODETYPE_TO_TOKEN.put("ConcatOperatorNode", "concat");
        NODETYPE_TO_TOKEN.put("MSumOperatorNode", "?sum");
        NODETYPE_TO_TOKEN.put("MMinOperatorNode", "?min");
        NODETYPE_TO_TOKEN.put("MMaxOperatorNode", "?max");
        NODETYPE_TO_TOKEN.put("MAverageOperatorNode", "?mean");
        NODETYPE_TO_TOKEN.put("MCountOperatorNode", "?count");
        // Date operator tokens removed pending re-enable — see DATE-RULES-DISABLED
        // in RuleExpressionVisitor:
        //   NODETYPE_TO_TOKEN.put("TodayDateTimeOperatorNode", "dateToday");
        //   NODETYPE_TO_TOKEN.put("AddDateTimeOperatorNode", "addDate");
        //   NODETYPE_TO_TOKEN.put("DiffDateTimeOperatorNode", "diffDate");
        //   NODETYPE_TO_TOKEN.put("ExtractDateTimeOperatorNode", "extract");
        //   NODETYPE_TO_TOKEN.put("AssignDateTimeOperatorNode", "assignDate");
    }

    private final InScopeElementResolver inScopeResolver;
    private final RuleGlossRenderer ruleGlossRenderer;

    public RuleSerializationService(InScopeElementResolver inScopeResolver,
                                    RuleGlossRenderer ruleGlossRenderer) {
        this.inScopeResolver = inScopeResolver;
        this.ruleGlossRenderer = ruleGlossRenderer;
    }

    public String serializeRulesForAI(RulesResponse response) {
        InScopeElements scope = inScopeResolver.resolve();
        RenderWorker worker = new RenderWorker(scope);
        StringBuilder sb = new StringBuilder();
        List<Rule> rules = response.rules();
        for (int i = 0; i < rules.size(); i++) {
            Rule rule = rules.get(i);
            String status = Boolean.TRUE.equals(rule.disabled()) ? "disabled" : "enabled";
            String grammar;
            try {
                grammar = worker.renderRule(rule);
            } catch (RuntimeException e) {
                grammar = "<unserializable: " + e.getMessage() + ">";
            }
            String plain;
            try {
                plain = ruleGlossRenderer.glossRule(rule, scope);
            } catch (RuntimeException e) {
                plain = "<no plain form>";
            }
            sb.append("RULE[").append(i + 1).append("] (").append(status).append(")\n")
                    .append("    grammar: ").append(grammar).append("\n")
                    .append("    plain:   ").append(plain);
            if (i < rules.size() - 1) sb.append("\n\n");
        }
        String boxes = serializeBoxesForAI(response);
        if (!boxes.isEmpty()) {
            sb.append("\n").append(boxes);
        }
        return sb.toString();
    }

    public String serializeBoxesForAI(RulesResponse response) {
        List<RuleGroup> groups = response.groups();
        if (groups == null || groups.isEmpty()) {
            return "";
        }
        List<Rule> rules = response.rules() == null ? List.of() : response.rules();
        Map<String, Integer> ruleIndexById = new HashMap<>();
        for (int i = 0; i < rules.size(); i++) {
            ruleIndexById.put(rules.get(i).id(), i + 1);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < groups.size(); i++) {
            RuleGroup group = groups.get(i);
            sb.append("\nBOX[").append(i + 1).append("]");
            if (group.caption() != null && !group.caption().isBlank()) {
                sb.append(" \"").append(group.caption()).append("\"");
            }
            BoxColor color = BoxColor.fromHex(group.color());
            sb.append(" (").append(color != null ? color.name() : group.color()).append(")");
            Integer first = ruleIndexById.get(group.firstContainedRule());
            Integer last = ruleIndexById.get(group.lastContainedRule());
            sb.append(": rules ")
                    .append(first != null ? first : group.firstContainedRule())
                    .append("-")
                    .append(last != null ? last : group.lastContainedRule());
            if (first == null || last == null) {
                sb.append(" (broken box — a boundary rule no longer exists)");
            }
        }
        return sb.toString();
    }

    public RuleGroup getGroupByIndex(RulesResponse response, int index) {
        List<RuleGroup> groups = response.groups() == null ? List.of() : response.groups();
        if (index < 1 || index > groups.size()) {
            throw new IllegalArgumentException(
                    "Box index " + index + " is out of range (1.." + groups.size() + ")");
        }
        return groups.get(index - 1);
    }

    public String renderRuleExpression(Rule rule) {
        try {
            return new RenderWorker(inScopeResolver.resolve()).renderRule(rule);
        } catch (RuntimeException e) {
            return "<unserializable: " + e.getMessage() + ">";
        }
    }

    public String renderRuleExpression(Rule rule, InScopeElements scope) {
        try {
            return new RenderWorker(scope).renderRule(rule);
        } catch (RuntimeException e) {
            return "<unserializable: " + e.getMessage() + ">";
        }
    }

    public String getRuleIdByIndex(RulesResponse response, int index) {
        List<Rule> rules = response.rules();
        if (index < 1 || index > rules.size()) {
            throw new IllegalArgumentException(
                    "Rule index " + index + " is out of range (1.." + rules.size() + ")");
        }
        return rules.get(index - 1).id();
    }

    private static boolean isComparisonOp(NodeDetail n) {
        return n != null && switch (n.type()) {
            case "EqualsOperatorNode", "NotEqualOperatorNode",
                 "GreaterThanOperatorNode", "GreaterThanOrEqualOperatorNode",
                 "LessThanOperatorNode", "LessThanOrEqualOperatorNode" -> true;
            default -> false;
        };
    }

    private static boolean isMergerType(String type) {
        return "AndMergerNode".equals(type) || "OrMergerNode".equals(type) || "XorMergerNode".equals(type);
    }

    private static boolean isSplitterType(String type) {
        return "AndSplitterNode".equals(type) || "OrSplitterNode".equals(type) || "XorSplitterNode".equals(type);
    }

    private static boolean isArithmeticOp(NodeDetail n) {
        return n != null && switch (n.type()) {
            case "SumOperatorNode", "SubOperatorNode", "MulOperatorNode",
                 "DivisionOperatorNode", "SqrtOperatorNode", "SquareOperatorNode",
                 "RoundUpOperatorNode", "RoundDownOperatorNode", "ConcatOperatorNode" -> true;
            default -> false;
        };
    }

    private static boolean isAggregateOp(NodeDetail n) {
        return n != null && switch (n.type()) {
            case "MSumOperatorNode", "MMinOperatorNode", "MMaxOperatorNode",
                 "MAverageOperatorNode", "MCountOperatorNode" -> true;
            default -> false;
        };
    }

    /*
    // DATE-RULES-DISABLED — see RuleExpressionVisitor.
    private static boolean isDateOpWithMode(NodeDetail n) {
        return n != null && switch (n.type()) {
            case "AddDateTimeOperatorNode", "DiffDateTimeOperatorNode",
                 "ExtractDateTimeOperatorNode", "AssignDateTimeOperatorNode" -> true;
            default -> false;
        };
    }
    */

    private static final class RenderWorker {

        private final InScopeElements scope;

        RenderWorker(InScopeElements scope) {
            this.scope = scope;
        }

        private String renderRule(Rule rule) {
            RuleGraph g = new RuleGraph(rule);
            NodeDetail anchor = g.findFirstControlOp();
            if (anchor != null) {
                return renderControl(anchor, g);
            }
            NodeDetail equals = g.findFirstByType("EqualsOperatorNode");
            if (equals != null) {
                return renderAssignmentFromEquals(equals, g);
            }
            return "<no anchor>";
        }

        private String renderControl(NodeDetail ctrl, RuleGraph g) {
            String token = NODETYPE_TO_TOKEN.getOrDefault(ctrl.type(), ctrl.type());
            String left = renderLeftOfControl(ctrl, g);
            String right = renderRightOfControl(ctrl, g);
            return "(" + token + " " + left + " : " + right + ")";
        }

        private String renderLeftOfControl(NodeDetail ctrl, RuleGraph g) {
            NodeDetail incoming = g.firstPredecessor(ctrl.id());
            if (incoming == null) return "";
            return renderLeftOperand(incoming, g);
        }

        private String renderLeftOperand(NodeDetail node, RuleGraph g) {
            if (isMergerType(node.type())) {
                String token = NODETYPE_TO_TOKEN.getOrDefault(node.type(), node.type());
                StringBuilder sb = new StringBuilder("(").append(token);
                for (NodeDetail operand : g.allPredecessors(node.id())) {
                    sb.append(" ").append(renderLeftOperand(operand, g));
                }
                return sb.append(")").toString();
            }
            NodeDetail cmpPred = g.firstPredecessor(node.id());
            if (cmpPred != null && isComparisonOp(cmpPred)) {
                NodeDetail cmpLeft = g.firstPredecessor(cmpPred.id());
                String cmpToken = NODETYPE_TO_TOKEN.getOrDefault(cmpPred.type(), cmpPred.type());
                return "(" + cmpToken + " " + renderLeaf(cmpLeft) + " : " + renderLeaf(node) + ")";
            }
            return renderLeaf(node);
        }

        private String renderRightOfControl(NodeDetail ctrl, RuleGraph g) {
            List<NodeDetail> succs = g.allSuccessors(ctrl.id());
            if (succs.isEmpty()) return "";
            if (succs.size() == 1) {
                return renderRightOperand(succs.get(0), g);
            }
            StringBuilder sb = new StringBuilder("(");
            for (int i = 0; i < succs.size(); i++) {
                if (i > 0) sb.append(" ");
                sb.append(renderRightOperand(succs.get(i), g));
            }
            return sb.append(")").toString();
        }

        private String renderRightOperand(NodeDetail node, RuleGraph g) {
            if (isSplitterType(node.type())) {
                String token = NODETYPE_TO_TOKEN.getOrDefault(node.type(), node.type());
                StringBuilder sb = new StringBuilder("(").append(token);
                for (NodeDetail target : g.allSuccessors(node.id())) {
                    sb.append(" ").append(renderRightOperand(target, g));
                }
                return sb.append(")").toString();
            }
            NodeDetail eqSucc = g.firstSuccessor(node.id());
            if (eqSucc != null && "EqualsOperatorNode".equals(eqSucc.type())) {
                return renderAssignmentFromEquals(eqSucc, g);
            }
            return renderLeaf(node);
        }

        private String renderAssignmentFromEquals(NodeDetail eqNode, RuleGraph g) {
            NodeDetail varNode = g.firstPredecessor(eqNode.id());
            NodeDetail valueNode = g.firstSuccessor(eqNode.id());
            String varStr = varNode == null ? "" : renderLeaf(varNode);
            String valueStr = valueNode == null ? "" : renderValueSubtree(valueNode, g);
            String token = isAggregateOp(valueNode) ? "=" : ":=";
            return "(" + token + " " + varStr + " : " + valueStr + ")";
        }

        private String renderValueSubtree(NodeDetail node, RuleGraph g) {
            if ("ConstantOperatorNode".equals(node.type())) {
                return renderConstant(node);
            }
            // Date op branches removed pending re-enable — see DATE-RULES-DISABLED in
            // RuleExpressionVisitor. On re-enable, restore:
            //   if ("TodayDateTimeOperatorNode".equals(node.type())) return "dateToday";
            //   if (isDateOpWithMode(node)) return renderDateOpWithMode(node, g);
            if (isArithmeticOp(node) || isAggregateOp(node)) {
                return renderArithmetic(node, g);
            }
            return renderLeaf(node);
        }

        private String renderArithmetic(NodeDetail opNode, RuleGraph g) {
            String token = NODETYPE_TO_TOKEN.getOrDefault(opNode.type(), opNode.type());
            StringBuilder sb = new StringBuilder("(").append(token);
            List<Connection> outs = g.outgoing(opNode.id());
            for (Connection conn : outs) {
                NodeDetail child = g.byId(conn.id());
                if (child != null) {
                    sb.append(" ").append(renderValueSubtree(child, g));
                }
            }
            sb.append(")");
            return sb.toString();
        }

        /*
        // DATE-RULES-DISABLED — see RuleExpressionVisitor.
        private String renderDateOpWithMode(NodeDetail opNode, RuleGraph g) {
            String baseToken = NODETYPE_TO_TOKEN.getOrDefault(opNode.type(), opNode.type());
            String token = opNode.mode() != null ? baseToken + "_" + opNode.mode() + "_" : baseToken;
            StringBuilder sb = new StringBuilder("(").append(token);
            for (Connection conn : g.outgoing(opNode.id())) {
                NodeDetail child = g.byId(conn.id());
                if (child != null) {
                    sb.append(" ").append(renderValueSubtree(child, g));
                }
            }
            sb.append(")");
            return sb.toString();
        }
        */

        private String renderLeaf(NodeDetail node) {
            if (node == null) return "<missing>";
            if ("ConstantOperatorNode".equals(node.type())) return renderConstant(node);
            if (node.refId() == null) return "<" + node.type() + ">";
            return renderRef(node);
        }

        private String renderRef(NodeDetail node) {
            String id = node.refId();
            Element element = scope.elementById(id);
            String name = element != null ? element.name() : null;
            if (name == null) {
                ProductEntry product = scope.productById(id);
                if (product != null) {
                    name = product.name();
                }
            }
            String safeName = name == null ? id : name;
            String sigil = deriveSigil(node, id);
            String rendered = UNQUOTED_NAME.matcher(safeName).matches()
                    ? sigil + "_" + safeName + "_"
                    : sigil + "\"" + safeName + "\"";
            if (Boolean.TRUE.equals(node.negated())) {
                return "(not " + rendered + ")";
            }
            return rendered;
        }

        private String renderConstant(NodeDetail node) {
            String value = node.value();
            String typeStr = node.valueType();
            if (value == null || typeStr == null) return "const";
            try {
                ConstantValueType type = ConstantValueType.valueOf(typeStr);
                return LiteralExtractor.format(value, type);
            } catch (IllegalArgumentException e) {
                return "<" + value + ":" + typeStr + ">";
            }
        }

        private String deriveSigil(NodeDetail node, String elementId) {
            if ("ConditionalNumericVariableNode".equals(node.type())) return "$v";
            if ("RuletreeReferenceNode".equals(node.type())) return "$p";
            Element el = scope.elementById(elementId);
            if (el != null && el.type() != null) {
                String t = el.type();
                if (t.contains("Variable")) return "$v";
                if (t.contains("Characteristic")) return "$c";
                if (t.contains("Feature")) return "$f";
                if (t.contains("Folder") || t.contains("Directory")) return "$d";
                if (t.contains("Module")) return "$m";
                if (t.contains("Text")) return "$t";
                if (t.contains("Bedingungselement")) return "$b";
            }
            return "$c";
        }
    }
}
