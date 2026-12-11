package com.barnabas.aimodeling.feature.localization;

import com.barnabas.aimodeling.feature.file.MerlinFileService;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.barnabas.aimodeling.feature.product.MerlinProductService;
import com.barnabas.aimodeling.model.localization.LocalizationChange;
import com.barnabas.aimodeling.model.localization.LocalizationDefinitionResponse;
import com.barnabas.aimodeling.model.localization.LocalizationDefinitionState;
import com.barnabas.aimodeling.model.localization.LocalizationEntry;
import com.barnabas.aimodeling.model.localization.LocalizationFileRef;
import com.barnabas.aimodeling.model.localization.LocalizationParent;
import com.barnabas.aimodeling.model.localization.LocalizationTableResponse;
import com.barnabas.aimodeling.model.product.ProductEntry;
import com.barnabas.aimodeling.model.product.ProductResponse;
import com.barnabas.aimodeling.platform.llm.tools.ReadOnly;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.SearchBehavior;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class LocalizationTools {

    private static final String FILE_EXTENSION = ".pstlocale";
    private static final String FILE_TYPE = "LOCALIZATION";

    private final MerlinFileService fileService;
    private final MerlinLocalizationService localizationService;
    private final LocalizationElementResolver resolver;
    private final MerlinProductService productService;

    public LocalizationTools(MerlinFileService fileService,
                             MerlinLocalizationService localizationService,
                             LocalizationElementResolver resolver,
                             MerlinProductService productService) {
        this.fileService = fileService;
        this.localizationService = localizationService;
        this.resolver = resolver;
        this.productService = productService;
    }

    public record TranslationEdit(String element, String localizationType, String locale, String value,
                                  @JsonProperty(required = false) String product) {
    }

    @Tool(value = "Reads the localization setup of a translation table (.pstlocale file): the locales and translation "
            + "types available in the workspace and which of them are currently active for this table, plus the files "
            + "being translated. Call this first to learn the exact locale codes and translation-type keys the other "
            + "translation tools expect.",
            searchBehavior = SearchBehavior.ALWAYS_VISIBLE)
    @ReadOnly
    public String getTranslationDefinition(@P("Path to the translation table file, with or without the .pstlocale " +
            "extension, e.g. 'project1/labels'") String tablePath) {
        String editingId = fileService.openFile(normalize(tablePath));
        LocalizationDefinitionResponse definition = localizationService.getDefinition();
        String out = LocalizationTableFormatter.formatDefinition(definition);
        if (definition == null || definition.availableLocales() == null || definition.availableLocales().isEmpty()) {
            out = out + "\nNo locales are configured in this workspace yet. Configure the workspace languages first " +
                    "via "
                    + "the config tools (listConfigPages, then readConfigPage / editConfigPage on the languages page).";
        }
        fileService.closeFile(editingId);
        return out;
    }

    @Tool(value = "Reads a translation table (.pstlocale file) as a numbered list of translatable elements, each with "
            + "its current value in every active locale and its product/parent path. Optionally narrow to a single "
            + "product, a name substring, or a completeness level (COMPLETE, PARTIAL, EMPTY). Values shown as <unset> "
            + "have no translation yet; [read-only] rows cannot be changed. Read this before setTranslations so you " +
                    "use "
            + "exact element names and paths.",
            searchBehavior = SearchBehavior.ALWAYS_VISIBLE)
    @ReadOnly
    public String readTranslationTable(@P("Path to the translation table file, with or without the .pstlocale " +
            "extension") String tablePath,
                                       @P(value = "Optional product name to show only that product's elements; null " +
                                               "for all translated files", required = false) String product,
                                       @P(value = "Optional case-insensitive name substring to filter elements; null " +
                                               "for all", required = false) String nameFilter,
                                       @P(value = "Optional completeness filter: COMPLETE, PARTIAL, or EMPTY; null " +
                                               "for all", required = false) String completeness) {
        String editingId = fileService.openFile(normalize(tablePath));
        LocalizationDefinitionResponse definition = localizationService.getDefinition();
        String captionLocale = captionLocale(definition);
        LocalizationTableResponse table;
        if (hasText(product)) {
            String rootId = resolveProductRootId(product, captionLocale);
            table = localizationService.getTable(captionLocale, emptyToNull(nameFilter), emptyToNull(completeness),
                    null, true, List.of(new LocalizationParent(rootId, true)));
        } else {
            table = localizationService.getTable(captionLocale, emptyToNull(nameFilter), emptyToNull(completeness),
                    null, true, List.of());
        }
        String out = LocalizationTableFormatter.formatTable(table);
        fileService.closeFile(editingId);
        return out;
    }

    @Tool("Sets or clears translation values in a translation table (.pstlocale file) and saves it. Pass a list of "
            + "edits; many cells are applied in one call. Address an element by its name as shown by " +
                    "readTranslationTable; "
            + "if the same name occurs in more than one product, set 'product' to the owning product or pass a full "
            + "'product/.../element' path as the element. The locale and translation type must already be active for " +
                    "the "
            + "table (use activateLocale / activateTranslationType otherwise). Use an empty value to clear an existing "
            + "translation. Unknown or ambiguous names, inactive locales/types, and read-only elements fail with an "
            + "explanatory error and nothing is changed.")
    public String setTranslations(@P("Path to the translation table file, with or without the .pstlocale " +
            "extension") String tablePath,
                                  @P("The translations to apply. Each item has: element (name or " +
                                          "'product/.../element' path), "
                                          + "localizationType (a type key from getTranslationDefinition), locale " +
                                                  "(e.g. 'de'), "
                                          + "value (the new text; empty string clears the translation), and optional " +
                                                  "product "
                                          + "(owning product name to disambiguate a duplicated element " +
                                                  "name).") List<TranslationEdit> edits) {
        if (edits == null || edits.isEmpty()) {
            return "No translation edits were provided.";
        }
        String path = normalize(tablePath);
        fileService.openFile(path);
        LocalizationDefinitionResponse definition = localizationService.getDefinition();
        Set<String> activeLocales = setOf(selectedLocales(definition));
        Set<String> activeTypes = setOf(selectedTypes(definition));

        Map<String, LocalizationChange> changesByKey = new LinkedHashMap<>();
        Map<String, LocalizationElementResolver.Resolved> resolvedCache = new LinkedHashMap<>();
        List<String> summaries = new ArrayList<>();

        for (TranslationEdit edit : edits) {
            validateEdit(edit, activeLocales, activeTypes);
            String element = edit.element().trim();
            String type = edit.localizationType().trim();
            String locale = edit.locale().trim();
            String value = edit.value() == null ? "" : edit.value();
            String product = edit.product();

            String cacheKey = (product == null ? "" : product.trim()) + " " + element;
            LocalizationElementResolver.Resolved resolved =
                    resolvedCache.computeIfAbsent(cacheKey, k -> resolver.resolve(element, product, locale));

            LocalizationEntry row = resolved.rowsByType().get(type);
            if (row != null && row.readOnly()) {
                throw new IllegalArgumentException("Element '" + element + "' (" + type
                        + ") is read-only and cannot be translated.");
            }

            String changeKey = resolved.id() + " " + type;
            LocalizationChange existing = changesByKey.get(changeKey);
            Map<String, String> values = existing == null
                    ? new LinkedHashMap<>() : new LinkedHashMap<>(existing.values());
            values.put(locale, value);
            changesByKey.put(changeKey, new LocalizationChange(resolved.id(), type, values, null, null));
            summaries.add(describe(resolved.path(), element, type, locale, value));
        }

        localizationService.updateTranslations(new ArrayList<>(changesByKey.values()));
        fileService.saveFile();
        fileService.closeFile();
        return "Applied " + edits.size() + " translation edit(s) to '" + path + "':\n" + String.join("\n", summaries);
    }

    @Tool("Activates a locale for a translation table (.pstlocale file) so its column becomes translatable, then saves "
            + "the file. The locale must be one of the workspace's available locales (see getTranslationDefinition); " +
                    "if "
            + "none are available, configure the workspace languages first via the config tools (listConfigPages / "
            + "editConfigPage). Activating an already-active locale does nothing. After this, use setTranslations to "
            + "fill in values.")
    public String activateLocale(@P("Path to the translation table file, with or without the .pstlocale " +
            "extension") String tablePath,
                                 @P("Locale code to activate, e.g. 'fr' or 'en-US'") String locale) {
        String path = normalize(tablePath);
        fileService.openFile(path);
        localizationService.addLocale(locale.trim());
        fileService.saveFile();
        fileService.closeFile();
        return "Activated locale '" + locale.trim() + "' for '" + path + "'.";
    }

    @Tool("Removes a locale from the active set of a translation table (.pstlocale file) and saves it. Existing values "
            + "for that locale are kept but hidden until the locale is activated again.")
    public String deactivateLocale(@P("Path to the translation table file, with or without the .pstlocale " +
            "extension") String tablePath,
                                   @P("Locale code to deactivate, e.g. 'fr'") String locale) {
        String path = normalize(tablePath);
        fileService.openFile(path);
        localizationService.removeLocale(locale.trim());
        fileService.saveFile();
        fileService.closeFile();
        return "Deactivated locale '" + locale.trim() + "' for '" + path + "'.";
    }

    @Tool("Activates a translation type (a category of translatable text, e.g. a name or description type) for a "
            + "translation table (.pstlocale file) and saves it. Use a type key from getTranslationDefinition. "
            + "Activating an already-active type does nothing.")
    public String activateTranslationType(@P("Path to the translation table file, with or without the .pstlocale " +
            "extension") String tablePath,
                                          @P("Translation type key to activate, exactly as listed by " +
                                                  "getTranslationDefinition") String type) {
        String path = normalize(tablePath);
        fileService.openFile(path);
        localizationService.addType(type.trim());
        fileService.saveFile();
        fileService.closeFile();
        return "Activated translation type '" + type.trim() + "' for '" + path + "'.";
    }

    @Tool("Removes a translation type from the active set of a translation table (.pstlocale file) and saves it.")
    public String deactivateTranslationType(@P("Path to the translation table file, with or without the .pstlocale " +
            "extension") String tablePath,
                                            @P("Translation type key to deactivate, exactly as listed by " +
                                                    "getTranslationDefinition") String type) {
        String path = normalize(tablePath);
        fileService.openFile(path);
        localizationService.removeType(type.trim());
        fileService.saveFile();
        fileService.closeFile();
        return "Deactivated translation type '" + type.trim() + "' for '" + path + "'.";
    }

    @Tool("Creates a new, empty translation table (.pstlocale file) at the given path and saves it. Optionally seed "
            + "which products are translated and which locales and translation types are active up front; the product, "
            + "locale, and type names must already exist in the workspace. Use this to start translating a workspace "
            + "that has no translation table yet; afterwards use activateLocale/activateTranslationType and " +
                    "setTranslations.")
    public String createTranslationTable(@P("New translation table path, with or without the .pstlocale extension, " +
            "e.g. 'project1/labels'") String tablePath,
                                         @P(value = "Optional product names to include in the translation scope; " +
                                                 "null for none", required = false) List<String> products,
                                         @P(
                                                 value = "Optional locale codes to activate up front; null for none",
                                                 required = false) List<String> locales,
                                         @P(
                                                 value = "Optional translation type keys to activate up front; null " +
                                                         "for none",
                                                 required = false) List<String> types) {
        String path = normalize(tablePath);
        if (fileService.fileExists(path)) {
            return "Translation table '" + path + "' already exists.";
        }
        fileService.createFile(path, FILE_TYPE);
        fileService.openFile(path);
        boolean seeded = hasItems(products) || hasItems(locales) || hasItems(types);
        if (seeded) {
            List<LocalizationFileRef> files = resolveProductFiles(products);
            localizationService.setSelection(files, hasItems(locales) ? locales : null, hasItems(types) ? types : null);
        }
        fileService.saveFile();
        fileService.closeFile();
        return "Created translation table '" + path + "'" + (seeded ? " and applied the initial selection." : ".");
    }

    private String resolveProductRootId(String product, String locale) {
        LocalizationTableResponse roots = localizationService.getTable(locale, null, null, null, true, List.of());
        String name = product.trim();
        if (roots != null && roots.entries() != null) {
            for (LocalizationEntry entry : roots.entries()) {
                if (entry.parent() == null && name.equalsIgnoreCase(entry.name())) {
                    return entry.id();
                }
            }
            for (LocalizationEntry entry : roots.entries()) {
                if (name.equalsIgnoreCase(entry.name())) {
                    return entry.id();
                }
            }
        }
        throw new IllegalArgumentException("No product named '" + product
                + "' is part of this translation table. Call getTranslationDefinition to see the translated files.");
    }

    private List<LocalizationFileRef> resolveProductFiles(List<String> products) {
        if (!hasItems(products)) {
            return null;
        }
        ProductResponse response = productService.getAllProducts();
        List<ProductEntry> all = response == null || response.products() == null ? List.of() : response.products();
        List<LocalizationFileRef> files = new ArrayList<>();
        for (String product : products) {
            ProductEntry match = null;
            for (ProductEntry candidate : all) {
                if (product.trim().equals(candidate.name())) {
                    match = candidate;
                    break;
                }
            }
            if (match == null) {
                throw new IllegalArgumentException("No product named '" + product + "' exists in the workspace.");
            }
            files.add(new LocalizationFileRef(match.location(), match.id()));
        }
        return files;
    }

    private static void validateEdit(TranslationEdit edit, Set<String> activeLocales, Set<String> activeTypes) {
        if (edit == null || !hasText(edit.element())) {
            throw new IllegalArgumentException("Each edit must name an element.");
        }
        if (!hasText(edit.localizationType())) {
            throw new IllegalArgumentException("Edit for '" + edit.element()
                    + "' is missing a localizationType. Call getTranslationDefinition for the active types.");
        }
        if (!hasText(edit.locale())) {
            throw new IllegalArgumentException("Edit for '" + edit.element() + "' is missing a locale.");
        }
        String locale = edit.locale().trim();
        if (!activeLocales.isEmpty() && !activeLocales.contains(locale)) {
            throw new IllegalArgumentException("Locale '" + locale + "' is not active for this table. Active: "
                    + String.join(", ", activeLocales) + ". Call activateLocale first.");
        }
        String type = edit.localizationType().trim();
        if (!activeTypes.isEmpty() && !activeTypes.contains(type)) {
            throw new IllegalArgumentException("Translation type '" + type + "' is not active for this table. Active: "
                    + String.join(", ", activeTypes) + ". Call activateTranslationType first.");
        }
    }

    private static String describe(String path, String element, String type, String locale, String value) {
        String target = path != null ? path : element;
        if (value == null || value.isEmpty()) {
            return "  cleared " + locale + " " + type + " of " + target;
        }
        return "  set " + locale + " " + type + " of " + target + " = \"" + value + "\"";
    }

    private static String captionLocale(LocalizationDefinitionResponse definition) {
        List<String> selected = selectedLocales(definition);
        if (!selected.isEmpty()) {
            return selected.get(0);
        }
        if (definition != null && definition.availableLocales() != null && !definition.availableLocales().isEmpty()) {
            return definition.availableLocales().get(0);
        }
        return "en";
    }

    private static List<String> selectedLocales(LocalizationDefinitionResponse definition) {
        LocalizationDefinitionState state = definition == null ? null : definition.state();
        return state == null || state.selectedLocales() == null ? List.of() : state.selectedLocales();
    }

    private static List<String> selectedTypes(LocalizationDefinitionResponse definition) {
        LocalizationDefinitionState state = definition == null ? null : definition.state();
        return state == null || state.selectedTypes() == null ? List.of() : state.selectedTypes();
    }

    private static Set<String> setOf(List<String> values) {
        return values == null ? Set.of() : new LinkedHashSet<>(values);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static boolean hasItems(List<String> values) {
        return values != null && !values.isEmpty();
    }

    private static String emptyToNull(String value) {
        return hasText(value) ? value.trim() : null;
    }

    private static String normalize(String filePath) {
        String trimmed = filePath == null ? "" : filePath.trim();
        return trimmed.endsWith(FILE_EXTENSION) ? trimmed : trimmed + FILE_EXTENSION;
    }
}
