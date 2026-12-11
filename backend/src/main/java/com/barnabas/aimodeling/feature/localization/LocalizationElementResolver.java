package com.barnabas.aimodeling.feature.localization;

import com.barnabas.aimodeling.model.localization.LocalizationEntry;
import com.barnabas.aimodeling.model.localization.LocalizationTableResponse;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Component
public class LocalizationElementResolver {

    private static final Pattern UUID_PATTERN =
            Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    private final MerlinLocalizationService localizationService;

    public LocalizationElementResolver(MerlinLocalizationService localizationService) {
        this.localizationService = localizationService;
    }

    public record Resolved(String id, String path, Map<String, LocalizationEntry> rowsByType) {
    }

    public Resolved resolve(String elementRef, String productScope, String locale) {
        String ref = elementRef == null ? "" : elementRef.trim();
        if (ref.isEmpty()) {
            throw new IllegalArgumentException("No element name was given.");
        }

        if (UUID_PATTERN.matcher(ref).matches()) {
            LocalizationTableResponse byUuid = localizationService.getTable(locale, ref, null, null, true, List.of());
            return new Resolved(ref, ref, byType(rowsForId(byUuid, ref)));
        }

        String searchName = lastSegment(ref);
        LocalizationTableResponse response = localizationService.getTable(
                locale,
                searchName,
                null,
                null,
                true,
                List.of());

        Map<String, List<LocalizationEntry>> matchesById = new LinkedHashMap<>();
        Map<String, LocalizationEntry> contextById = new LinkedHashMap<>();
        if (response != null && response.entries() != null) {
            for (LocalizationEntry entry : response.entries()) {
                if (entry.id() == null) {
                    continue;
                }
                contextById.putIfAbsent(entry.id(), entry);
                if (searchName.equalsIgnoreCase(entry.name())) {
                    matchesById.computeIfAbsent(entry.id(), k -> new ArrayList<>()).add(entry);
                }
            }
        }
        if (matchesById.isEmpty()) {
            throw new IllegalArgumentException("No translatable element named '" + searchName
                    + "' exists in this translation table. Call readTranslationTable to see the exact element names " +
                            "and paths.");
        }

        List<String> ids = new ArrayList<>(matchesById.keySet());
        if (ids.size() > 1 || ref.contains("/") || hasText(productScope)) {
            List<String> narrowed = new ArrayList<>();
            for (String id : ids) {
                String path = pathOf(matchesById.get(id).get(0), contextById, locale);
                if (matchesScope(path, ref, productScope)) {
                    narrowed.add(id);
                }
            }
            if (!narrowed.isEmpty()) {
                ids = narrowed;
            }
        }

        if (ids.size() == 1) {
            String id = ids.get(0);
            String path = pathOf(matchesById.get(id).get(0), contextById, locale);
            return new Resolved(id, path, byType(matchesById.get(id)));
        }

        List<String> paths = new ArrayList<>();
        for (String id : ids) {
            paths.add(pathOf(matchesById.get(id).get(0), contextById, locale));
        }
        throw new IllegalArgumentException("'" + searchName + "' is ambiguous — it matches " + ids.size()
                + " elements: " + String.join("; ", paths)
                + ". Pass the owning product as 'product', or give the full 'product/.../element' path.");
    }

    private String pathOf(LocalizationEntry entry, Map<String, LocalizationEntry> contextById, String locale) {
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
            LocalizationEntry parent = contextById.get(parentId);
            if (parent == null) {
                parent = fetchById(parentId, locale);
                if (parent == null) {
                    break;
                }
                contextById.put(parentId, parent);
            }
            current = parent;
        }
        return names.isEmpty() ? null : String.join("/", names);
    }

    private LocalizationEntry fetchById(String id, String locale) {
        LocalizationTableResponse response = localizationService.getTable(locale, id, null, null, true, List.of());
        if (response != null && response.entries() != null) {
            for (LocalizationEntry entry : response.entries()) {
                if (id.equals(entry.id())) {
                    return entry;
                }
            }
        }
        return null;
    }

    private static boolean matchesScope(String path, String ref, String productScope) {
        if (path == null) {
            return !ref.contains("/") && !hasText(productScope);
        }
        String[] segments = path.split("/");
        if (ref.contains("/") && !endsWith(segments, ref.split("/"))) {
            return false;
        }
        if (hasText(productScope)) {
            String scope = productScope.trim();
            for (String segment : segments) {
                if (segment.equalsIgnoreCase(scope)) {
                    return true;
                }
            }
            return false;
        }
        return true;
    }

    private static boolean endsWith(String[] segments, String[] suffix) {
        if (suffix.length > segments.length) {
            return false;
        }
        for (int i = 0; i < suffix.length; i++) {
            String actual = segments[segments.length - suffix.length + i];
            if (!actual.equalsIgnoreCase(suffix[i].trim())) {
                return false;
            }
        }
        return true;
    }

    private static Map<String, LocalizationEntry> byType(List<LocalizationEntry> rows) {
        Map<String, LocalizationEntry> map = new LinkedHashMap<>();
        for (LocalizationEntry entry : rows) {
            if (entry.locType() != null) {
                map.putIfAbsent(entry.locType(), entry);
            }
        }
        return map;
    }

    private static List<LocalizationEntry> rowsForId(LocalizationTableResponse response, String id) {
        List<LocalizationEntry> rows = new ArrayList<>();
        if (response != null && response.entries() != null) {
            for (LocalizationEntry entry : response.entries()) {
                if (id.equals(entry.id())) {
                    rows.add(entry);
                }
            }
        }
        return rows;
    }

    private static String lastSegment(String ref) {
        int slash = ref.lastIndexOf('/');
        return slash >= 0 ? ref.substring(slash + 1).trim() : ref;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
