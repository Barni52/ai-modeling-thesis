package com.barnabas.aimodeling.model.rule;

import java.util.List;

public record RuleBulkRequest(
        List<RuleGroup> groupsToAdd,
        List<RuleGroup> groupsToUpdate,
        List<String> groupsToDelete,
        List<RuleInsert> rulesToAdd,
        List<Rule> rulesToUpdate,
        List<String> rulesToDelete
) {
}
