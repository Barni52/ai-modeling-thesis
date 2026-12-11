package com.barnabas.aimodeling.feature.rule.grammar;

import com.barnabas.aimodeling.model.rule.RuleElementRef;

@FunctionalInterface
public interface RefResolver {
  RuleElementRef resolve(String nameOrId, String sigil);
}
