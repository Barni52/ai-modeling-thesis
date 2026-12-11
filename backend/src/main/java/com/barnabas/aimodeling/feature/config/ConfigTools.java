package com.barnabas.aimodeling.feature.config;

import com.barnabas.aimodeling.feature.file.MerlinFileService;
import com.barnabas.aimodeling.model.config.TenantConfigLocalesResponse;
import com.barnabas.aimodeling.model.config.TenantConfigPagesResponse;
import com.barnabas.aimodeling.model.file.FileEntry;
import com.barnabas.aimodeling.model.workspace.NavigatorElementsResponse;
import com.barnabas.aimodeling.platform.llm.tools.ReadOnly;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.SearchBehavior;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

@Component
public class ConfigTools {

    private static final String CONFIG_EXTENSION = ".config";
    private static final String CONFIG_FILE_TYPE = "CONFIG";
    private static final String DEFAULT_UI_LOCALE = "en";

    private final MerlinFileService fileService;
    private final MerlinTenantConfigService tenantConfigService;
    private final ObjectMapper objectMapper;

    public ConfigTools(MerlinFileService fileService,
                       MerlinTenantConfigService tenantConfigService,
                       ObjectMapper objectMapper) {
        this.fileService = fileService;
        this.tenantConfigService = tenantConfigService;
        this.objectMapper = objectMapper;
    }

    @Tool(value = "Lists the workspace settings pages held in .config files (theme, languages and other tenant "
            + "configuration), plus the .config files present in the workspace. The page structure is the same for "
            + "every .config file; the values are per file. Use a [pageId] shown here with readConfigPage and "
            + "editConfigPage.",
            searchBehavior = SearchBehavior.ALWAYS_VISIBLE)
    @ReadOnly
    public String listConfigPages() {
        TenantConfigPagesResponse pages = tenantConfigService.getPages(DEFAULT_UI_LOCALE);
        return ConfigPageFormatter.formatPageTree(pages, configFiles());
    }

    @Tool(value = "Reads one workspace settings page from a .config file: every field with its label, type, allowed "
            + "enum values, current value and default. Read this before editConfigPage so you use exact field keys and "
            + "valid values. Values shown as <unset> have no value yet; a nested object/array field must be sent whole "
            + "when editing.",
            searchBehavior = SearchBehavior.ALWAYS_VISIBLE)
    @ReadOnly
    public String readConfigPage(@P(value = "Path to the .config file; omit to use the workspace's only " +
            ".config", required = false) String configPath,
                                 @P("The page id, exactly as shown by listConfigPages") String pageId) {
        String path = resolveConfigPath(configPath);
        JsonNode schema = tenantConfigService.getSchema(pageId);
        JsonNode translations = tenantConfigService.getTranslations(pageId, DEFAULT_UI_LOCALE);
        TenantConfigLocalesResponse master = ConfigPageFormatter.hasLocaleField(schema)
                ? tenantConfigService.getMasterLocales()
                : null;
        String editingId = fileService.openFile(path);
        JsonNode data = tenantConfigService.getData(pageId);
        String out = ConfigPageFormatter.formatPage(pageId, schema, translations, data, master);
        fileService.closeFile(editingId);
        return out;
    }

    @Tool("Changes values on one workspace settings page in a .config file and saves it. Pass 'changes' as a JSON "
            + "object of fieldKey to new value, using exactly the field keys and valid values from readConfigPage. For "
            + "a nested object or array field, provide the FULL new value (it replaces the old one wholesale). Fields "
            + "you omit are left unchanged. Unknown field keys fail with an error listing the valid ones.")
    public String editConfigPage(@P(value = "Path to the .config file; omit to use the workspace's only " +
            ".config", required = false) String configPath,
                                 @P("The page id, exactly as shown by listConfigPages") String pageId,
                                 @P("A JSON object of fieldKey -> new value, e.g. " +
                                         "{\"themeChooser\":\"CUSTOM\",\"headerColor\":\"#ff0000\"}") String changes) {
        JsonNode delta = parseChanges(changes);
        JsonNode schema = tenantConfigService.getSchema(pageId);
        validateFields(delta, schema);
        String path = resolveConfigPath(configPath);
        fileService.openFile(path);
        tenantConfigService.patchData(pageId, delta);
        fileService.saveFile();
        fileService.closeFile();
        List<String> changed = new ArrayList<>();
        delta.fieldNames().forEachRemaining(changed::add);
        return "Updated page '" + pageId + "' in '" + path + "': changed " + String.join(", ", changed) + ".";
    }

