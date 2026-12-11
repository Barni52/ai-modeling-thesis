package com.barnabas.aimodeling.model.changelog.journal;

import com.barnabas.aimodeling.model.changelog.PropChange;

import java.util.List;
import java.util.Map;

public record TurnFileDiff(
        boolean createdInTurn,
        List<String> addedElementIds,
        List<String> changedElementIds,
        List<String> removedElementIds,
        Map<String, List<PropChange>> changedProps,
        List<String> addedRuleIds,
        List<String> changedRuleIds,
        List<String> removedRuleIds,
        List<String> addedGroupIds,
        List<String> changedGroupIds,
        List<String> removedGroupIds
) {

    public boolean isEmpty() {
        return addedElementIds.isEmpty() && changedElementIds.isEmpty() && removedElementIds.isEmpty()
                && addedRuleIds.isEmpty() && changedRuleIds.isEmpty() && removedRuleIds.isEmpty()
                && addedGroupIds.isEmpty() && changedGroupIds.isEmpty() && removedGroupIds.isEmpty();
    }

    public boolean hasRemovals() {
        return !removedElementIds.isEmpty();
    }
}
