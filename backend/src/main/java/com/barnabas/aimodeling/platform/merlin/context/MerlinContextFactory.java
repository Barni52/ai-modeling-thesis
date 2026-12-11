package com.barnabas.aimodeling.platform.merlin.context;

import com.barnabas.aimodeling.platform.merlin.auth.MerlinTokenRegistry;
import org.springframework.stereotype.Component;

@Component
public class MerlinContextFactory {

    private final MerlinTokenRegistry tokenRegistry;

    public MerlinContextFactory(MerlinTokenRegistry tokenRegistry) {
        this.tokenRegistry = tokenRegistry;
    }

    public MerlinContext create(String workspaceId) {
        return new MerlinContext(workspaceId, tokenRegistry.get(workspaceId));
    }
}
