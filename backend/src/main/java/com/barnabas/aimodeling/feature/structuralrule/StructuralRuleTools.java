package com.barnabas.aimodeling.feature.structuralrule;

import com.barnabas.aimodeling.feature.file.MerlinFileService;

import com.barnabas.aimodeling.feature.product.MerlinProductService;
import com.barnabas.aimodeling.feature.product.MerlinProductStructureService;
import com.barnabas.aimodeling.model.structuralrule.ConsistsOfCardinality;
import com.barnabas.aimodeling.model.structuralrule.ConsistsOfEntry;
import com.barnabas.aimodeling.model.structuralrule.DefinitionInfo;
import com.barnabas.aimodeling.model.structuralrule.StructuralRuleType;
import com.barnabas.aimodeling.platform.llm.tools.ReadOnly;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.SearchBehavior;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class StructuralRuleTools {

    private final MerlinFileService fileService;
    private final MerlinProductService productService;
    private final MerlinDefinitionService definitionService;
    private final MerlinProductStructureService productStructureService;

    public StructuralRuleTools(MerlinFileService fileService,
                               MerlinProductService productService,
                               MerlinDefinitionService definitionService,
                               MerlinProductStructureService productStructureService) {
        this.fileService = fileService;
        this.productService = productService;
        this.definitionService = definitionService;
        this.productStructureService = productStructureService;
    }

    @Tool("Records that the product or knowledge module at productPath is BASED ON another product or knowledge " +
            "module — i.e. inherits its feature structure and rules. Unidirectional from left (productPath) to " +
            "right (basedOnName). Use this when the user says 'X is based on Y' or 'X inherits from Y'. The left " +
            "side may be either a product or a knowledge module; the right side is typically a knowledge module.")
    public void addBasedOnRule(
            @P("Path to the left-side product or knowledge module, with or without the .ruletree extension, e.g. " +
                    "'project1/car_lux'") String productPath,
            @P("Name of the product or knowledge module the left side is based on, e.g. " +
                    "'car_base'") String basedOnName) {
        fileService.openFile(normalize(productPath));
        String basedOnId = productService.getProductIdFromName(basedOnName);
        definitionService.addBasedOn(basedOnId);
        productStructureService.saveProduct();
        fileService.closeFile();
    }

    @Tool("Records that the product at productPath CONSISTS OF another product as a sub-module (e.g. 'car consists " +
            "of wheel_assembly'), and configures the cardinality of that relationship. Upsert: calling it again for " +
            "the same pair updates only the parameters you pass; omitted parameters keep the existing configuration " +
            "(for a new relationship the defaults are automaticBuildOut=true, minCount=0, maxCount=unlimited, " +
            "defaultCount=none, addSubProductsSeparately=false, ruleBased=false). Setting " +
            "minCount/maxCount/defaultCount replaces a variable-driven value for that slot with the fixed number. " +
            "Returns the effective configuration. Per the catalogue spec, both sides are products (not knowledge " +
            "modules) for this relationship.")
    public String addConsistsOfRule(
            @P("Parent product path, with or without the .ruletree extension") String productPath,
            @P("Name of the sub-product the left side consists of") String subProductName,
            @P(value = "true = excess sub-products are deleted automatically (with ruleBased=true: deleted when no " +
                    "rule applies). Omit to keep current/default (true).", required = false) Boolean automaticBuildOut,
            @P(
                    value = "Minimum number of sub-product instances, integer >= 0. Omit to keep current/default (0).",
                    required = false) Integer minCount,
            @P(value = "Maximum number of sub-product instances, integer >= minCount. Omit to keep current/default " +
                    "(unlimited).", required = false) Integer maxCount,
            @P(value = "Number of instances configured initially, between minCount and maxCount. Omit to keep " +
                    "current/default (none).", required = false) Integer defaultCount,
            @P(value = "true = each instance is added as a separate sub-product line item. Omit to keep " +
                    "current/default (false).", required = false) Boolean addSubProductsSeparately,
            @P(value = "true = cardinality is governed by cardinality rules instead of the static min/max/default " +
                    "(those are ignored while active). Omit to keep current/default " +
                            "(false).", required = false) Boolean ruleBased) {
        fileService.openFile(normalize(productPath));
        String subProductId = productService.getProductIdFromName(subProductName);
        ConsistsOfEntry entry = definitionService.addConsistsOf(subProductId, automaticBuildOut,
                minCount, maxCount, defaultCount, addSubProductsSeparately, ruleBased);
        productStructureService.saveProduct();
        fileService.closeFile();
        return "Recorded consists-of: " + describeConsistsOf(entry);
    }

    @Tool("Records that the product at productPath INFLUENCES another product — a unidirectional link where the " +
            "left side affects the right side. Use this for downstream dependencies that aren't structural " +
            "inheritance or composition (e.g. 'X influences Y' or 'changes to X affect Y'). Per the catalogue spec, " +
            "both sides are products (not knowledge modules) for this relationship.")
    public void addInfluencesRule(
            @P("Influencer product path, with or without the .ruletree extension") String productPath,
            @P("Name of the product being influenced") String influenceeName) {
        fileService.openFile(normalize(productPath));
        String influenceeId = productService.getProductIdFromName(influenceeName);
        definitionService.addInfluence(influenceeId);
        productStructureService.saveProduct();
        fileService.closeFile();
    }

    @Tool("Deletes a structural relationship previously recorded for the product or knowledge module at productPath: " +
            "its BASED ON, CONSISTS OF, or INFLUENCES link to another product/module. Only the relationship entry is " +
            "removed — the related product/module file itself is untouched. Fails if no such relationship is " +
            "recorded; call getStructuralRules first when unsure.")
    public String deleteStructuralRule(
            @P("Path to the product or knowledge module, with or without the .ruletree extension") String productPath,
            @P("Type of the relationship to delete") StructuralRuleType ruleType,
            @P("Name of the related product or knowledge module on the right side of the " +
                    "relationship") String relatedName) {
        fileService.openFile(normalize(productPath));
        String relatedId = productService.getProductIdFromName(relatedName);
        boolean removed = switch (ruleType) {
            case BASED_ON -> definitionService.removeBasedOn(relatedId);
            case CONSISTS_OF -> definitionService.removeConsistsOf(relatedId);
            case INFLUENCES -> definitionService.removeInfluence(relatedId);
        };
        if (!removed) {
            throw new IllegalArgumentException("No " + ruleType + " relationship to '" + relatedName
                    + "' is recorded for this file. Call getStructuralRules to see what exists.");
        }
        productStructureService.saveProduct();
        fileService.closeFile();
        return "Deleted " + ruleType + " relationship to '" + relatedName + "'.";
    }

    @Tool(value = "Lists the structural rules currently recorded for the product or knowledge module at productPath: " +
            "its BASED ON (inheritance), CONSISTS OF (composition), and INFLUENCES (dependency) relationships, each " +
            "resolved to the related product/module name. Use this to see existing structure before adding new " +
            "structural rules or to report relationships to the user.",
            searchBehavior = SearchBehavior.ALWAYS_VISIBLE)
    @ReadOnly
    public String getStructuralRules(
            @P("Path to a product or knowledge module, with or without the .ruletree extension, e.g. " +
                    "'project1/car'") String productPath) {
        fileService.openFile(normalize(productPath));
        DefinitionInfo definition = definitionService.getDefinition();

        String basedOn = definition.basedOn().stream()
                .map(e -> productService.getProductNameFromId(e.basedOnId()))
                .collect(Collectors.joining(", "));

        String influences = definition.influences().stream()
                .map(e -> productService.getProductNameFromId(e.influenceeId()))
                .collect(Collectors.joining(", "));

        String consistsOf = definition.consistsOf().stream()
                .map(this::describeConsistsOf)
                .collect(Collectors.joining(", "));

        fileService.closeFile();
        return "Based on: " + orNone(basedOn) + "\n"
                + "Consists of: " + orNone(consistsOf) + "\n"
                + "Influences: " + orNone(influences);
    }

    private String describeConsistsOf(ConsistsOfEntry entry) {
        String name = productService.getProductNameFromId(entry.consistsOfId());
        ConsistsOfCardinality cardinality = entry.cardinality() != null
                ? entry.cardinality()
                : new ConsistsOfCardinality(false, null, null, null, null, null, null);
        List<String> parts = new ArrayList<>();
        if (entry.ruleBased()) {
            parts.add("rule-based cardinality");
        } else {
            parts.add(describeSlot("min", cardinality.minValue(), cardinality.minVariable(), "min 0"));
            parts.add(describeSlot("max", cardinality.maxValue(), cardinality.maxVariable(), "max unlimited"));
            String defaultPart = describeSlot(
                    "default",
                    cardinality.defaultValue(),
                    cardinality.defaultVariable(),
                    null);
            if (defaultPart != null) {
                parts.add(defaultPart);
            }
        }
        parts.add(entry.automaticBuildOut() ? "auto build-out" : "manual build-out");
        if (cardinality.addSubProductsSeparately()) {
            parts.add("adds sub-products separately");
        }
        return name + " (" + String.join(", ", parts) + ")";
    }

    private String describeSlot(String label, Integer value, String variable, String fallback) {
        if (variable != null) {
            return label + " by variable";
        }
        if (value != null) {
            return label + " " + value;
        }
        return fallback;
    }

    private String orNone(String value) {
        return value.isEmpty() ? "(none)" : value;
    }

    private static final String RULETREE_EXTENSION = ".ruletree";

    private static String normalize(String filePath) {
        String trimmed = filePath == null ? "" : filePath.trim();
        return trimmed.endsWith(RULETREE_EXTENSION) ? trimmed : trimmed + RULETREE_EXTENSION;
    }
}
