package com.barnabas.aimodeling.feature.rule;

import com.barnabas.aimodeling.chat.cancel.TurnCancelledException;

import com.barnabas.aimodeling.feature.file.MerlinFileService;
import com.barnabas.aimodeling.feature.product.MerlinProductStructureService;
import com.barnabas.aimodeling.feature.rule.grammar.RuleExpressionParser;
import com.barnabas.aimodeling.feature.rule.serializer.RuleSerializationService;
import com.barnabas.aimodeling.feature.workspace.MerlinTabService;
import com.barnabas.aimodeling.model.rule.BoxColor;
import com.barnabas.aimodeling.model.rule.Rule;
import com.barnabas.aimodeling.model.rule.RuleBoxAddition;
import com.barnabas.aimodeling.model.rule.RuleBoxUpdate;
import com.barnabas.aimodeling.model.rule.RuleGroup;
import com.barnabas.aimodeling.model.rule.RuleUpdate;
import com.barnabas.aimodeling.model.rule.RulesResponse;
import com.barnabas.aimodeling.platform.llm.prompt.PromptKey;
import com.barnabas.aimodeling.platform.llm.prompt.PromptLoader;
import com.barnabas.aimodeling.platform.llm.tools.ReadOnly;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.SearchBehavior;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Component
public class RuleModelingTools {

    private final MerlinFileService fileService;
    private final MerlinTabService tabService;
    private final MerlinRuleService ruleService;
    private final MerlinProductStructureService productStructureService;
    private final RuleSerializationService ruleSerializationService;
    private final RuleExpressionParser ruleExpressionParser;
    private final PromptLoader promptLoader;

    public RuleModelingTools(MerlinFileService fileService,
                             MerlinTabService tabService,
                             MerlinRuleService ruleService,
                             MerlinProductStructureService productStructureService,
                             RuleSerializationService ruleSerializationService,
                             RuleExpressionParser ruleExpressionParser,
                             PromptLoader promptLoader) {
        this.fileService = fileService;
        this.tabService = tabService;
        this.ruleService = ruleService;
        this.productStructureService = productStructureService;
        this.ruleSerializationService = ruleSerializationService;
        this.ruleExpressionParser = ruleExpressionParser;
        this.promptLoader = promptLoader;
    }

