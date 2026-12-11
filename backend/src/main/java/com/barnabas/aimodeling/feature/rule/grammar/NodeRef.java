package com.barnabas.aimodeling.feature.rule.grammar;

public record NodeRef(String entryId, String exitId) {
    public static NodeRef single(String id) {
        return new NodeRef(id, id);
    }

    public static NodeRef chain(String entry, String exit) {
        return new NodeRef(entry, exit);
    }
}
