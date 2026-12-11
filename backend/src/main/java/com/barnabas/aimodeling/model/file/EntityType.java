package com.barnabas.aimodeling.model.file;

public enum EntityType {
    PRODUCT("product", "PRODUCT"),
    KNOWLEDGE_MODULE("knowledgemodule", "KNOWLEDGE_MODULE");

    private final String urlSegment;
    private final String fileTypeString;

    EntityType(String urlSegment, String fileTypeString) {
        this.urlSegment = urlSegment;
        this.fileTypeString = fileTypeString;
    }

    public String urlSegment() {
        return urlSegment;
    }

    public String fileTypeString() {
        return fileTypeString;
    }

    public static EntityType fromFileType(String fileType) {
        if (fileType == null) return PRODUCT;
        String n = fileType.toUpperCase().replace("_", "");
        if (n.contains("KNOWLEDGEMODULE")) return KNOWLEDGE_MODULE;
        return PRODUCT;
    }
}
