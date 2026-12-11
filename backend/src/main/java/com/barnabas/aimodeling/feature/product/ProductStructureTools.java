package com.barnabas.aimodeling.feature.product;

import com.barnabas.aimodeling.chat.cancel.TurnCancelledException;

import com.barnabas.aimodeling.feature.file.MerlinFileService;
import com.barnabas.aimodeling.feature.workspace.MerlinFolderService;
import com.barnabas.aimodeling.feature.workspace.MerlinProjectService;
import com.barnabas.aimodeling.model.product.Cardinality;
import com.barnabas.aimodeling.model.product.NumberUnit;
import com.barnabas.aimodeling.model.product.ProductStructure;
import com.barnabas.aimodeling.model.product.StructureOperation;
import com.barnabas.aimodeling.platform.llm.tools.ReadOnly;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.SearchBehavior;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class ProductStructureTools {

    private final MerlinFileService fileService;
    private final MerlinProductStructureService productStructureService;
    private final MerlinProductService productService;
    private final MerlinProjectService projectService;
    private final MerlinFolderService folderService;

    public ProductStructureTools(MerlinFileService fileService,
                                 MerlinProductStructureService productStructureService,
                                 MerlinProductService productService,
                                 MerlinProjectService projectService,
                                 MerlinFolderService folderService) {
        this.fileService = fileService;
        this.productStructureService = productStructureService;
        this.productService = productService;
        this.projectService = projectService;
        this.folderService = folderService;
    }

    @Tool(value = "Retrieves the structure of a given product or knowledge module as an indented tree: one line per " +
            "element with its kind (feature/attribute/variable/folder), cardinality, and flags (hidden, computed, " +
            "qty link).",
            searchBehavior = SearchBehavior.ALWAYS_VISIBLE)
    @ReadOnly
    public String getProductStructure(@P("Path to a product or knowledge module, with or without the .ruletree " +
            "extension, e.g. 'folder-1/car'") String productPath) {
        fileService.openFile(normalize(productPath));
        ProductStructure structure = productStructureService.getProductStructure();
        fileService.closeFile();
        return ProductStructureFormatter.formatStructure(stripExtension(productPath), structure);
    }

    @Tool(value = "Lists all files and products in the workspace. Call this first when you need to find a product " +
            "path. Returns project names and one file path per line with its type.",
            searchBehavior = SearchBehavior.ALWAYS_VISIBLE)
    @ReadOnly
    public String getAllElements() {
        return ProductStructureFormatter.formatWorkspace(fileService.getWorkspaceElements());
    }

    @Tool("Creates a new product")
    public void createProduct(@P("New product path, with or without the .ruletree extension, e.g. " +
            "'project1/product1'") String productPath) {
        fileService.createFile(normalize(productPath), "PRODUCT");
    }

    @Tool("Creates a new knowledge module. Knowledge modules carry features, attributes, variables, and rules just " +
            "like products; they're meant to be reused/inherited by other products via the basedOn relationship.")
    public void createKnowledgeModule(@P("New knowledge module path, with or without the .ruletree extension, e.g. " +
            "'project1/wheel_kit'") String knowledgeModulePath) {
        fileService.createFile(normalize(knowledgeModulePath), "KNOWLEDGE_MODULE");
    }

    @Tool("Creates a new, empty project. A project is the top-level container that products and knowledge modules " +
            "live inside - in a path like 'project1/car', 'project1' is the project. Create the project before " +
            "creating files inside it.")
    public void createProject(@P("New project name, e.g. 'project1'") String projectName) {
        projectService.createProject(projectName);
    }

    @Tool("Deletes a project and everything inside it - all of its products, knowledge modules, and other files. " +
            "This is irreversible. The project is resolved by name; call getAllElements first if you are unsure of " +
            "the exact project name.")
    public void deleteProject(@P("Name of the project to delete, e.g. 'project1'") String projectName) {
        String projectId = projectService.getProjectIdFromName(projectName);
        projectService.deleteProject(projectId);
    }

    @Tool("Deletes any file in the workspace - a product, knowledge module, or any other file - at the given path. " +
            "This is irreversible. The path must include the file extension; call getAllElements first if you are " +
            "unsure of the exact path.")
    public void deleteFile(@P("Path to the file to delete, WITH extension, e.g. " +
            "'project1/product1.ruletree'") String filePath) {
        fileService.deleteFile(filePath);
    }

    @Tool("Saves and closes a file, releasing the editing lock on it. Files you edit are saved and closed " +
            "automatically, so use this only to recover when an operation fails because the file is still open or " +
            "locked - most often when deleteFile fails because the file is in use: call saveAndCloseFile on that " +
            "path, then retry. The path must include the file extension; call getAllElements first if you are unsure " +
            "of the exact path.")
    public void saveAndCloseFile(@P("Path to the file to save and close, WITH extension, e.g. " +
            "'project1/product1.ruletree'") String filePath) {
        fileService.openFile(filePath);
        fileService.saveFile();
        fileService.closeFile();
    }

    @Tool("Creates a new, empty folder inside a project. Folder paths start with the project name, e.g. " +
            "'project1/parts' or nested 'project1/parts/engines'; the project must already exist. An empty folder " +
            "does NOT appear in getAllElements - folders only show up implicitly through the paths of the files " +
            "inside them - so after creating it, create files in it rather than re-checking the listing.")
    public void createFolder(@P("Path of the new folder, starting with the project name, e.g. " +
            "'project1/parts'") String folderPath) {
        folderService.createFolder(folderPath);
    }

    @Tool("Deletes a folder and everything inside it - all of its products, knowledge modules, subfolders, and other " +
            "files. This is irreversible. Call getAllElements first if you are unsure of the exact folder path or " +
            "what the folder still contains.")
    public void deleteFolder(@P("Path of the folder to delete, starting with the project name, e.g. " +
            "'project1/parts'") String folderPath) {
        folderService.deleteFolder(folderPath);
    }

    @Tool("Moves or renames a folder together with all of its content. Moving and renaming are the same operation: a " +
            "different parent in the destination path moves the folder, a different last segment renames it, and " +
            "both at once do both. Both paths start with the project name, so a folder can also be moved into " +
            "another (existing) project. Call getAllElements first if you are unsure of the exact source path.")
    public void moveFolder(@P("Current folder path, e.g. 'project1/parts'") String sourceFolderPath,
                           @P("Destination folder path including the (possibly new) folder name, e.g. " +
                                   "'project2/engine-parts'") String destinationFolderPath) {
        folderService.moveFolder(sourceFolderPath, destinationFolderPath);
    }

    @Tool("Moves or renames any file in the workspace - a product, knowledge module, or any other file. Moving and " +
            "renaming are the same operation: a different folder in the destination path moves the file, a different " +
            "file name renames it. Both paths must include the file extension, and the destination must keep the " +
            "same extension as the source. If this fails because the file is open or locked, call saveAndCloseFile " +
            "on the source path, then retry. Call getAllElements first if you are unsure of the exact source path.")
    public void moveFile(@P("Current file path, WITH extension, e.g. " +
            "'project1/parts/wheel.ruletree'") String sourceFilePath,
                         @P("Destination file path, WITH extension, e.g. " +
                                 "'project2/parts/wheel_v2.ruletree'") String destinationFilePath) {
        fileService.moveFile(sourceFilePath, destinationFilePath);
    }

    @Tool("Edits the structure of a product or knowledge module in ONE batched call. Pass an ordered list of " +
            "operations; " +
            "they run sequentially in a single editing session, so a later operation can reference an element " +
                    "created " +
            "earlier in the SAME call (e.g. ADD_FEATURE 'Maximum voltage' then ADD_VARIABLE 'max_voltage' with " +
            "parent='Maximum voltage'). Prefer one call with many operations over many small calls. Operations: " +
            "ADD_FEATURE creates a feature — its name is the label the end user sees in the configurator (for a " +
                    "variable " +
            "holder it is the field label), so make it presentable, never a throwaway like 'holder'; a feature ends " +
                    "up " +
            "holding either attributes or exactly one variable; by default it is created at the root, pass parent to " +
            "create it inside an existing folder. " +
            "ADD_FOLDER creates an organizational folder in the feature structure — folders group features and " +
                    "other " +
            "folders (nested folders are allowed), have no cardinality, and are referenced in rules as $d_<name>_. " +
            "ADD_ATTRIBUTE creates a selectable option under a parent feature. " +
            "ADD_VARIABLE creates a typed variable inside a feature; the parent MUST be a feature that stays " +
                    "otherwise " +
            "empty — create the dedicated holder with ADD_FEATURE earlier in the same call; pick INTEGER for " +
                    "whole-number " +
            "quantities, FLOAT for decimal measurements, CURRENCY for money (rendered with a currency symbol in " +
                    "M.Sales), " +
            "TEXT/DATE/FILE for other inputs; the variable's own name is internal and appears only in rules as " +
                    "$v_<name>_. " +
            "ADD_QUANTITY_VARIABLE creates a 'how many?' variable whose value MULTIPLIES the target element's price " +
                    "during " +
            "configuration — reach for it for per-unit/quantity pricing instead of a plain number variable; it " +
                    "builds and " +
            "hides its own holder feature and links it to the target via linkedQuantity, so do NOT build that holder " +
            "yourself; eligible targets: a feature that does not already hold a variable, or an attribute " +
            "whose parent feature is multi-select; one quantity per element; the variable is named quantity_<target " +
                    "name> " +
            "(referenceable in rules as $v_quantity_<target name>_) and can be tuned by SET_* operations later in " +
                    "the " +
            "same call; the operation fails if an element already carries that name or quantity_<target " +
                    "name>_holder. " +
            "MOVE_ELEMENT moves an existing feature or folder into a folder, or to the root when parent is omitted " +
                    "— " +
            "use it to reorganize the structure; attributes and variables cannot be moved. " +
            "DELETE_ELEMENT deletes a feature, folder, attribute, or variable by name (irreversible; deleting a " +
                    "feature " +
            "or folder removes everything nested under it; deleting an element with a quantity removes its " +
                    "hidden " +
            "quantity holder too; deleting a quantity variable or its holder unlinks the target and removes the " +
                    "quantity). " +
            "SET_NUMBER_CONSTRAINTS sets min/max/default on a number variable (omitted fields stay unchanged). " +
            "SET_NUMBER_UNIT sets the unit of an INTEGER or FLOAT variable (never CURRENCY — its unit is the " +
                    "currency " +
            "symbol, configured elsewhere; USER_DEFINED requires customUnit). " +
            "SET_NUMBER_PRECISION sets decimal places on FLOAT/CURRENCY (never INTEGER). " +
            "SET_TEXT_CONSTRAINTS sets length/pattern/default on a TEXT variable (omitted fields stay unchanged). " +
            "SET_FILE_CONSTRAINTS sets upload rules on a FILE variable. " +
            "SET_VARIABLE_COMPUTED with computed=true removes user input so rules drive the value (add those rules " +
                    "with " +
            "editRules); computed=false restores user input. " +
            "All operations are shape-checked first — if any is missing required fields, NOTHING is applied and " +
                    "every " +
            "problem is reported so you can fix them in one retry. Then they run in order and stop at the first " +
                    "runtime " +
            "failure: already-applied operations are KEPT and saved, and the result marks each operation as applied " +
                    "(✓), " +
            "failed (✗), or not attempted (○). Call getProductStructure if you need to inspect the resulting " +
                    "structure.")
    public String editProductStructure(@P("Path to a product or knowledge module, with or without the .ruletree " +
            "extension, e.g. 'project1/product1'") String productPath,
                                       @P("The operations, applied in order. Each item sets 'op' plus ONLY the " +
                                               "fields that op needs, leaving all others out: " +
                                               "ADD_FEATURE: name, mandatory (true = mandatory), multiSelect (true = " +
                                                       "multi-select), parent (optional folder name to create the " +
                                                       "feature inside). " +
                                               "ADD_FOLDER: name, parent (optional parent folder name for nesting). " +
                                               "MOVE_ELEMENT: element (feature or folder name), parent (destination " +
                                                       "folder name; omit to move to the root). " +
                                               "ADD_ATTRIBUTE: name, parent (parent feature name). " +
                                               "ADD_VARIABLE: name, parent (holder feature name), variableType " +
                                                       "(TEXT|INTEGER|FLOAT|CURRENCY|DATE|FILE). " +
                                               "ADD_QUANTITY_VARIABLE: element (target feature or attribute name), " +
                                                       "quantityType (INTEGER|FLOAT|CURRENCY). " +
                                               "DELETE_ELEMENT: element. " +
                                               "SET_NUMBER_CONSTRAINTS: element (variable name) plus any of min, " +
                                                       "max, defaultNumber. " +
                                               "SET_NUMBER_UNIT: element, unit, customUnit (only when " +
                                                       "unit=USER_DEFINED). " +
                                               "SET_NUMBER_PRECISION: element, precision (decimal places). " +
                                               "SET_TEXT_CONSTRAINTS: element plus any of minLength, maxLength, " +
                                                       "pattern (regex), defaultText. " +
                                               "SET_FILE_CONSTRAINTS: element, allowMultiple, fileRestriction " +
                                                       "(NONE|IMAGES|DOCUMENTS). " +
                                               "SET_VARIABLE_COMPUTED: element, " +
                                                       "computed.") List<StructureOperation> operations) {
        if (operations == null || operations.isEmpty()) {
            return "No operations were provided.";
        }

        List<String> problems = validateOperations(operations);
        if (!problems.isEmpty()) {
            return "editProductStructure made NO changes. Fix ALL of these and retry:\n- " + String.join(
                    "\n- ",
                    problems);
        }

        fileService.openFile(normalize(productPath));

        List<String> lines = new ArrayList<>();
        int applied = 0;
        int failed = 0;
        boolean stopped = false;
        for (int i = 0; i < operations.size(); i++) {
            StructureOperation operation = operations.get(i);
            String label = "[" + (i + 1) + "] " + describe(operation);
            if (stopped) {
                lines.add(label + " — ○ not attempted");
                continue;
            }
            if (MerlinContextHolder.get().isCancelled()) {
                productStructureService.saveProduct();
                fileService.closeFile();
                throw new TurnCancelledException(MerlinContextHolder.get().getWorkspaceId());
            }
            try {
                applyOperation(operation);
                lines.add(label + " — ✓");
                applied++;
            } catch (RuntimeException e) {
                lines.add(label + " — ✗ " + e.getMessage());
                failed++;
                stopped = true;
            }
        }

        productStructureService.saveProduct();
        fileService.closeFile();

        StringBuilder out = new StringBuilder();
        out.append("Applied ").append(applied).append(" of ").append(operations.size())
                .append(" operations to '").append(productPath).append("'");
        if (failed > 0) {
            out.append(" (stopped at the first failure; applied operations are kept)");
        }
        out.append(":\n");
        for (String line : lines) {
            out.append("  ").append(line).append("\n");
        }
        return out.toString();
    }

    private List<String> validateOperations(List<StructureOperation> operations) {
        List<String> problems = new ArrayList<>();
        for (int i = 0; i < operations.size(); i++) {
            StructureOperation o = operations.get(i);
            String at = "[" + (i + 1) + "] ";
            if (o == null || o.op() == null) {
                problems.add(at + "missing 'op'");
                continue;
            }
            String head = at + o.op() + ": ";
            switch (o.op()) {
                case ADD_FEATURE -> {
                    if (!hasText(o.name())) problems.add(head + "missing 'name' (the feature's user-facing label)");
                    if (o.mandatory() == null) problems.add(head + "missing 'mandatory' (true = mandatory, false = " +
                            "optional)");
                    if (o.multiSelect() == null) problems.add(head + "missing 'multiSelect' (true = multi-select, " +
                            "false = single-select)");
                }
                case ADD_ATTRIBUTE -> {
                    if (!hasText(o.name())) problems.add(head + "missing 'name'");
                    if (!hasText(o.parent())) problems.add(head + "missing 'parent' (the parent feature name)");
                }
                case ADD_VARIABLE -> {
                    if (!hasText(o.name())) problems.add(head + "missing 'name'");
                    if (!hasText(o.parent())) problems.add(head + "missing 'parent' (the holder feature name)");
                    if (o.variableType() == null) problems.add(head + "missing 'variableType' " +
                            "(TEXT|INTEGER|FLOAT|CURRENCY|DATE|FILE)");
                }
                case ADD_QUANTITY_VARIABLE -> {
                    if (!hasText(o.element())) problems.add(head + "missing 'element' (the target feature or " +
                            "attribute name)");
                    if (o.quantityType() == null) problems.add(head + "missing 'quantityType' " +
                            "(INTEGER|FLOAT|CURRENCY)");
                }
                case ADD_FOLDER -> {
                    if (!hasText(o.name())) problems.add(head + "missing 'name'");
                }
                case MOVE_ELEMENT -> {
                    if (!hasText(o.element())) problems.add(head + "missing 'element' (the feature or folder to move)");
                }
                case DELETE_ELEMENT -> {
                    if (!hasText(o.element())) problems.add(head + "missing 'element' (the name of the element to " +
                            "delete)");
                }
                case SET_NUMBER_CONSTRAINTS -> {
                    if (!hasText(o.element())) problems.add(head + "missing 'element' (the variable name)");
                    if (o.min() == null && o.max() == null && o.defaultNumber() == null)
                      problems.add(head + "set at least one of 'min', 'max', 'defaultNumber'");
                }
                case SET_NUMBER_UNIT -> {
                    if (!hasText(o.element())) problems.add(head + "missing 'element' (the variable name)");
                    if (o.unit() == null) problems.add(head + "missing 'unit'");
                    if (o.unit() == NumberUnit.USER_DEFINED && !hasText(o.customUnit()))
                      problems.add(head + "unit USER_DEFINED requires 'customUnit'");
                }
                case SET_NUMBER_PRECISION -> {
                    if (!hasText(o.element())) problems.add(head + "missing 'element' (the variable name)");
                    if (o.precision() == null) problems.add(head + "missing 'precision' (decimal places)");
                }
                case SET_TEXT_CONSTRAINTS -> {
                    if (!hasText(o.element())) problems.add(head + "missing 'element' (the variable name)");
                    if (o.minLength() == null && o.maxLength() == null && o.pattern() == null
                            && o.defaultText() == null)
                        problems.add(head + "set at least one of 'minLength', 'maxLength', 'pattern', 'defaultText'");
                }
                case SET_FILE_CONSTRAINTS -> {
                    if (!hasText(o.element())) problems.add(head + "missing 'element' (the variable name)");
                    if (o.allowMultiple() == null) problems.add(head + "missing 'allowMultiple'");
                    if (o.fileRestriction() == null) problems.add(head + "missing 'fileRestriction' " +
                            "(NONE|IMAGES|DOCUMENTS)");
                }
                case SET_VARIABLE_COMPUTED -> {
                    if (!hasText(o.element())) problems.add(head + "missing 'element' (the variable name)");
                    if (o.computed() == null) problems.add(head + "missing 'computed' (true = rules drive the value)");
                }
            }
        }
        return problems;
    }

    private void applyOperation(StructureOperation o) {
        switch (o.op()) {
            case ADD_FEATURE -> productStructureService.addFeature(
                    o.name(),
                    Cardinality.of(o.mandatory(), o.multiSelect()),
                    o.parent());
            case ADD_ATTRIBUTE -> productStructureService.addAttribute(o.name(), o.parent());
            case ADD_VARIABLE -> productStructureService.addVariable(o.name(), o.parent(), o.variableType());
            case ADD_QUANTITY_VARIABLE -> productStructureService.createQuantityVariable(
                    o.element(),
                    o.quantityType().variableType());
            case ADD_FOLDER -> productStructureService.addFolder(o.name(), o.parent());
            case MOVE_ELEMENT -> productStructureService.moveElement(o.element(), o.parent());
            case DELETE_ELEMENT -> productStructureService.deleteElementByName(o.element());
            case SET_NUMBER_CONSTRAINTS -> productStructureService.setNumberConstraints(
                    o.element(),
                    o.min(),
                    o.max(),
                    o.defaultNumber());
            case SET_NUMBER_UNIT -> productStructureService.setNumberUnit(o.element(), o.unit(), o.customUnit());
            case SET_NUMBER_PRECISION -> productStructureService.setNumberPrecision(o.element(), o.precision());
            case SET_TEXT_CONSTRAINTS -> productStructureService.setTextConstraints(
                    o.element(),
                    o.minLength(),
                    o.maxLength(),
                    o.pattern(),
                    o.defaultText());
            case SET_FILE_CONSTRAINTS -> productStructureService.setFileConstraints(
                    o.element(),
                    o.allowMultiple(),
                    o.fileRestriction());
            case SET_VARIABLE_COMPUTED -> productStructureService.setVariableComputed(o.element(), o.computed());
        }
    }

    private String describe(StructureOperation o) {
        return switch (o.op()) {
            case ADD_FEATURE, ADD_VARIABLE, ADD_FOLDER -> hasText(o.parent())
                    ? o.op() + " '" + o.name() + "' under '" + o.parent() + "'"
                    : o.op() + " '" + o.name() + "'";
            case ADD_ATTRIBUTE -> o.op() + " '" + o.name() + "' under '" + o.parent() + "'";
            case MOVE_ELEMENT -> o.op() + " '" + o.element() + "' to '" + (hasText(o.parent()) ? o.parent() : "root")
                    + "'";
            default -> o.op() + " on '" + o.element() + "'";
        };
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static final String RULETREE_EXTENSION = ".ruletree";

    private static String normalize(String filePath) {
        String trimmed = filePath == null ? "" : filePath.trim();
        return trimmed.endsWith(RULETREE_EXTENSION) ? trimmed : trimmed + RULETREE_EXTENSION;
    }

    private static String stripExtension(String filePath) {
        String trimmed = filePath == null ? "" : filePath.trim();
        return trimmed.endsWith(RULETREE_EXTENSION)
                ? trimmed.substring(0, trimmed.length() - RULETREE_EXTENSION.length())
                : trimmed;
    }
}