    @Tool("Edits the rules of a product or knowledge module in ONE batched call: add new rules, replace existing " +
            "rules " +
            "by index, and delete rules by index — prefer one editRules call carrying many edits over many small " +
                    "calls. " +
            "All indices are 1-based and refer to the snapshot of the rule list taken when the call starts (the " +
                    "numbering " +
            "getRules shows), so indices do NOT shift between the edits of one call: to replace rule 3 and delete " +
                    "rule 5, " +
            "pass exactly 3 and 5. Expressions follow the S-expression grammar in the RULE EXPRESSION GRAMMAR " +
                    "reference " +
            "(in your instructions, or via getRuleGrammarCheatsheet if it is not). " +
            "Example: (:-> $c_v8_ : (:= $v_horsepower_ : <500:LONG>)) creates 'when v8 is selected, horsepower " +
                    "defaults " +
            "to 500'. Names use sigils ($v variable, $c attribute, $f feature, $p product) with underscore-wrapped " +
                    "name " +
            "suffix; inline literals use <value:type> syntax. Create any elements an expression references with " +
            "editProductStructure BEFORE this call. An update replaces the rule at its index in place, keeping its " +
            "position; adds are appended at the end in the given order. Everything is validated first: if ANY " +
                    "expression " +
            "fails to parse or ANY index is invalid (out of range, duplicated update index, or the same index both " +
                    "updated " +
            "and deleted), NOTHING is changed and ALL problems are reported so you can fix them in one retry. After " +
            "validation the edits are applied in order (updates, then deletes, then adds); if the backend rejects " +
                    "one " +
            "mid-way, already-applied edits are KEPT and the result marks each edit as applied (✓), failed (✗), " +
                    "or not " +
            "attempted (○), reports the new rule count, and warns if a rule box broke. Adds and deletes change " +
                    "rule " +
            "numbering — call getRules for fresh indices before the next index-based call.")
    public String editRules(@P("Path to a product or knowledge module, with or without the .ruletree " +
            "extension") String productPath,
                            @P(value = "Rule-grammar expressions to add as new rules; appended at the end in the " +
                                    "given order. Omit if none.", required = false) List<String> add,
                            @P(value = "Rules to replace in place. Each item has: index (1-based position in the " +
                                    "rule list as numbered by getRules at the start of this call) and expression " +
                                    "(the new rule-grammar expression that replaces the rule at that position, " +
                                    "keeping its position). Omit if none.", required = false) List<RuleUpdate> update,
                            @P(value = "1-based indices of rules to delete, using the same snapshot numbering as " +
                                    "getRules. Omit if none.", required = false) List<Integer> delete) {
        List<String> adds = add == null ? List.of() : add;
        List<RuleUpdate> updates = update == null ? List.of() : update;
        List<Integer> deletes = delete == null ? List.of() : delete;
        if (adds.isEmpty() && updates.isEmpty() && deletes.isEmpty()) {
            return "No rule edits were provided.";
        }

        fileService.openFile(normalize(productPath));
        tabService.fetchTab();
        RulesResponse snapshot = ruleService.fetchRules();

        List<String> errors = new ArrayList<>();

        List<Rule> parsedAdds = new ArrayList<>();
        for (int i = 0; i < adds.size(); i++) {
            String expression = adds.get(i);
            if (expression == null || expression.isBlank()) {
                errors.add("add #" + (i + 1) + ": expression is empty");
                parsedAdds.add(null);
                continue;
            }
            try {
                parsedAdds.add(ruleExpressionParser.parse(expression));
            } catch (RuntimeException e) {
                errors.add("add #" + (i + 1) + ": " + e.getMessage());
                parsedAdds.add(null);
            }
        }

        Set<Integer> updateIndices = new LinkedHashSet<>();
        Map<Integer, String> updateOldIds = new LinkedHashMap<>();
        Map<Integer, Rule> updateReplacements = new LinkedHashMap<>();
        for (RuleUpdate item : updates) {
            if (item == null) {
                errors.add("update list contains a null item");
                continue;
            }
            if (!updateIndices.add(item.index())) {
                errors.add("rule " + item.index() + " is updated more than once");
                continue;
            }
            try {
                updateOldIds.put(item.index(), ruleSerializationService.getRuleIdByIndex(snapshot, item.index()));
            } catch (IllegalArgumentException e) {
                errors.add("update of rule " + item.index() + ": " + e.getMessage());
            }
            if (item.expression() == null || item.expression().isBlank()) {
                errors.add("update of rule " + item.index() + ": expression is empty");
            } else {
                try {
                    updateReplacements.put(item.index(), ruleExpressionParser.parse(item.expression()));
                } catch (RuntimeException e) {
                    errors.add("update of rule " + item.index() + ": " + e.getMessage());
                }
            }
        }

        Set<Integer> deleteIndices = new LinkedHashSet<>();
        boolean dedupedDeletes = false;
        for (Integer index : deletes) {
            if (index == null) {
                errors.add("delete list contains a null index");
                continue;
            }
            if (!deleteIndices.add(index)) {
                dedupedDeletes = true;
            }
        }
        Map<Integer, String> deleteIds = new LinkedHashMap<>();
        for (Integer index : deleteIndices) {
            if (updateIndices.contains(index)) {
                errors.add("rule " + index + " is both updated and deleted — do one or the other");
                continue;
            }
            try {
                deleteIds.put(index, ruleSerializationService.getRuleIdByIndex(snapshot, index));
            } catch (IllegalArgumentException e) {
                errors.add("delete of rule " + index + ": " + e.getMessage());
            }
        }

        if (!errors.isEmpty()) {
            fileService.closeFile();
            return "editRules made NO changes. Fix ALL of these and retry:\n- " + String.join("\n- ", errors);
        }

        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        List<Integer> sortedUpdateIndices = new ArrayList<>(updateOldIds.keySet());
        Collections.sort(sortedUpdateIndices);
        for (Integer index : sortedUpdateIndices) {
            String oldId = updateOldIds.get(index);
            Rule replacement = updateReplacements.get(index);
            labels.add("replace rule " + index);
            actions.add(() -> {
                ruleService.addRuleAfter(replacement, oldId);
                try {
                    ruleService.deleteRuleById(oldId);
                } catch (RuntimeException e) {
                    throw new RuntimeException("partially applied — the replacement was added but the old rule was " +
                            "NOT deleted; " +
                            "remove it with a follow-up editRules delete: " + e.getMessage());
                }
            });
        }
        for (Map.Entry<Integer, String> entry : deleteIds.entrySet()) {
            labels.add("delete rule " + entry.getKey());
            actions.add(() -> ruleService.deleteRuleById(entry.getValue()));
        }
        for (int i = 0; i < parsedAdds.size(); i++) {
            Rule rule = parsedAdds.get(i);
            labels.add("add new rule #" + (i + 1));
            actions.add(() -> ruleService.addRule(rule));
        }

        List<String> lines = new ArrayList<>();
        int applied = 0;
        int failed = 0;
        boolean stopped = false;
        for (int i = 0; i < actions.size(); i++) {
            String label = labels.get(i);
            if (stopped) {
                lines.add("○ " + label + ": not attempted");
                continue;
            }
            if (MerlinContextHolder.get().isCancelled()) {
                productStructureService.saveProduct();
                fileService.closeFile();
                throw new TurnCancelledException(MerlinContextHolder.get().getWorkspaceId());
            }
            try {
                actions.get(i).run();
                lines.add("✓ " + label);
                applied++;
            } catch (RuntimeException e) {
                lines.add("✗ " + label + ": " + e.getMessage());
                failed++;
                stopped = true;
            }
        }

        String tail;
        boolean numberingChanged = applied > updateOldIds.size();
        try {
            RulesResponse after = ruleService.fetchRules();
            int ruleCount = after.rules() == null ? 0 : after.rules().size();
            StringBuilder t = new StringBuilder();
            t.append("\nThe file now has ").append(ruleCount).append(ruleCount == 1 ? " rule" : " rules");
            if (numberingChanged) {
                t.append("; rule numbering has changed — call getRules before the next index-based edit.");
            } else {
                t.append("; rule numbering is unchanged.");
            }
            for (String warning : brokenBoxWarnings(after)) {
                t.append("\n").append(warning);
            }
            tail = t.toString();
        } catch (RuntimeException e) {
            tail = "\nCould not fetch the current rule count: " + e.getMessage()
                    + ". Call getRules before the next index-based edit.";
        }
        productStructureService.saveProduct();
        fileService.closeFile();

        int notAttempted = actions.size() - applied - failed;
        StringBuilder out = new StringBuilder();
        out.append("Rule edits for '").append(productPath).append("' (")
                .append(applied).append(" applied, ").append(failed).append(" failed, ")
                .append(notAttempted).append(" not attempted):\n");
        if (dedupedDeletes) {
            out.append("  (duplicate delete indices were deduplicated)\n");
        }
        for (String line : lines) {
            out.append("  ").append(line).append("\n");
        }
        out.append(tail);
        return out.toString();
    }

