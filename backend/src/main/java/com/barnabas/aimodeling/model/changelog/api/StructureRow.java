package com.barnabas.aimodeling.model.changelog.api;

import com.barnabas.aimodeling.model.changelog.PropChange;

import java.util.List;

public record StructureRow(
        String id,
        String name,
        String parentId,
        StructureRowKind kind,
        ChangeRowStatus status,
        List<PropChange> changedProps,
        int depth
) {
}
