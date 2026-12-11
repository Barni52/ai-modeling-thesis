package com.barnabas.aimodeling.feature.product;

import com.barnabas.aimodeling.model.file.FileEntry;
import com.barnabas.aimodeling.model.product.Element;
import com.barnabas.aimodeling.model.product.ProductStructure;
import com.barnabas.aimodeling.model.product.VariableType;
import com.barnabas.aimodeling.model.workspace.NavigatorElementsResponse;
import com.barnabas.aimodeling.model.workspace.ProjectEntry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class ProductStructureFormatter {

    private static final String TYPE_PREFIX = "ProductStructure";
    private static final String USER_INPUT_TRAIT = "ACCEPTS_USER_INPUT";
    private static final String INVISIBLE_TRAIT = "INVISIBLE";

    private ProductStructureFormatter() {
    }

    static String formatStructure(String productPath, ProductStructure structure) {
        List<Element> elements = structure == null || structure.elements() == null
                ? List.of()
                : structure.elements();
        if (elements.isEmpty()) {
            return "'" + productPath + "' has no elements yet.";
        }

        Map<String, Element> byId = new HashMap<>();
        for (Element element : elements) {
            if (element.id() != null) {
                byId.putIfAbsent(element.id(), element);
            }
        }

        Map<String, List<Element>> childrenByParentId = new LinkedHashMap<>();
        List<Element> roots = new ArrayList<>();
        for (Element element : elements) {
            String parentId = element.parentId();
            if (parentId == null || !byId.containsKey(parentId)) {
                roots.add(element);
            } else {
                childrenByParentId.computeIfAbsent(parentId, k -> new ArrayList<>()).add(element);
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Structure of '").append(productPath).append("' (")
                .append(elements.size()).append(elements.size() == 1 ? " element" : " elements").append("):\n");

        Set<Element> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Element root : roots) {
            render(root, 0, childrenByParentId, byId, visited, sb);
        }
        for (Element element : elements) {
            render(element, 0, childrenByParentId, byId, visited, sb);
        }
        return sb.toString().stripTrailing();
    }

    private static void render(Element element, int depth, Map<String, List<Element>> childrenByParentId,
                               Map<String, Element> byId, Set<Element> visited, StringBuilder sb) {
        if (!visited.add(element)) {
            return;
        }
        sb.append("  ".repeat(depth))
                .append(element.name() == null ? "(unnamed)" : element.name())
                .append(" [").append(describe(element, byId)).append("]\n");
        if (element.id() != null) {
            for (Element child : childrenByParentId.getOrDefault(element.id(), List.of())) {
                render(child, depth + 1, childrenByParentId, byId, visited, sb);
            }
        }
    }

    private static String describe(Element element, Map<String, Element> byId) {
        List<String> parts = new ArrayList<>();
        parts.add(kindTag(element.type()));
        if (element.cardinality() != null) {
            parts.add(cardinalityWords(element.cardinality()));
        }
        boolean isVariable = element.type() != null && element.type().endsWith("Variable");
        List<String> traits = element.traits() == null ? List.of() : element.traits();
        for (String trait : traits) {
            if (INVISIBLE_TRAIT.equals(trait)) {
                parts.add("hidden");
            } else if (!(USER_INPUT_TRAIT.equals(trait) && isVariable)) {
                parts.add(trait);
            }
        }
        if (isVariable && !traits.contains(USER_INPUT_TRAIT)) {
            parts.add("computed");
        }
        if (element.linkedQuantity() != null) {
            Element target = byId.get(element.linkedQuantity());
            parts.add("qty: " + (target == null || target.name() == null ? element.linkedQuantity() : target.name()));
        }
        return String.join(", ", parts);
    }

    private static String kindTag(String type) {
        if (type == null) {
            return "element";
        }
        switch (type) {
            case "ProductStructureFeature":
                return "feature";
            case "ProductStructureCharacteristic":
                return "attribute";
            case "ProductStructureFolder":
                return "folder";
            default:
        }
        for (VariableType variableType : VariableType.values()) {
            if (variableType.apiType().equals(type)) {
                return variableType.name() + " variable";
            }
        }
        String stripped = type.startsWith(TYPE_PREFIX) ? type.substring(TYPE_PREFIX.length()) : type;
        return stripped.isEmpty() ? "element" : stripped.toLowerCase(Locale.ROOT);
    }

    private static String cardinalityWords(String cardinality) {
        return switch (cardinality) {
            case "ONE_ONE" -> "mandatory, single-select";
            case "ZERO_ONE" -> "optional, single-select";
            case "ONE_STAR" -> "mandatory, multi-select";
            case "ZERO_STAR" -> "optional, multi-select";
            default -> cardinality;
        };
    }

    static String formatWorkspace(NavigatorElementsResponse response) {
        List<ProjectEntry> projects = response == null || response.projects() == null
                ? List.of()
                : response.projects();
        List<FileEntry> files = response == null || response.files() == null
                ? List.of()
                : response.files();

        StringBuilder sb = new StringBuilder("Projects: ");
        if (projects.isEmpty()) {
            sb.append("(none)");
        } else {
            List<String> rendered = new ArrayList<>();
            for (ProjectEntry project : projects) {
                String name = project.name() == null ? "(unnamed)" : project.name();
                rendered.add(project.status() == null || project.status().isBlank()
                        ? name
                        : name + " (" + project.status() + ")");
            }
            sb.append(String.join(", ", rendered));
        }
        sb.append("\nFiles:");
        if (files.isEmpty()) {
            sb.append(" (none)");
        } else {
            for (FileEntry file : files) {
                sb.append('\n').append(file.path() == null ? "(unnamed)" : file.path());
                if (file.type() != null && !file.type().isBlank()) {
                    sb.append(" [").append(file.type().toLowerCase(Locale.ROOT).replace('_', ' ')).append(']');
                }
            }
        }
        return sb.toString();
    }
}