    @Tool("Creates a new, empty .config (workspace settings) file at the given path. The new file starts with no "
            + "values on any page; afterwards use listConfigPages and editConfigPage to populate it. The path is "
            + "required (it cannot be auto-discovered for a new file).")
    public String createConfigFile(@P("New .config file path, with or without the .config extension, e.g. " +
            "'settings/my_settings'") String configPath) {
        String path = newConfigPath(configPath);
        if (fileService.fileExists(path)) {
            return "Config file '" + path + "' already exists.";
        }
        fileService.createFile(path, CONFIG_FILE_TYPE);
        return "Created config file '" + path + "'. Use listConfigPages and editConfigPage to set its values.";
    }

    private JsonNode parseChanges(String changes) {
        if (changes == null || changes.isBlank()) {
            throw new IllegalArgumentException("No changes were given. Pass a JSON object of fieldKey -> value.");
        }
        JsonNode node;
        try {
            node = objectMapper.readTree(changes);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("changes is not valid JSON: " + e.getMessage());
        }
        if (node == null || !node.isObject()) {
            throw new IllegalArgumentException("changes must be a JSON object of fieldKey -> value.");
        }
        return node;
    }

    private static void validateFields(JsonNode delta, JsonNode schema) {
        JsonNode properties = schema == null ? null : schema.get("properties");
        if (properties == null || !properties.isObject()) {
            return;
        }
        List<String> unknown = new ArrayList<>();
        Iterator<String> names = delta.fieldNames();
        while (names.hasNext()) {
            String name = names.next();
            if (!properties.has(name)) {
                unknown.add(name);
            }
        }
        if (!unknown.isEmpty()) {
            List<String> valid = new ArrayList<>();
            properties.fieldNames().forEachRemaining(valid::add);
            throw new IllegalArgumentException("Unknown field(s) " + String.join(", ", unknown)
                    + " for this page. Valid fields: " + String.join(", ", valid)
                    + ". Call readConfigPage to see them.");
        }
    }

    private List<String> configFiles() {
        NavigatorElementsResponse elements = fileService.getWorkspaceElements();
        List<String> configs = new ArrayList<>();
        if (elements != null && elements.files() != null) {
            for (FileEntry file : elements.files()) {
                if (file.path() != null && file.path().endsWith(CONFIG_EXTENSION)) {
                    configs.add(file.path());
                }
            }
        }
        return configs;
    }

    private static String newConfigPath(String configPath) {
        if (configPath == null || configPath.isBlank()) {
            throw new IllegalArgumentException("A path is required to create a config file, e.g. " +
                    "'settings/my_settings'.");
        }
        String trimmed = configPath.trim();
        return trimmed.endsWith(CONFIG_EXTENSION) ? trimmed : trimmed + CONFIG_EXTENSION;
    }

    private String resolveConfigPath(String configPath) {
        if (configPath != null && !configPath.isBlank()) {
            String trimmed = configPath.trim();
            return trimmed.endsWith(CONFIG_EXTENSION) ? trimmed : trimmed + CONFIG_EXTENSION;
        }
        List<String> configs = configFiles();
        if (configs.size() == 1) {
            return configs.get(0);
        }
        if (configs.isEmpty()) {
            throw new IllegalArgumentException("No .config (workspace settings) file exists in this workspace.");
        }
        throw new IllegalArgumentException("Several .config files exist: " + String.join(", ", configs)
                + ". Pass the configPath of the one to edit.");
    }
}
