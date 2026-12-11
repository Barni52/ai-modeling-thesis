package com.barnabas.aimodeling.feature.rule.grammar;

import com.barnabas.aimodeling.model.rule.ArithmeticOperator;
import com.barnabas.aimodeling.model.rule.CalculationDirection;
import com.barnabas.aimodeling.model.rule.RuleElementRef;
// Date rules disabled — see DATE-RULES-DISABLED block below. When re-enabling, restore:
// import com.barnabas.aimodeling.model.structure.DateMode;
// import com.barnabas.aimodeling.model.structure.DateOperator;
// import java.util.Arrays;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class RuleExpressionVisitor extends RuntimeBaseVisitor<NodeRef> {

    private final RuleBuildContext ctx;
    private final Map<String, LiteralValue> literals;
    private final RefResolver resolver;

    public RuleExpressionVisitor(RuleBuildContext ctx,
                                 Map<String, LiteralValue> literals,
                                 RefResolver resolver) {
        this.ctx = ctx;
        this.literals = literals;
        this.resolver = resolver;
    }

    @Override
    public NodeRef visitExp(RuntimeParser.ExpContext c) {
        return visit(c.baseExp());
    }

    @Override
    public NodeRef visitImplies(RuntimeParser.ImpliesContext c) {
        NodeRef left = c.logicExpLeft() != null ? visit(c.logicExpLeft()) : null;
        String opId = ctx.addOperatorNode("ImpliesOperatorNode");
        NodeRef right = c.logicExpRight() != null ? visit(c.logicExpRight()) : null;
        wireControl(left, opId, right);
        return NodeRef.single(opId);
    }

    @Override
    public NodeRef visitActivates(RuntimeParser.ActivatesContext c) {
        NodeRef left = c.logicExpLeft() != null ? visit(c.logicExpLeft()) : null;
        String opId = ctx.addOperatorNode("ActivatesOperatorNode");
        if (left != null) ctx.connect(left.exitId(), opId);
        if (c.featureOrFolderOnly() != null) {
            for (String targetId : resolveTerminalTargets(c.featureOrFolderOnly())) ctx.connect(opId, targetId);
        }
        return NodeRef.single(opId);
    }

    @Override
    public NodeRef visitNotWith(RuntimeParser.NotWithContext c) {
        NodeRef left = c.logicExpLeft() != null ? visit(c.logicExpLeft()) : null;
        String opId = ctx.addOperatorNode("NotWithOperatorNode");
        NodeRef right = c.logicExpRight() != null ? visit(c.logicExpRight()) : null;
        wireControl(left, opId, right);
        return NodeRef.single(opId);
    }

    @Override
    public NodeRef visitOnlyWith(RuntimeParser.OnlyWithContext c) {
        NodeRef left = c.logicExpLeft() != null ? visit(c.logicExpLeft()) : null;
        String opId = ctx.addOperatorNode("OnlyWithOperatorNode");
        if (left != null) ctx.connect(left.exitId(), opId);
        if (c.characteristicsOnly() != null) {
            for (String targetId : resolveTerminalTargets(c.characteristicsOnly())) ctx.connect(opId, targetId);
        }
        return NodeRef.single(opId);
    }

    @Override
    public NodeRef visitRemoves(RuntimeParser.RemovesContext c) {
        NodeRef left = c.logicExpLeft() != null ? visit(c.logicExpLeft()) : null;
        String opId = ctx.addOperatorNode("RemovesOperatorNode");
        if (left != null) ctx.connect(left.exitId(), opId);
        if (c.characteristicsOnly() != null) {
            for (String targetId : resolveTerminalTargets(c.characteristicsOnly())) ctx.connect(opId, targetId);
        }
        return NodeRef.single(opId);
    }

    @Override
    public NodeRef visitReadonly(RuntimeParser.ReadonlyContext c) {
        NodeRef left = c.logicExpLeft() != null ? visit(c.logicExpLeft()) : null;
        String opId = ctx.addOperatorNode("ReadOnlyOperatorNode");
        if (left != null) ctx.connect(left.exitId(), opId);
        if (c.featureOrFolderOnly() != null) {
            for (String targetId : resolveTerminalTargets(c.featureOrFolderOnly())) ctx.connect(opId, targetId);
        }
        return NodeRef.single(opId);
    }

    @Override
    public NodeRef visitEquivalent(RuntimeParser.EquivalentContext c) {
        NodeRef left = c.logicExpLeft() != null ? visit(c.logicExpLeft()) : null;
        String opId = ctx.addOperatorNode("EquivalenceOperatorNode");
        NodeRef right = c.logicExpRight() != null ? visit(c.logicExpRight()) : null;
        wireControl(left, opId, right);
        return NodeRef.single(opId);
    }

    @Override
    public NodeRef visitMakeMandatory(RuntimeParser.MakeMandatoryContext c) {
        NodeRef left = c.logicExpLeft() != null ? visit(c.logicExpLeft()) : null;
        String opId = ctx.addOperatorNode("MakeMandatoryOperatorNode");
        if (left != null) ctx.connect(left.exitId(), opId);
        if (c.makeMandatoryTarget() != null) {
            for (String targetId : resolveTerminalTargets(c.makeMandatoryTarget())) ctx.connect(opId, targetId);
        }
        return NodeRef.single(opId);
    }

    @Override
    public NodeRef visitSetInvisible(RuntimeParser.SetInvisibleContext c) {
        NodeRef left = c.logicExpLeft() != null ? visit(c.logicExpLeft()) : null;
        String opId = ctx.addOperatorNode("SetInvisibleOperatorNode");
        if (left != null) ctx.connect(left.exitId(), opId);
        if (c.setInvisibleTarget() != null) {
            for (String targetId : collectSetInvisibleTargets(c.setInvisibleTarget())) ctx.connect(opId, targetId);
        }
        return NodeRef.single(opId);
    }

    @Override
    public NodeRef visitSetUserInput(RuntimeParser.SetUserInputContext c) {
        NodeRef left = c.logicExpLeft() != null ? visit(c.logicExpLeft()) : null;
        String opId = ctx.addOperatorNode("SetUserInputOperatorNode");
        if (left != null) ctx.connect(left.exitId(), opId);
        if (c.setUserInputTarget() != null) {
            for (String targetId : resolveTerminalTargets(c.setUserInputTarget())) ctx.connect(opId, targetId);
        }
        return NodeRef.single(opId);
    }

    @Override
    public NodeRef visitNumericCompare(RuntimeParser.NumericCompareContext c) {
        if (c.numericOperand() == null) {
            throw new RuleExpressionException("Numeric comparison missing left operand: " + c.getText());
        }
        NodeRef left = visit(c.numericOperand());
        String cmpId = ctx.addOperatorNode(comparisonNodeType(c.numericCompareOperator()));
        NodeRef right = visitRightOfComparison(c);
        ctx.connect(left.exitId(), cmpId);
        ctx.connect(cmpId, right.entryId());
        return NodeRef.chain(left.entryId(), right.exitId());
    }

    private NodeRef visitRightOfComparison(RuntimeParser.NumericCompareContext c) {
        if (c.numericExpPart() != null) return visit(c.numericExpPart());
        if (c.numericMerger() != null) {
            throw new UnsupportedExpressionException("Numeric mergers (concat/avg) inside comparisons not " +
                    "implemented yet.");
        }
        if (c.multiModuleNumericExp() != null || c.multiModuleMixedExp() != null) {
            if (!(c.getParent() instanceof RuntimeParser.BaseExpContext)) {
                throw new RuleExpressionException(
                        "An aggregate equality must form its own rule — write "
                                + "(= $v_result_ : (?sum $v_a_)) as a separate rule and reference "
                                + "$v_result_ here instead: " + c.getText());
            }
            if (c.numericCompareOperator().EQUAL() == null) {
                throw new RuleExpressionException(
                        "Aggregates are only supported with '=' — capture the result first, e.g. "
                                + "(= $v_result_ : (?sum $v_a_)): " + c.getText());
            }
            if (c.numericOperand().VAR() == null) {
                throw new RuleExpressionException(
                        "The aggregate result must be captured in a numeric variable on the left of '=': "
                                + c.getText());
            }
            if (c.multiModuleNumericExp() != null) {
                return buildAggregate(
                        aggregateNodeType(c.multiModuleNumericExp().multiModuleNumericOperator()),
                        c.multiModuleNumericExp(), true);
            }
            return buildAggregate("MCountOperatorNode", c.multiModuleMixedExp(), false);
        }
        throw new RuleExpressionException("Numeric comparison missing right operand: " + c.getText());
    }

    private String comparisonNodeType(RuntimeParser.NumericCompareOperatorContext op) {
        if (op.EQUAL() != null) return "EqualsOperatorNode";
        if (op.NOTEQUAL() != null) return "NotEqualOperatorNode";
        if (op.GREATER() != null) return "GreaterThanOperatorNode";
        if (op.GREATEREQUAL() != null) return "GreaterThanOrEqualOperatorNode";
        if (op.LESS() != null) return "LessThanOperatorNode";
        if (op.LESSEQUAL() != null) return "LessThanOrEqualOperatorNode";
        throw new RuleExpressionException("Unknown comparison operator: " + op.getText());
    }

    @Override
    public NodeRef visitDefaultAssignment(RuntimeParser.DefaultAssignmentContext c) {
        if (c.VAR() == null) {
            throw new RuleExpressionException("Default assignment missing target variable: " + c.getText());
        }
        RuleElementRef varRef = stripSigilAndResolve(c.VAR(), "$v");
        String varId = ctx.addRefNode(varRef);
        String eqId = ctx.addOperatorNode("EqualsOperatorNode");
        ctx.connect(varId, eqId);
        if (c.defaultTarget() == null) {
            throw new RuleExpressionException("Default assignment missing value: " + c.getText());
        }
        NodeRef target = visit(c.defaultTarget());
        ctx.connect(eqId, target.entryId());
        return NodeRef.single(varId);
    }

    @Override
    public NodeRef visitDefaultTarget(RuntimeParser.DefaultTargetContext c) {
        if (c.CONST() != null) return resolveConstTerminal(c.CONST());
        if (c.VAR() != null) {
            RuleElementRef ref = stripSigilAndResolve(c.VAR(), "$v");
            return NodeRef.single(ctx.addRefNode(ref));
        }
        if (c.numericExp() != null) return visit(c.numericExp());
        if (c.numericTerminalExp() != null) throw dateRulesDisabled("dateToday");
        if (c.numericMerger() != null) {
            throw new UnsupportedExpressionException("Numeric mergers (concat/avg) in assignments not implemented " +
                    "yet.");
        }
        if (c.USER_INPUT() != null) {
            throw new UnsupportedExpressionException("userInput in defaultAssignment not implemented yet.");
        }
        throw new RuleExpressionException("Empty default-assignment target: " + c.getText());
    }

    @Override
    public NodeRef visitNumericExp(RuntimeParser.NumericExpContext c) {
        if (c.numericOperator1() != null) return buildUnaryArith(c);
        if (c.numericOperator2() != null) return buildBinaryArith(c);
        if (c.numericOperatorDirected() != null) return buildDirectedArith(c);
        throw new RuleExpressionException("Unrecognized numeric expression: " + c.getText());
    }

    private NodeRef buildUnaryArith(RuntimeParser.NumericExpContext c) {
        RuntimeParser.NumericOperator1Context op = c.numericOperator1();
        if (op.NUM_EXTRACT() != null) {
            throw dateRulesDisabled("extract");
        }
        ArithmeticOperator arithOp;
        if (op.NUM_SQRT() != null) arithOp = ArithmeticOperator.SQRT;
        else if (op.NUM_SQUARE() != null) arithOp = ArithmeticOperator.SQUARE;
        else if (op.NUM_CEIL() != null) arithOp = ArithmeticOperator.ROUND_UP;
        else if (op.NUM_FLOOR() != null) arithOp = ArithmeticOperator.ROUND_DOWN;
        else throw new RuleExpressionException("Unknown unary numeric operator: " + op.getText());
        List<RuntimeParser.NumericExpPartContext> parts = c.numericExpPart();
        if (parts.size() != 1) {
            throw new RuleExpressionException(arithOp + " requires exactly 1 operand, got " + parts.size());
        }
        String opId = ctx.reserveNodeId();
        NodeRef operand = visit(parts.get(0));
        ctx.setArithmeticDetail(opId, arithOp, List.of(operand.entryId()), CalculationDirection.UNIDIRECTIONAL);
        ctx.connect(opId, operand.entryId());
        return NodeRef.single(opId);
    }

    private NodeRef buildBinaryArith(RuntimeParser.NumericExpContext c) {
        RuntimeParser.NumericOperator2Context op = c.numericOperator2();
        if (op.NUM_ASSIGN_DATE() != null) throw dateRulesDisabled("assignDate");
        if (op.NUM_ADD_DATE() != null) throw dateRulesDisabled("addDate");
        if (op.NUM_DIFF_DATE() != null) throw dateRulesDisabled("diffDate");
        ArithmeticOperator arithOp;
        if (op.NUM_SUBTRACT() != null) arithOp = ArithmeticOperator.SUB;
        else if (op.NUM_DIVIDE() != null) arithOp = ArithmeticOperator.DIVISION;
        else throw new RuleExpressionException("Unknown binary numeric operator: " + op.getText());
        List<RuntimeParser.NumericExpPartContext> parts = c.numericExpPart();
        if (parts.size() != 2) {
            throw new RuleExpressionException(arithOp + " requires exactly 2 operands, got " + parts.size());
        }
        String opId = ctx.reserveNodeId();
        List<String> operandIds = new ArrayList<>();
        for (RuntimeParser.NumericExpPartContext part : parts) {
            NodeRef ref = visit(part);
            operandIds.add(ref.entryId());
        }
        ctx.setArithmeticDetail(opId, arithOp, operandIds, CalculationDirection.UNIDIRECTIONAL);
        for (String operandId : operandIds) {
            ctx.connect(opId, operandId);
        }
        return NodeRef.single(opId);
    }

    private NodeRef buildDirectedArith(RuntimeParser.NumericExpContext c) {
        RuntimeParser.NumericOperatorDirectedContext op = c.numericOperatorDirected();
        ArithmeticOperator arithOp;
        if (op.NUM_ADD() != null) arithOp = ArithmeticOperator.SUM;
        else if (op.NUM_MULTIPLY() != null) arithOp = ArithmeticOperator.MUL;
        else throw new RuleExpressionException("Unknown directed numeric operator: " + op.getText());
        List<RuntimeParser.NumericExpPartContext> parts = c.numericExpPart();
        if (parts.size() < 2) {
            throw new RuleExpressionException(arithOp + " requires at least 2 operands, got " + parts.size());
        }
        String opId = ctx.reserveNodeId();
        List<String> operandIds = new ArrayList<>();
        for (RuntimeParser.NumericExpPartContext part : parts) {
            NodeRef ref = visit(part);
            operandIds.add(ref.entryId());
        }
        CalculationDirection direction = (parts.size() == 2)
                ? CalculationDirection.BIDIRECTIONAL
                : CalculationDirection.UNIDIRECTIONAL;
        ctx.setArithmeticDetail(opId, arithOp, operandIds, direction);
        for (String operandId : operandIds) {
            ctx.connect(opId, operandId);
        }
        return NodeRef.single(opId);
    }

    @Override
    public NodeRef visitNumericExpPart(RuntimeParser.NumericExpPartContext c) {
        if (c.numericExp() != null) return visit(c.numericExp());
        if (c.numericOperand() != null) return visit(c.numericOperand());
        if (c.numericTerminalExp() != null) throw dateRulesDisabled("dateToday");
        throw new RuleExpressionException("Empty numeric expression part");
    }

    /*
     * DATE-RULES-DISABLED (2026-05-28)
     *
     * The CPQ backend rejects date-operator rules whose operands are DATE variables with
     *   409 CONFLICT_IN_JOURNAL — "Variable has not been resolved yet. Call to
     *   setReferenceObject() is required before calling this method"
     * Confirmed empirically: same wire shape works for NUMBER variables; substituting a
     * literal date (e.g. <2026-01-01:DATE>) for the date-variable operand also works.
     * The bug is on the BE's date-variable resolution path — not on our wire format, not
     * on the wrapper (ConditionalNumericVariableNode is what the FE uses too), not on
     * variable creation (FE's ApiProductStructureDateVariable spec is just as minimal as
     * our POST).
     *
     * A frontend change is in flight that makes date variables work end-to-end. Port the
     * equivalent BE-side fix into this service once that lands, then uncomment the
     * helpers below and the corresponding sites in:
     *   - NodeDetailFactory.dateOperatorNode
     *   - RuleBuildContext.setDateOperatorDetail
     *   - RuleSerializationService (5 NODETYPE_TO_TOKEN entries, renderDateOpWithMode,
     *     isDateOpWithMode, the date branches in renderValueSubtree)
     *   - GrammarCheatsheet (DATE OPERATORS section + examples 11-14)
     *   - chatbot-prompt-basic.txt (two date examples)
     * And restore the throw-sites above (buildBinaryArith, buildUnaryArith,
     * visitDefaultTarget, visitNumericExpPart) to call buildDateExpression / visit.
     */
    private RuntimeException dateRulesDisabled(String operatorName) {
        return new UnsupportedExpressionException(
                "Date rules currently disabled. '" + operatorName + "' is parseable but the CPQ "
                        + "backend rejects rules that reference a DATE variable as an operand with "
                        + "409 CONFLICT_IN_JOURNAL (\"Variable has not been resolved yet. Call to "
                        + "setReferenceObject()...\"). Awaiting frontend port. See DATE-RULES-DISABLED "
                        + "comment in RuleExpressionVisitor.");
    }

    /*
    @Override
    public NodeRef visitNumericTerminalExp(RuntimeParser.NumericTerminalExpContext c) {
      if (c.numericOperator0() != null) return visit(c.numericOperator0());
      throw new RuleExpressionException("Empty numericTerminalExp");
    }

    @Override
    public NodeRef visitNumericOperator0(RuntimeParser.NumericOperator0Context c) {
      if (c.NUM_DATE_TODAY() != null) {
        return NodeRef.single(ctx.addOperatorNode("TodayDateTimeOperatorNode"));
      }
      throw new RuleExpressionException("Unknown numericOperator0: " + c.getText());
    }

    private NodeRef buildDateExpression(RuntimeParser.NumericExpContext c,
                                        TerminalNode opToken,
                                        DateOperator dateOp,
                                        int expectedOperandCount) {
      DateMode mode = extractDateMode(opToken, dateOp);
      List<RuntimeParser.NumericExpPartContext> parts = c.numericExpPart();
      if (parts.size() != expectedOperandCount) {
        throw new RuleExpressionException(
                dateOp + " requires exactly " + expectedOperandCount + " operand(s), got " + parts.size());
      }
      String opId = ctx.reserveNodeId();
      List<String> operandIds = new ArrayList<>();
      for (RuntimeParser.NumericExpPartContext part : parts) {
        operandIds.add(visit(part).entryId());
      }
      ctx.setDateOperatorDetail(opId, dateOp, mode);
      for (String operandId : operandIds) {
        ctx.connect(opId, operandId);
      }
      return NodeRef.single(opId);
    }

    private DateMode extractDateMode(TerminalNode opToken, DateOperator dateOp) {
      String text = opToken.getText();
      int firstUnderscore = text.indexOf('_');
      if (firstUnderscore < 0) {
        throw new RuleExpressionException(
                "Date operator '" + dateOp + "' requires a mode suffix, e.g. '"
                        + text + "_DAYS_'. Valid modes: " + Arrays.toString(DateMode.values()));
      }
      int lastUnderscore = text.lastIndexOf('_');
      String modeName = text.substring(firstUnderscore + 1, lastUnderscore);
      try {
        return DateMode.valueOf(modeName);
      } catch (IllegalArgumentException e) {
        throw new RuleExpressionException(
                "Unknown date mode '" + modeName + "' for operator '" + dateOp
                        + "'. Valid modes: " + Arrays.toString(DateMode.values()));
      }
    }
    */

    @Override
    public NodeRef visitNumericOperand(RuntimeParser.NumericOperandContext c) {
        if (c.VAR() != null) {
            RuleElementRef ref = stripSigilAndResolve(c.VAR(), "$v");
            return NodeRef.single(ctx.addRefNode(ref));
        }
        if (c.CONST() != null) return resolveConstTerminal(c.CONST());
        if (c.UNIT_OFFERPARAM() != null) {
            throw new UnsupportedExpressionException("Offer params ($o) not implemented yet.");
        }
        throw new RuleExpressionException("Empty numeric operand");
    }

    @Override
    public NodeRef visitLogicExpLeft(RuntimeParser.LogicExpLeftContext c) {
        if (c.logicExpBase() != null) return visit(c.logicExpBase());
        if (c.VAR() != null) {
            RuleElementRef ref = stripSigilAndResolve(c.VAR(), "$v");
            return NodeRef.single(ctx.addRefNode(ref));
        }
        if (c.CONST() != null) return resolveConstTerminal(c.CONST());
        if (c.logicMerger() != null) {
            if (c.BR_OPEN() == null) {
                throw new RuleExpressionException(
                        "Bare merger '" + c.logicMerger().getText()
                                + "' must wrap its operands in parentheses, e.g. ("
                                + c.logicMerger().getText() + " $c_a_ $c_b_)");
            }
            return buildMerger(c);
        }
        throw new RuleExpressionException("Empty logicExpLeft");
    }

    @Override
    public NodeRef visitLogicExpRight(RuntimeParser.LogicExpRightContext c) {
        if (c.logicExpBase() != null) return visit(c.logicExpBase());
        if (c.defaultAssignment() != null) return visit(c.defaultAssignment());
        if (c.VAR() != null) {
            RuleElementRef ref = stripSigilAndResolve(c.VAR(), "$v");
            return NodeRef.single(ctx.addRefNode(ref));
        }
        if (c.logicSplitter() != null) {
            if (c.BR_OPEN() == null) {
                throw new RuleExpressionException(
                        "Bare splitter '" + c.logicSplitter().getText()
                                + "' must wrap its targets in parentheses, e.g. ("
                                + c.logicSplitter().getText() + " $f_a_ $f_b_)");
            }
            return buildSplitter(splitterNodeType(c.logicSplitter()), c.logicExpRight());
        }
        throw new RuleExpressionException("Empty logicExpRight");
    }

    @Override
    public NodeRef visitLogicExpBase(RuntimeParser.LogicExpBaseContext c) {
        if (c.CHARACTERISTIC() != null) return resolveAndAdd(c.CHARACTERISTIC(), "$c");
        if (c.FEATURE() != null) return resolveAndAdd(c.FEATURE(), "$f");
        if (c.DIRECTORY() != null) return resolveAndAdd(c.DIRECTORY(), "$d");
        if (c.UNIT_PRODUCT() != null) return resolveAndAdd(c.UNIT_PRODUCT(), "$p");
        if (c.UNIT_MODULE() != null) return resolveAndAdd(c.UNIT_MODULE(), "$m");
        if (c.UNIT_BEDINGUNGSELEMENT() != null) return resolveAndAdd(c.UNIT_BEDINGUNGSELEMENT(), "$b");
        if (c.UNIT_PRODUCT_FINDER() != null) {
            throw new UnsupportedExpressionException("Product finders ($pf) not implemented yet.");
        }
        if (c.numericCompare() != null) return visit(c.numericCompare());
        if (c.negation() != null) return visit(c.negation());
        throw new RuleExpressionException("Empty logicExpBase: " + c.getText());
    }

    @Override
    public NodeRef visitNegation(RuntimeParser.NegationContext c) {
        TerminalNode token = firstSigilToken(c);
        RuleElementRef ref = stripSigilAndResolve(token, inferSigil(token));
        if (ref.isVariable()) {
            throw new RuleExpressionException(
                    "Cannot negate '" + token.getText() + "': negation (not ...) applies only to "
                            + "attribute/feature/product conditions, not numeric variables. For a numeric "
                            + "condition use a comparison, e.g. (<= $v_x_ : <220:LONG>).");
        }
        return NodeRef.single(ctx.addRefNode(ref, true));
    }

    private TerminalNode firstSigilToken(ParserRuleContext c) {
        for (int i = 0; i < c.getChildCount(); i++) {
            ParseTree child = c.getChild(i);
            if (child instanceof TerminalNode token && token.getText().startsWith("$")) {
                return token;
            }
        }
        throw new RuleExpressionException("Negation is missing its operand: " + c.getText());
    }

    private String inferSigil(TerminalNode token) {
        String text = token.getText();
        if (text.startsWith("$v")) return "$v";
        if (text.startsWith("$c")) return "$c";
        if (text.startsWith("$f")) return "$f";
        if (text.startsWith("$d")) return "$d";
        if (text.startsWith("$pdef")) return "$pdef";
        if (text.startsWith("$pf")) return "$pf";
        if (text.startsWith("$p")) return "$p";
        if (text.startsWith("$mdef")) return "$mdef";
        if (text.startsWith("$m")) return "$m";
        if (text.startsWith("$t")) return "$t";
        if (text.startsWith("$bdef")) return "$bdef";
        if (text.startsWith("$b")) return "$b";
        if (text.startsWith("$o")) return "$o";
        throw new RuleExpressionException("Cannot infer sigil from token: " + text);
    }

    @Override
    public NodeRef visitImpliesAsDefault(RuntimeParser.ImpliesAsDefaultContext c) {
        NodeRef left = c.logicExpLeft() != null ? visit(c.logicExpLeft()) : null;
        String opId = ctx.addImpliesAsDefaultNode();
        NodeRef right = c.logicExpRight() != null ? visit(c.logicExpRight()) : null;
        wireControl(left, opId, right);
        return NodeRef.single(opId);
    }

    @Override
    public NodeRef visitBasedOn(RuntimeParser.BasedOnContext c) {
        throw new UnsupportedExpressionException("basedOn not implemented yet.");
    }

    @Override
    public NodeRef visitShowHint(RuntimeParser.ShowHintContext c) {
        throw new UnsupportedExpressionException("showHint not implemented yet.");
    }

    @Override
    public NodeRef visitInfluences(RuntimeParser.InfluencesContext c) {
        throw new UnsupportedExpressionException("influences not implemented yet.");
    }

    @Override
    public NodeRef visitConsistsOf(RuntimeParser.ConsistsOfContext c) {
        throw new UnsupportedExpressionException("?consists not implemented yet.");
    }

    @Override
    public NodeRef visitSetsComplex(RuntimeParser.SetsComplexContext c) {
        throw new UnsupportedExpressionException("?asgn / ?set / ?mcor complex form not implemented yet.");
    }

    @Override
    public NodeRef visitSets(RuntimeParser.SetsContext c) {
        throw new UnsupportedExpressionException("?asgn / ?set / ?mcor not implemented yet.");
    }

    @Override
    public NodeRef visitIncludes(RuntimeParser.IncludesContext c) {
        throw new UnsupportedExpressionException("textIncl not implemented yet.");
    }

    @Override
    public NodeRef visitSetCardinality(RuntimeParser.SetCardinalityContext c) {
        throw new UnsupportedExpressionException("?cardinality not implemented yet.");
    }

    @Override
    public NodeRef visitSetGlobalWorkflow(RuntimeParser.SetGlobalWorkflowContext c) {
        throw new UnsupportedExpressionException("setGlobalWorkflow not implemented yet.");
    }

    @Override
    public NodeRef visitBundleContains(RuntimeParser.BundleContainsContext c) {
        throw new UnsupportedExpressionException("bundleContains not implemented yet.");
    }

    @Override
    public NodeRef visitStandaloneNode(RuntimeParser.StandaloneNodeContext c) {
        throw new UnsupportedExpressionException("Standalone-node expressions don't form a rule (they're used " +
                "elsewhere for syntax validation).");
    }

    @Override
    public NodeRef visitMultiModuleNumericExp(RuntimeParser.MultiModuleNumericExpContext c) {
        throw new RuleExpressionException(
                "An aggregate cannot stand alone — capture its result in a variable, e.g. "
                        + "(= $v_total_ : " + c.getText() + ")");
    }

    @Override
    public NodeRef visitMultiModuleMixedExp(RuntimeParser.MultiModuleMixedExpContext c) {
        throw new RuleExpressionException(
                "An aggregate cannot stand alone — capture its result in a variable, e.g. "
                        + "(= $v_count_ : " + c.getText() + ")");
    }

    private void wireControl(NodeRef left, String opId, NodeRef right) {
        if (left != null) ctx.connect(left.exitId(), opId);
        if (right != null) ctx.connect(opId, right.entryId());
    }

    private NodeRef buildMerger(RuntimeParser.LogicExpLeftContext c) {
        String mergerType = mergerNodeType(c.logicMerger());
        List<RuntimeParser.LogicExpLeftContext> operands = c.logicExpLeft();
        if (operands.size() < 2) {
            throw new RuleExpressionException(mergerType + " requires at least 2 operands, got " + operands.size());
        }
        String mergerId = ctx.addOperatorNode(mergerType);
        for (RuntimeParser.LogicExpLeftContext operand : operands) {
            ctx.connect(visit(operand).exitId(), mergerId);
        }
        return NodeRef.single(mergerId);
    }

    private NodeRef buildAggregate(String nodeType, ParserRuleContext c, boolean numericOnly) {
        String aggId = ctx.addMultiModuleNode(nodeType);
        int operands = 0;
        for (int i = 0; i < c.getChildCount(); i++) {
            ParseTree child = c.getChild(i);
            if (child instanceof TerminalNode token && token.getText().startsWith("$")) {
                RuleElementRef ref = stripSigilAndResolve(token, inferSigil(token));
                if (numericOnly && !ref.isVariable()) {
                    throw new RuleExpressionException(
                            nodeType + " accepts only numeric variables ($v) as operands, got '"
                                    + token.getText() + "'");
                }
                ctx.connect(aggId, ctx.addRefNode(ref));
                operands++;
            }
        }
        if (operands == 0) {
            throw new RuleExpressionException(nodeType + " requires at least 1 operand: " + c.getText());
        }
        return NodeRef.single(aggId);
    }

    private String aggregateNodeType(RuntimeParser.MultiModuleNumericOperatorContext op) {
        if (op.MULTI_SUM() != null) return "MSumOperatorNode";
        if (op.MULTI_MIN() != null) return "MMinOperatorNode";
        if (op.MULTI_MAX() != null) return "MMaxOperatorNode";
        if (op.MULTI_MEAN() != null) return "MAverageOperatorNode";
        throw new RuleExpressionException("Unknown aggregate operator: " + op.getText());
    }

    private NodeRef buildSplitter(String splitterType, List<? extends ParseTree> targets) {
        if (targets.size() < 2) {
            throw new RuleExpressionException(splitterType + " requires at least 2 targets, got " + targets.size());
        }
        String splitterId = ctx.addOperatorNode(splitterType);
        for (ParseTree target : targets) {
            ctx.connect(splitterId, visit(target).entryId());
        }
        return NodeRef.single(splitterId);
    }

    private String mergerNodeType(RuntimeParser.LogicMergerContext m) {
        if (m.LOGIC_AND_MERGER() != null) return "AndMergerNode";
        if (m.LOGIC_OR_MERGER() != null) return "OrMergerNode";
        if (m.LOGIC_XOR_MERGER() != null) return "XorMergerNode";
        throw new RuleExpressionException("Unknown merger operator: " + m.getText());
    }

    private String splitterNodeType(RuntimeParser.LogicSplitterContext s) {
        if (s.LOGIC_AND_SPLITTER() != null) return "AndSplitterNode";
        if (s.LOGIC_OR_SPLITTER() != null) return "OrSplitterNode";
        if (s.LOGIC_XOR_SPLITTER() != null) return "XorSplitterNode";
        throw new RuleExpressionException("Unknown splitter operator: " + s.getText());
    }

    private List<String> resolveTerminalTargets(ParserRuleContext c) {
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < c.getChildCount(); i++) {
            ParseTree child = c.getChild(i);
            if (child instanceof TerminalNode token && token.getText().startsWith("$")) {
                ids.add(resolveAndAdd(token, inferSigil(token)).entryId());
            }
        }
        if (ids.isEmpty()) {
            throw new RuleExpressionException("Missing target");
        }
        return ids;
    }

    private List<String> collectSetInvisibleTargets(RuntimeParser.SetInvisibleTargetContext c) {
        if (c.FEATURE() != null) return List.of(resolveAndAdd(c.FEATURE(), "$f").entryId());
        if (c.CHARACTERISTIC() != null) return List.of(resolveAndAdd(c.CHARACTERISTIC(), "$c").entryId());
        if (c.DIRECTORY() != null) return List.of(resolveAndAdd(c.DIRECTORY(), "$d").entryId());
        List<String> ids = new ArrayList<>();
        for (RuntimeParser.SetInvisibleTargetContext child : c.setInvisibleTarget()) {
            ids.addAll(collectSetInvisibleTargets(child));
        }
        if (ids.isEmpty()) {
            throw new RuleExpressionException("Empty setInvisible target");
        }
        return ids;
    }

    private NodeRef resolveAndAdd(TerminalNode token, String expectedSigil) {
        RuleElementRef ref = stripSigilAndResolve(token, expectedSigil);
        return NodeRef.single(ctx.addRefNode(ref));
    }

    private NodeRef resolveAndAdd(List<TerminalNode> tokens, String expectedSigil) {
        if (tokens == null || tokens.isEmpty()) {
            throw new RuleExpressionException("Expected token with sigil " + expectedSigil + " but found none");
        }
        return resolveAndAdd(tokens.get(0), expectedSigil);
    }

    private RuleElementRef stripSigilAndResolve(TerminalNode token, String expectedSigil) {
        String text = token.getText();
        if (!text.startsWith(expectedSigil)) {
            throw new RuleExpressionException(
                    "Expected " + expectedSigil + " token but found '" + text + "'");
        }
        String suffix = text.substring(expectedSigil.length());
        if (suffix.isEmpty()) {
            throw new RuleExpressionException(
                    "Bare sigil " + expectedSigil + " has no name — use " + expectedSigil
                            + "_<name>_ or " + expectedSigil + "\"<name>\"");
        }
        String nameOrId;
        if (suffix.startsWith("\"") && suffix.endsWith("\"") && suffix.length() >= 2) {
            nameOrId = suffix.substring(1, suffix.length() - 1);
            if (nameOrId.isEmpty()) {
                throw new RuleExpressionException(
                        "Empty quoted name in " + expectedSigil + "\"\" — provide a name between the quotes");
            }
        } else if (suffix.startsWith("_") && suffix.endsWith("_") && suffix.length() >= 3) {
            nameOrId = suffix.substring(1, suffix.length() - 1);
        } else {
            throw new RuleExpressionException(
                    "Expected " + expectedSigil + "_<name>_ or " + expectedSigil
                            + "\"<name>\" pattern but got '" + text + "'");
        }
        try {
            return resolver.resolve(nameOrId, expectedSigil);
        } catch (RuntimeException e) {
            throw new RuleExpressionException(
                    "Cannot resolve " + text + ": " + e.getMessage(), e);
        }
    }

    private NodeRef resolveConstTerminal(TerminalNode token) {
        String text = token.getText();
        if (!text.startsWith("const")) {
            throw new RuleExpressionException("Expected const token but found '" + text + "'");
        }
        String suffix = text.substring("const".length());
        if (suffix.isEmpty()) {
            throw new RuleExpressionException(
                    "Bare 'const' has no value. Use <value:type> inline syntax for literals (e.g. <500:LONG>).");
        }
        if (!suffix.startsWith("_") || !suffix.endsWith("_")) {
            throw new RuleExpressionException("Malformed const token: " + text);
        }
        String fullPlaceholder = text;
        LiteralValue literal = literals.get(fullPlaceholder);
        if (literal == null) {
            throw new RuleExpressionException(
                    "Unknown constant placeholder '" + fullPlaceholder
                            + "'. Use <value:type> inline syntax to declare literals.");
        }
        return NodeRef.single(ctx.addConstantNode(literal.value(), literal.type()));
    }
}
