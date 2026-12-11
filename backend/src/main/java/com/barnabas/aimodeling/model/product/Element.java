package com.barnabas.aimodeling.model.product;

import java.util.List;

public record Element(
        String id,
        String name,
        String parentId,
        List<String> traits,
        String type,
        String cardinality,
        String linkedQuantity) {
}
