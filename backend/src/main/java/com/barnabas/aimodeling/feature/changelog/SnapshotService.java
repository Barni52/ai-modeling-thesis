package com.barnabas.aimodeling.feature.changelog;

import com.barnabas.aimodeling.feature.file.MerlinFileService;
import com.barnabas.aimodeling.feature.product.InScopeElementResolver;
import com.barnabas.aimodeling.feature.product.InScopeElements;
import com.barnabas.aimodeling.feature.product.MerlinProductService;
import com.barnabas.aimodeling.feature.product.MerlinProductStructureService;
import com.barnabas.aimodeling.feature.rule.MerlinRuleService;
import com.barnabas.aimodeling.feature.structuralrule.MerlinDefinitionService;
import com.barnabas.aimodeling.feature.workspace.MerlinTabService;
import com.barnabas.aimodeling.model.changelog.journal.FileSnapshot;
import com.barnabas.aimodeling.model.file.EntityType;
import com.barnabas.aimodeling.model.file.FileEntry;
import com.barnabas.aimodeling.model.product.ProductEntry;
import com.barnabas.aimodeling.model.product.ProductResponse;
import com.barnabas.aimodeling.model.rule.RulesResponse;
import com.barnabas.aimodeling.model.structuralrule.DefinitionInfo;
import com.barnabas.aimodeling.model.workspace.NavigatorElementsResponse;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContext;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class SnapshotService {

    public record FileCapture(FileSnapshot snapshot, InScopeElements scope) {
    }

    private final MerlinFileService fileService;
    private final MerlinProductStructureService productStructureService;
    private final MerlinDefinitionService definitionService;
    private final MerlinTabService tabService;
    private final MerlinRuleService ruleService;
    private final InScopeElementResolver inScopeElementResolver;
    private final MerlinProductService productService;

    public SnapshotService(MerlinFileService fileService,
                           MerlinProductStructureService productStructureService,
                           MerlinDefinitionService definitionService,
                           MerlinTabService tabService,
                           MerlinRuleService ruleService,
                           InScopeElementResolver inScopeElementResolver,
                           MerlinProductService productService) {
        this.fileService = fileService;
        this.productStructureService = productStructureService;
        this.definitionService = definitionService;
        this.tabService = tabService;
        this.ruleService = ruleService;
        this.inScopeElementResolver = inScopeElementResolver;
        this.productService = productService;
    }

    public FileSnapshot captureFile(String ruletreePath) {
        return capture(ruletreePath, false).snapshot();
    }

    public FileCapture captureFileWithScope(String ruletreePath) {
        return capture(ruletreePath, true);
    }

    private FileCapture capture(String ruletreePath, boolean withScope) {
        MerlinContext ctx = MerlinContextHolder.get();
        String savedEditingId = ctx.getEditingId();
        EntityType savedEntityType = ctx.getEntityType();
        String savedTabId = ctx.getTabId();
        try {
            String editingId = fileService.openFile(ruletreePath);
            try {
                List<Map<String, Object>> elements = productStructureService.getRawElements();
                DefinitionInfo definition = definitionService.getDefinition();
                tabService.fetchTab();
                RulesResponse rules = ruleService.fetchRules();
                InScopeElements scope = withScope ? inScopeElementResolver.resolve() : null;
                return new FileCapture(new FileSnapshot(
                        ruletreePath,
                        elements,
                        rules == null || rules.rules() == null ? List.of() : rules.rules(),
                        rules == null || rules.groups() == null ? List.of() : rules.groups(),
                        definition), scope);
            } finally {
                fileService.closeFile(editingId);
            }
        } finally {
            ctx.setEditingId(savedEditingId);
            ctx.setEntityType(savedEntityType);
            ctx.setTabId(savedTabId);
        }
    }

    public boolean fileExists(String path) {
        return fileService.fileExists(path);
    }

    public String fileType(String path) {
        NavigatorElementsResponse elements = fileService.getWorkspaceElements();
        if (elements != null && elements.files() != null) {
            for (FileEntry file : elements.files()) {
                if (path.equals(file.path())) {
                    return file.type();
                }
            }
        }
        return null;
    }

    public List<ProductEntry> listProducts() {
        ProductResponse response = productService.getAllProducts();
        return response == null || response.products() == null ? List.of() : response.products();
    }

    public List<String> listRuletreePaths() {
        NavigatorElementsResponse elements = fileService.getWorkspaceElements();
        List<String> paths = new ArrayList<>();
        if (elements != null && elements.files() != null) {
            for (FileEntry file : elements.files()) {
                if (ToolChangeClassifier.isRuletree(file.path())) {
                    paths.add(file.path());
                }
            }
        }
        return paths;
    }
}
