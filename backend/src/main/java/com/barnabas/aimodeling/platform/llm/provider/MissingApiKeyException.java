package com.barnabas.aimodeling.platform.llm.provider;

public class MissingApiKeyException extends RuntimeException {
    public MissingApiKeyException(Provider provider, String propertyName) {
        super("Missing API key for provider " + provider + " (property '" + propertyName + "' is blank)");
    }
}
