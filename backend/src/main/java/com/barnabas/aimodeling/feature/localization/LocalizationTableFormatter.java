package com.barnabas.aimodeling.feature.localization;

import com.barnabas.aimodeling.model.localization.LocalizationDefinitionResponse;
import com.barnabas.aimodeling.model.localization.LocalizationDefinitionState;
import com.barnabas.aimodeling.model.localization.LocalizationEntry;
import com.barnabas.aimodeling.model.localization.LocalizationFileRef;
import com.barnabas.aimodeling.model.localization.LocalizationTableResponse;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class LocalizationTableFormatter {

    private LocalizationTableFormatter() {
    }

    static String formatDefinition(LocalizationDefinitionResponse definition) {
        if (definition == null) {
            return "No localization definition is available for this file.";
        }
        LocalizationDefinitionState state = definition.state();
        List<String> selectedLocales = state == null ? null : state.selectedLocales();
        List<String> selectedTypes = state == null ? null : state.selectedTypes();
        List<LocalizationFileRef> files = state == null ? null : state.selectedFiles();
        StringBuilder sb = new StringBuilder();
        sb.append("Available locales: ").append(join(definition.availableLocales())).append("\n");
        sb.append("Active locales: ").append(join(selectedLocales)).append("\n");
        sb.append("Available translation types: ").append(join(definition.availableTypes())).append("\n");
        sb.append("Active translation types: ").append(join(selectedTypes)).append("\n");
        sb.append("Translated files: ").append(joinFiles(files));
        return sb.toString();
    }

    static String formatTable(LocalizationTableResponse table) {
        if (table == null || table.entries() == null || table.entries().isEmpty()) {
            return "No translatable entries match.";
        }
        List<String> locales = table.locales() == null ? List.of() : table.locales();
        Map<String, LocalizationEntry> byId = new LinkedHashMap<>();
        for (LocalizationEntry entry : table.entries()) {
            if (entry.id() != null) {
                byId.putIfAbsent(entry.id(), entry);
            }
        }
        StringBuilder sb = new StringBuilder();
        sb.append("locales: ").append(join(locales));
        if (table.sourceLocale() != null) {
            sb.append("  |  source: ").append(table.sourceLocale());
        }
        sb.append("\n");
        int index = 1;
        for (LocalizationEntry entry : table.entries()) {
            sb.append("[").append(index++).append("] ")
                    .append(entry.elementType() == null ? "ELEMENT" : entry.elementType())
                    .append(" ").append(entry.name() == null ? "?" : entry.name());
            String path = pathOf(entry, byId);
            if (path != null) {
                sb.append("  (path: ").append(path).append(")");
            }
            if (entry.locType() != null) {
                sb.append("  type=").append(entry.locType());
            }
            if (entry.rtf()) {
                sb.append(" [rtf]");
            }
            if (entry.readOnly()) {
                sb.append(" [read-only]");
            }
            if (entry.fallback() != null) {
                sb.append(" [fallback: ").append(entry.fallback()).append("]");
            }
            sb.append("\n      ").append(values(entry, locales)).append("\n");
        }
        return sb.toString().stripTrailing();
    }

    private static String values(LocalizationEntry entry, List<String> locales) {
        Map<String, String> values = entry.values();
        List<String> keys = locales.isEmpty() && values != null ? new ArrayList<>(values.keySet()) : locales;
        List<String> parts = new ArrayList<>();
        for (String locale : keys) {
            String value = values == null ? null : values.get(locale);
            if (value == null || value.isEmpty()) {
                parts.add(locale + "=<unset>");
            } else {
                parts.add(locale + "=\"" + value + "\"");
            }
        }
        return parts.isEmpty() ? "(no values)" : String.join("  ", parts);
    }

    private static String pathOf(LocalizationEntry entry, Map<String, LocalizationEntry> byId) {
        List<String> names = new ArrayList<>();
        LocalizationEntry current = entry;
        int guard = 0;
        while (current != null && guard++ < 64) {
            if (current.name() != null) {
                names.add(0, current.name());
            }
            String parentId = current.parent();
            if (parentId == null) {
                break;
            }
            current = byId.get(parentId);
        }
        return names.isEmpty() ? null : String.join("/", names);
    }

    private static String join(List<String> values) {
        return values == null || values.isEmpty() ? "(none)" : String.join(", ", values);
    }

    private static String joinFiles(List<LocalizationFileRef> files) {
        if (files == null || files.isEmpty()) {
            return "(none)";
        }
        List<String> parts = new ArrayList<>();
        for (LocalizationFileRef file : files) {
            parts.add(file.path() == null ? file.uuid() : file.path());
        }
        return String.join(", ", parts);
    }
}
