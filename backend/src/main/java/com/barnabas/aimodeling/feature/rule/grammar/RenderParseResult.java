package com.barnabas.aimodeling.feature.rule.grammar;

import com.barnabas.aimodeling.model.rule.Rule;

import java.util.Map;

public record RenderParseResult(Rule rule, Map<String, String> kindByName) {
}
