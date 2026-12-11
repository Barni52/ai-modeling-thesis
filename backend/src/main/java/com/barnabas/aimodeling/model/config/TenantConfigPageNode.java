package com.barnabas.aimodeling.model.config;

import java.util.List;

public record TenantConfigPageNode(String id, String name, List<TenantConfigPageNode> children) {
}
