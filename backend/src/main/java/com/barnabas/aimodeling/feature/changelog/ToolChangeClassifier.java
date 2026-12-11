package com.barnabas.aimodeling.feature.changelog;

import com.barnabas.aimodeling.model.changelog.journal.ToolClassification;
import com.barnabas.aimodeling.model.changelog.journal.ToolClassification.FileOpType;
import com.barnabas.aimodeling.model.changelog.journal.ToolClassification.OpEffect;
import com.barnabas.aimodeling.model.changelog.journal.ToolClassification.StructureOpDetail;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

public class ToolChangeClassifier {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static ToolClassification classify(String toolName, String argumentsJson) {
        JsonNode args = parse(argumentsJson);
        return switch (toolName) {
            case "editProductStructure" ->
                    ToolClassification.content(ruletreePath(text(args, "productPath")), structureOps(args));
            case "editRules", "editRuleBoxes",
                 "addBasedOnRule", "addConsistsOfRule", "addInfluencesRule", "deleteStructuralRule" ->
                    ToolClassification.content(ruletreePath(text(args, "productPath")), List.of());
            case "createProduct" ->
                    ToolClassification.fileOp(FileOpType.CREATE_FILE, ruletreePath(text(args, "productPath")), null);
            case "createKnowledgeModule" ->
                    ToolClassification.fileOp(
                            FileOpType.CREATE_FILE,
                            ruletreePath(text(args, "knowledgeModulePath")),
                            null);
            case "deleteFile" ->
                    ToolClassification.fileOp(FileOpType.DELETE_FILE, text(args, "filePath"), null);
            case "moveFile" ->
                    ToolClassification.fileOp(
                            FileOpType.MOVE_FILE,
                            text(args, "sourceFilePath"),
                            text(args, "destinationFilePath"));
            case "createFolder" ->
                    ToolClassification.fileOp(FileOpType.CREATE_FOLDER, text(args, "folderPath"), null);
            case "deleteFolder" ->
                    ToolClassification.fileOp(FileOpType.DELETE_FOLDER, text(args, "folderPath"), null);
            case "moveFolder" ->
                    ToolClassification.fileOp(
                            FileOpType.MOVE_FOLDER,
                            text(args, "sourceFolderPath"),
                            text(args, "destinationFolderPath"));
            case "createProject" ->
                    ToolClassification.fileOp(FileOpType.CREATE_PROJECT, text(args, "projectName"), null);
            case "deleteProject" ->
                    ToolClassification.fileOp(FileOpType.DELETE_PROJECT, text(args, "projectName"), null);
            case "setTranslations", "activateLocale", "deactivateLocale",
                 "activateTranslationType", "deactivateTranslationType", "createTranslationTable" ->
                    ToolClassification.info(text(args, "tablePath"));
            case "editConfigPage", "createConfigFile" ->
                    ToolClassification.info(text(args, "configPath"));
            case "createRegressionTest", "editRegressionTest" ->
                    ToolClassification.info(text(args, "filePath"));
            case "saveAndCloseFile" ->
                    ToolClassification.info(text(args, "filePath"));
            case "publishWorkspace" ->
                    ToolClassification.info(null);
            case "writePlan", "updateTodos" ->
                    ToolClassification.ignored();
            default ->
                    ToolClassification.info(null);
        };
    }

    public static boolean isRuletree(String path) {
        return path != null && path.endsWith(".ruletree");
    }

    private static List<StructureOpDetail> structureOps(JsonNode args) {
        JsonNode operations = args.path("operations");
        if (!operations.isArray()) {
            return List.of();
        }
        List<StructureOpDetail> details = new ArrayList<>();
        for (JsonNode operation : operations) {
            String op = operation.path("op").asText(null);
            if (op == null) {
                continue;
            }
            String name = operation.path("name").asText(null);
            String element = operation.path("element").asText(null);
            switch (op) {
                case "ADD_FEATURE", "ADD_ATTRIBUTE", "ADD_VARIABLE", "ADD_FOLDER" ->
                        details.add(new StructureOpDetail(op, OpEffect.ADDS, name));
                case "ADD_QUANTITY_VARIABLE" -> {
                    details.add(new StructureOpDetail(op, OpEffect.ADDS, "quantity_" + element));
                    details.add(new StructureOpDetail(op, OpEffect.ADDS, "quantity_" + element + "_holder"));
                }
                case "DELETE_ELEMENT" ->
                        details.add(new StructureOpDetail(op, OpEffect.DELETES, element));
                default ->
                        details.add(new StructureOpDetail(op, OpEffect.NONE, element != null ? element : name));
            }
        }
        return details;
    }

    private static JsonNode parse(String argumentsJson) {
        if (argumentsJson == null || argumentsJson.isBlank()) {
            return MAPPER.missingNode();
        }
        try {
            return MAPPER.readTree(argumentsJson);
        } catch (Exception e) {
            return MAPPER.missingNode();
        }
    }

    private static String text(JsonNode args, String field) {
        String value = args.path(field).asText(null);
        return value == null || value.isBlank() ? null : value;
    }

    private static String ruletreePath(String path) {
        if (path == null) {
            return null;
        }
        int slash = path.lastIndexOf('/');
        String fileName = slash >= 0 ? path.substring(slash + 1) : path;
        return fileName.contains(".") ? path : path + ".ruletree";
    }
}
