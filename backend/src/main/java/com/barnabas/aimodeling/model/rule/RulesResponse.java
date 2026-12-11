package com.barnabas.aimodeling.model.rule;

import java.util.List;

public record RulesResponse(List<Rule> rules, List<RuleGroup> groups) {
}
