package com.barnabas.aimodeling.feature.config;

import com.barnabas.aimodeling.model.config.TenantConfigLocalesResponse;
import com.barnabas.aimodeling.model.config.TenantConfigPageNode;
import com.barnabas.aimodeling.model.config.TenantConfigPagesResponse;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

final class ConfigPageFormatter {

    private ConfigPageFormatter() {
    }

    static String formatPageTree(TenantConfigPagesResponse pages, List<String> configFiles) {
        StringBuilder sb = new StringBuilder();
        sb.append("Config files: ")
                .append(configFiles == null || configFiles.isEmpty() ? "(none)" : String.join(", ", configFiles))
                .append("\n");
        sb.append("Config pages (use the [pageId] with readConfigPage / editConfigPage):");
        if (pages == null || pages.items() == null || pages.items().isEmpty()) {
            sb.append("\n(no pages)");
            return sb.toString();
        }
        for (TenantConfigPageNode node : pages.items()) {
            appendNode(sb, node, 1);
        }
        return sb.toString();
    }

    private static void appendNode(StringBuilder sb, TenantConfigPageNode node, int depth) {
        if (node == null) {
            return;
        }
        sb.append("\n").append("  ".repeat(depth)).append("- ").append(node.name() == null ? "?" : node.name());
        if (node.id() != null) {
            sb.append(" [").append(node.id()).append("]");
        }
        if (node.children() != null) {
            for (TenantConfigPageNode child : node.children()) {
                appendNode(sb, child, depth + 1);
            }
        }
    }

    static boolean hasLocaleField(JsonNode schema) {
        return hasLocaleFormat(schema);
    }

    static String formatPage(String pageId, JsonNode schema, JsonNode translations,
                             JsonNode data, TenantConfigLocalesResponse masterLocales) {
        StringBuilder sb = new StringBuilder();
        sb.append("Page [").append(pageId).append("]\n");
        JsonNode properties = schema == null ? null : schema.get("properties");
        if (properties == null || !properties.isObject()) {
            sb.append("(this page has no editable fields)");
            return sb.toString();
        }
        sb.append("Fields:");
        Iterator<String> names = properties.fieldNames();
        while (names.hasNext()) {
            String key = names.next();
            sb.append("\n").append(formatField(key, properties.get(key), translations,
                    data == null ? null : data.get(key)));
        }
        if (masterLocales != null && hasLocaleFormat(properties)) {
            sb.append("\nSelectable languages: ").append(joinList(masterLocales.languages()));
            sb.append("\nSelectable countries: ").append(joinList(masterLocales.countries()));
        }
        return sb.toString();
    }

    private static String formatField(String key, JsonNode prop, JsonNode translations, JsonNode current) {
        String i18nKey = text(prop.get("i18n"));
        String label = i18nKey == null ? null : text(lookup(translations, i18nKey + ".label"));
        StringBuilder sb = new StringBuilder();
        sb.append("- ").append(key);
        if (label != null && !label.isEmpty()) {
            sb.append(" (").append(label).append(")");
        }
        List<String> meta = new ArrayList<>();
        String type = text(prop.get("type"));
        if (type != null) {
            meta.add(type);
        }
        String format = text(prop.get("format"));
        if (format != null) {
            meta.add("format=" + format);
        }
        JsonNode enumNode = prop.get("enum");
        if (enumNode != null && enumNode.isArray()) {
            List<String> options = new ArrayList<>();
            for (JsonNode option : enumNode) {
                String code = option.asText();
                String optionLabel = i18nKey == null ? null : text(lookup(translations, i18nKey + "." + code));
                options.add(optionLabel == null || optionLabel.isEmpty() ? code : code + "=\"" + optionLabel + "\"");
            }
            meta.add("enum: " + String.join(", ", options));
        }
        if (!meta.isEmpty()) {
            sb.append(" [").append(String.join(", ", meta)).append("]");
        }
        sb.append(" current=").append(render(current));
        JsonNode def = prop.get("default");
        if (def != null && !def.isNull() && !def.isEmpty()) {
            sb.append(" (default=").append(render(def)).append(")");
        }
        if ("object".equals(type) || "array".equals(type)) {
            sb.append("  — nested: send the full value when editing");
        }
        return sb.toString();
    }

    private static boolean hasLocaleFormat(JsonNode node) {
        if (node == null) {
            return false;
        }
        if (node.isObject()) {
            JsonNode format = node.get("format");
            if (format != null && "locale".equals(format.asText())) {
                return true;
            }
        }
        for (JsonNode child : node) {
            if (hasLocaleFormat(child)) {
                return true;
            }
        }
        return false;
    }

    private static JsonNode lookup(JsonNode translations, String key) {
        return translations == null ? null : translations.get(key);
    }

    private static String render(JsonNode value) {
        if (value == null || value.isNull()) {
            return "<unset>";
        }
        return value.isValueNode() ? value.asText() : value.toString();
    }

    private static String text(JsonNode node) {
        return node == null || node.isNull() ? null : node.asText();
    }

    private static String joinList(List<String> values) {
        return values == null || values.isEmpty() ? "(none)" : String.join(", ", values);
    }
}
