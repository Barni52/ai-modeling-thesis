package com.barnabas.aimodeling.model.changelog.journal;

import java.util.List;

public record ToolClassification(
        ChangeKind kind,
        String path,
        String destinationPath,
        FileOpType fileOp,
        List<StructureOpDetail> structureOps
) {

    public enum ChangeKind {
        CONTENT,
        FILE_OP,
        INFO,
        IGNORED
    }

    public enum FileOpType {
        CREATE_FILE,
        DELETE_FILE,
        MOVE_FILE,
        CREATE_FOLDER,
        DELETE_FOLDER,
        MOVE_FOLDER,
        CREATE_PROJECT,
        DELETE_PROJECT
    }

    public enum OpEffect {
        ADDS,
        DELETES,
        NONE
    }

    public record StructureOpDetail(String op, OpEffect effect, String name) {
    }

    public static ToolClassification content(String path, List<StructureOpDetail> structureOps) {
        return new ToolClassification(ChangeKind.CONTENT, path, null, null, structureOps);
    }

    public static ToolClassification fileOp(FileOpType fileOp, String path, String destinationPath) {
        return new ToolClassification(ChangeKind.FILE_OP, path, destinationPath, fileOp, List.of());
    }

    public static ToolClassification info(String path) {
        return new ToolClassification(ChangeKind.INFO, path, null, null, List.of());
    }

    public static ToolClassification ignored() {
        return new ToolClassification(ChangeKind.IGNORED, null, null, null, List.of());
    }
}
