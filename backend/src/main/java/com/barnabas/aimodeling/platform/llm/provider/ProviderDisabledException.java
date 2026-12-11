package com.barnabas.aimodeling.platform.llm.provider;

public class ProviderDisabledException extends RuntimeException {
    public ProviderDisabledException(Provider provider, String propertyName) {
        super("Provider " + provider + " is disabled (property '" + propertyName + "' is false)");
    }
}
