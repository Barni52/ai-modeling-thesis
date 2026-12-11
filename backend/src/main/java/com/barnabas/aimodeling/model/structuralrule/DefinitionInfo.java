package com.barnabas.aimodeling.model.structuralrule;

import java.util.List;

public record DefinitionInfo(
        List<BasedOnEntry> basedOn,
        List<InfluenceEntry> influences,
        List<ConsistsOfEntry> consistsOf
) {
}