    private static List<String> brokenBoxWarnings(RulesResponse response) {
        List<Rule> rules = response.rules() == null ? List.of() : response.rules();
        List<RuleGroup> groups = response.groups() == null ? List.of() : response.groups();
        Set<String> ruleIds = new HashSet<>();
        for (Rule rule : rules) {
            ruleIds.add(rule.id());
        }
        List<String> warnings = new ArrayList<>();
        for (int i = 0; i < groups.size(); i++) {
            RuleGroup group = groups.get(i);
            if (!ruleIds.contains(group.firstContainedRule()) || !ruleIds.contains(group.lastContainedRule())) {
                String caption = group.caption() == null || group.caption().isBlank() ? "" : " \"" + group.caption()
                        + "\"";
                warnings.add("WARNING: BOX[" + (i + 1) + "]" + caption
                        + " is now broken (a boundary rule no longer exists) — repair it with an editRuleBoxes update"
                        + " supplying BOTH firstRule and lastRule, or delete it.");
            }
        }
        return warnings;
    }

    @Tool("Edits the colored boxes that visually group rules in a product's rule sheet, in ONE batched call: add " +
            "boxes, " +
            "modify boxes by index, and delete boxes by index — prefer one call carrying many edits over many " +
                    "small calls. " +
            "A box covers a contiguous range of rules given by 1-based RULE[n] indices; box indices are the BOX[n] " +
                    "numbers " +
            "getRules shows. Both refer to the snapshot taken when the call starts, so indices do NOT shift between " +
                    "the " +
            "edits of one call. Boxes are purely visual — they never change rule behavior or order — and a rule " +
                    "can belong " +
            "to at most one box, so ranges must not overlap. Everything is validated first: if ANY index or range is " +
            "invalid, NOTHING is changed and ALL problems are reported so you can fix them in one retry. After " +
                    "validation " +
            "the edits are applied in order (deletes, then updates, then adds); if the backend rejects one mid-way, " +
            "already-applied edits are KEPT and the result marks each edit as applied (✓), failed (✗), or not " +
                    "attempted (○). " +
            "The result ends with the fresh box list — use THOSE box indices in any follow-up call; rule numbering " +
                    "is " +
            "unaffected by box edits.")
    public String editRuleBoxes(@P("Path to a product or knowledge module, with or without the .ruletree " +
            "extension") String productPath,
                                @P(value = "Boxes to create. Each item has firstRule and lastRule (1-based rule " +
                                        "indices as numbered by getRules at the start of this call, firstRule <= " +
                                        "lastRule), an optional caption label, and an optional color (RED, GREEN, " +
                                        "BLUE, YELLOW, or ORANGE; default ORANGE). Omit if " +
                                                "none.", required = false) List<RuleBoxAddition> add,
                                @P(value = "Boxes to modify in place. Each item has: box (1-based BOX index as " +
                                        "numbered by getRules at the start of this call) plus only the fields to " +
                                        "change — firstRule, lastRule, caption, color; omitted fields keep their " +
                                        "current value. Pass an empty string as caption to remove the label. Omit if " +
                                        "none.", required = false) List<RuleBoxUpdate> update,
                                @P(value = "1-based BOX indices of boxes to delete, using the same snapshot " +
                                        "numbering as getRules. Deleting a box never deletes its rules. Omit if " +
                                                "none.", required = false) List<Integer> delete) {
        List<RuleBoxAddition> adds = add == null ? List.of() : add;
        List<RuleBoxUpdate> updates = update == null ? List.of() : update;
        List<Integer> deletes = delete == null ? List.of() : delete;
        if (adds.isEmpty() && updates.isEmpty() && deletes.isEmpty()) {
            return "No box edits were provided.";
        }

        fileService.openFile(normalize(productPath));
        tabService.fetchTab();
        RulesResponse snapshot = ruleService.fetchRules();
        List<Rule> rules = snapshot.rules() == null ? List.of() : snapshot.rules();
        List<RuleGroup> groups = snapshot.groups() == null ? List.of() : snapshot.groups();

        Map<String, Integer> ruleIndexById = new HashMap<>();
        for (int i = 0; i < rules.size(); i++) {
            ruleIndexById.put(rules.get(i).id(), i + 1);
        }

        List<String> errors = new ArrayList<>();

        Set<Integer> deleteIndices = new LinkedHashSet<>();
        boolean dedupedDeletes = false;
        for (Integer index : deletes) {
            if (index == null) {
                errors.add("delete list contains a null index");
                continue;
            }
            if (!deleteIndices.add(index)) {
                dedupedDeletes = true;
                continue;
            }
            if (index < 1 || index > groups.size()) {
                errors.add("delete of box " + index + ": Box index " + index + " is out of range (1.." + groups.size()
                        + ")");
            }
        }

        List<String> rangeLabels = new ArrayList<>();
        List<Integer> rangeFirsts = new ArrayList<>();
        List<Integer> rangeLasts = new ArrayList<>();
        List<Boolean> rangeTouched = new ArrayList<>();

        Set<Integer> updateIndices = new LinkedHashSet<>();
        Map<Integer, RuleGroup> mergedUpdates = new LinkedHashMap<>();
        for (RuleBoxUpdate item : updates) {
            if (item == null) {
                errors.add("update list contains a null item");
                continue;
            }
            if (!updateIndices.add(item.box())) {
                errors.add("box " + item.box() + " is updated more than once");
                continue;
            }
            if (deleteIndices.contains(item.box())) {
                errors.add("box " + item.box() + " is both updated and deleted — do one or the other");
                continue;
            }
            RuleGroup existing;
            try {
                existing = ruleSerializationService.getGroupByIndex(snapshot, item.box());
            } catch (IllegalArgumentException e) {
                errors.add("update of box " + item.box() + ": " + e.getMessage());
                continue;
            }
            if (item.firstRule() == null && item.lastRule() == null && item.caption() == null && item.color() == null) {
                errors.add("update of box " + item.box() + ": no fields to change were provided");
                continue;
            }
            Integer first = item.firstRule() != null ? item.firstRule()
                    : ruleIndexById.get(existing.firstContainedRule());
            Integer last = item.lastRule() != null ? item.lastRule()
                    : ruleIndexById.get(existing.lastContainedRule());
            if (first == null || last == null) {
                errors.add("update of box " + item.box() + ": a current boundary rule of this box no longer exists " +
                        "— supply BOTH firstRule and lastRule to repair it");
                continue;
            }
            if (!validRange(first, last, rules.size(), "update of box " + item.box(), errors)) {
                continue;
            }
            String caption = item.caption() == null ? existing.caption()
                    : (item.caption().isBlank() ? null : item.caption());
            String color = item.color() == null ? existing.color() : item.color().hex();
            mergedUpdates.put(item.box(), new RuleGroup(existing.id(), caption, color,
                    rules.get(first - 1).id(), rules.get(last - 1).id()));
            rangeLabels.add("update of box " + item.box());
            rangeFirsts.add(first);
            rangeLasts.add(last);
            rangeTouched.add(true);
        }

        List<RuleGroup> builtAdds = new ArrayList<>();
        for (int i = 0; i < adds.size(); i++) {
            RuleBoxAddition item = adds.get(i);
            String label = "add #" + (i + 1);
            if (item == null) {
                errors.add(label + ": item is null");
                continue;
            }
            if (item.firstRule() == null || item.lastRule() == null) {
                errors.add(label + ": both firstRule and lastRule are required");
                continue;
            }
            if (!validRange(item.firstRule(), item.lastRule(), rules.size(), label, errors)) {
                continue;
            }
            String caption = item.caption() == null || item.caption().isBlank() ? null : item.caption();
            String color = (item.color() == null ? BoxColor.ORANGE : item.color()).hex();
            builtAdds.add(new RuleGroup(UUID.randomUUID().toString(), caption, color,
                    rules.get(item.firstRule() - 1).id(), rules.get(item.lastRule() - 1).id()));
            rangeLabels.add("new box #" + (i + 1));
            rangeFirsts.add(item.firstRule());
            rangeLasts.add(item.lastRule());
            rangeTouched.add(true);
        }

        for (int gi = 1; gi <= groups.size(); gi++) {
            if (deleteIndices.contains(gi) || updateIndices.contains(gi)) {
                continue;
            }
            RuleGroup group = groups.get(gi - 1);
            Integer first = ruleIndexById.get(group.firstContainedRule());
            Integer last = ruleIndexById.get(group.lastContainedRule());
            if (first == null || last == null) {
                continue;
            }
            rangeLabels.add("existing box " + gi);
            rangeFirsts.add(first);
            rangeLasts.add(last);
            rangeTouched.add(false);
        }

        for (int a = 0; a < rangeLabels.size(); a++) {
            for (int b = a + 1; b < rangeLabels.size(); b++) {
                if (!rangeTouched.get(a) && !rangeTouched.get(b)) {
                    continue;
                }
                if (rangeFirsts.get(a) <= rangeLasts.get(b) && rangeFirsts.get(b) <= rangeLasts.get(a)) {
                    errors.add(rangeLabels.get(a) + " (rules " + rangeFirsts.get(a) + "-" + rangeLasts.get(a)
                            + ") overlaps "
                            + rangeLabels.get(b) + " (rules " + rangeFirsts.get(b) + "-" + rangeLasts.get(b)
                                    + ") — a rule can belong to at most one box");
                }
            }
        }

        if (!errors.isEmpty()) {
            fileService.closeFile();
            return "editRuleBoxes made NO changes. Fix ALL of these and retry:\n- " + String.join("\n- ", errors);
        }

        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        for (Integer index : deleteIndices) {
            String groupId = groups.get(index - 1).id();
            labels.add("delete box " + index);
            actions.add(() -> ruleService.deleteGroupById(groupId));
        }
        for (Map.Entry<Integer, RuleGroup> entry : mergedUpdates.entrySet()) {
            RuleGroup merged = entry.getValue();
            labels.add("modify box " + entry.getKey());
            actions.add(() -> ruleService.updateGroup(merged));
        }
        for (int i = 0; i < builtAdds.size(); i++) {
            RuleGroup newGroup = builtAdds.get(i);
            labels.add("add new box #" + (i + 1));
            actions.add(() -> ruleService.addGroup(newGroup));
        }

        List<String> lines = new ArrayList<>();
        int applied = 0;
        int failed = 0;
        boolean stopped = false;
        for (int i = 0; i < actions.size(); i++) {
            String label = labels.get(i);
            if (stopped) {
                lines.add("○ " + label + ": not attempted");
                continue;
            }
            if (MerlinContextHolder.get().isCancelled()) {
                productStructureService.saveProduct();
                fileService.closeFile();
                throw new TurnCancelledException(MerlinContextHolder.get().getWorkspaceId());
            }
            try {
                actions.get(i).run();
                lines.add("✓ " + label);
                applied++;
            } catch (RuntimeException e) {
                lines.add("✗ " + label + ": " + e.getMessage());
                failed++;
                stopped = true;
            }
        }

        String tail;
        try {
            String boxes = ruleSerializationService.serializeBoxesForAI(ruleService.fetchRules());
            tail = boxes.isEmpty()
                    ? "\nThe file now has no boxes. Rule numbering is unaffected by box edits."
                    : "\nCurrent boxes (box indices from before this call are stale; rule numbering is unaffected by " +
                            "box edits):"
                            + boxes;
        } catch (RuntimeException e) {
            tail = "\nCould not fetch the current boxes: " + e.getMessage()
                    + ". Call getRules before the next box edit.";
        }
        productStructureService.saveProduct();
        fileService.closeFile();

        int notAttempted = actions.size() - applied - failed;
        StringBuilder out = new StringBuilder();
        out.append("Box edits for '").append(productPath).append("' (")
                .append(applied).append(" applied, ").append(failed).append(" failed, ")
                .append(notAttempted).append(" not attempted):\n");
        if (dedupedDeletes) {
            out.append("  (duplicate delete indices were deduplicated)\n");
        }
        for (String line : lines) {
            out.append("  ").append(line).append("\n");
        }
        out.append(tail);
        return out.toString();
    }

