package com.barnabas.aimodeling.chat;

import com.barnabas.aimodeling.feature.rule.grammar.RenderParseResult;
import com.barnabas.aimodeling.feature.rule.grammar.RuleExpressionParser;
import com.barnabas.aimodeling.feature.rule.serializer.RuleGlossRenderer;
import com.barnabas.aimodeling.model.rule.ElementMeta;
import com.barnabas.aimodeling.model.rule.NodeDetail;
import com.barnabas.aimodeling.model.rule.RenderedRule;
import com.barnabas.aimodeling.model.rule.Rule;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class RuleReferenceResolver {

    private final RuleExpressionParser ruleExpressionParser;
    private final RuleGlossRenderer glossRenderer;

    public RuleReferenceResolver(RuleExpressionParser ruleExpressionParser, RuleGlossRenderer glossRenderer) {
        this.ruleExpressionParser = ruleExpressionParser;
        this.glossRenderer = glossRenderer;
    }

    public List<RenderedRule> resolve(String text) {
        Set<String> expressions = RuleReferenceMarker.extractExpressions(text);
        if (expressions.isEmpty()) {
            return null;
        }
        List<RenderedRule> rendered = new ArrayList<>();
        for (String expression : expressions) {
            RenderedRule card = renderOne(expression);
            if (card != null) {
                rendered.add(card);
            }
        }
        return rendered.isEmpty() ? null : rendered;
    }

    private RenderedRule renderOne(String expression) {
        try {
            RenderParseResult parsed = ruleExpressionParser.parseForRendering(expression);
            Rule graph = parsed.rule();
            Map<String, ElementMeta> metadata = buildMetadata(graph, parsed.kindByName());
            return new RenderedRule(expression, graph, expression, safeGloss(graph), metadata);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private String safeGloss(Rule rule) {
        try {
            return glossRenderer.glossRuleWithInlineNames(rule);
        } catch (RuntimeException e) {
            return "";
        }
    }

    private Map<String, ElementMeta> buildMetadata(Rule rule, Map<String, String> kindByName) {
        Map<String, ElementMeta> metadata = new LinkedHashMap<>();
        if (rule.nodeDetails() == null) {
            return metadata;
        }
        for (NodeDetail nd : rule.nodeDetails()) {
            String refId = nd.refId();
            if (refId == null || metadata.containsKey(refId)) {
                continue;
            }
            metadata.put(refId, new ElementMeta(refId, null, kindOf(nd, kindByName.get(refId))));
        }
        return metadata;
    }

    private String kindOf(NodeDetail nd, String sigilKind) {
        if ("ConditionalNumericVariableNode".equals(nd.type())) {
            return "VARIABLE";
        }
        if ("RuletreeReferenceNode".equals(nd.type())) {
            return "PRODUCT";
        }
        return sigilKind != null ? sigilKind : "CHARACTERISTIC";
    }
}
