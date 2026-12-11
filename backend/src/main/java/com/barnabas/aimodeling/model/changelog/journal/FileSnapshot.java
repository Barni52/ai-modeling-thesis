package com.barnabas.aimodeling.model.changelog.journal;

import com.barnabas.aimodeling.model.rule.Rule;
import com.barnabas.aimodeling.model.rule.RuleGroup;
import com.barnabas.aimodeling.model.structuralrule.DefinitionInfo;

import java.util.List;
import java.util.Map;

public record FileSnapshot(
        String filePath,
        List<Map<String, Object>> elements,
        List<Rule> rules,
        List<RuleGroup> groups,
        DefinitionInfo definition
) {
}