    private static boolean validRange(int first, int last, int ruleCount, String label, List<String> errors) {
        boolean ok = true;
        if (first < 1 || first > ruleCount) {
            errors.add(label + ": firstRule " + first + " is out of range (1.." + ruleCount + ")");
            ok = false;
        }
        if (last < 1 || last > ruleCount) {
            errors.add(label + ": lastRule " + last + " is out of range (1.." + ruleCount + ")");
            ok = false;
        }
        if (ok && first > last) {
            errors.add(label + ": firstRule " + first + " is greater than lastRule " + last + " — firstRule must " +
                    "be <= lastRule");
            ok = false;
        }
        return ok;
    }

    @Tool(value = "Gets all rules currently active in a product, numbered from 1. Each rule is shown with its " +
            "rule-grammar expression (use as a template to compose new rules) and a plain-language description. " +
            "When talking to the user about a rule, use the plain-language description and never show the grammar " +
            "expression. To display any rule's diagram to the user, see the rule-reference marker in your " +
                    "instructions. " +
            "The RULE[n] numbers are the indices editRules takes for update/delete. After the rules, any colored " +
                    "boxes " +
            "grouping them are listed as BOX[n] with their rule ranges — those are the indices editRuleBoxes takes.",
            searchBehavior = SearchBehavior.ALWAYS_VISIBLE)
    @ReadOnly
    public String getRules(@P("Path to a product or knowledge module, with or without the .ruletree " +
            "extension") String productPath) {
        fileService.openFile(normalize(productPath));
        tabService.fetchTab();
        RulesResponse fetched = ruleService.fetchRules();
        String rules = ruleSerializationService.serializeRulesForAI(fetched);
        fileService.closeFile();
        return rules;
    }

    @Tool(value = "Returns the full RULE EXPRESSION GRAMMAR reference — sigil vocabulary, operator tokens, " +
            "structural " +
            "conventions, and worked examples. Read it before writing rule expressions — but skip this call if the " +
            "reference is already part of your instructions.",
            searchBehavior = SearchBehavior.ALWAYS_VISIBLE)
    @ReadOnly
    public String getRuleGrammarCheatsheet() {
        return promptLoader.get(PromptKey.RULE_GRAMMAR);
    }

    private static final String RULETREE_EXTENSION = ".ruletree";

    private static String normalize(String filePath) {
        String trimmed = filePath == null ? "" : filePath.trim();
        return trimmed.endsWith(RULETREE_EXTENSION) ? trimmed : trimmed + RULETREE_EXTENSION;
    }
}
