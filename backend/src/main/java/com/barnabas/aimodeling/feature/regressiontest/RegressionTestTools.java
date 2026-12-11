package com.barnabas.aimodeling.feature.regressiontest;

import com.barnabas.aimodeling.feature.file.MerlinFileService;

import com.barnabas.aimodeling.feature.product.MerlinProductService;
import com.barnabas.aimodeling.model.product.ProductEntry;
import com.barnabas.aimodeling.model.product.ProductResponse;
import com.barnabas.aimodeling.model.regressiontest.RegressionTestResult;
import com.barnabas.aimodeling.model.regressiontest.RegressionTestRunResponse;
import com.barnabas.aimodeling.model.regressiontest.RegressionTestStep;
import com.barnabas.aimodeling.platform.llm.prompt.RegressionTestGrammar;
import com.barnabas.aimodeling.platform.llm.tools.ReadOnly;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContext;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.SearchBehavior;
import dev.langchain4j.agent.tool.Tool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class RegressionTestTools {

    private static final String FILE_EXTENSION = ".regtest";
    private static final String FILE_TYPE = "REGRESSION_TEST";
    private static final int MAX_CONFIG_CHECK_FAILURES = 3;

    private static final Logger log = LoggerFactory.getLogger(RegressionTestTools.class);

    private final MerlinFileService fileService;
    private final MerlinRegressionTestService regressionTestService;
    private final RegressionTestNameTranslator nameTranslator;
    private final MerlinProductService productService;

    public RegressionTestTools(MerlinFileService fileService,
                               MerlinRegressionTestService regressionTestService,
                               RegressionTestNameTranslator nameTranslator,
                               MerlinProductService productService) {
        this.fileService = fileService;
        this.regressionTestService = regressionTestService;
        this.nameTranslator = nameTranslator;
        this.productService = productService;
    }

    private MerlinContext ctx() {
        return MerlinContextHolder.get();
    }

    @Tool(value = "Returns the regression-test grammar reference. Regression tests are plain-text .regtest files "
            + "that script a configuration session against a product and assert on the expected outcome. Always "
            + "call this before writing or editing a regression test. Related tools: readRegressionTest reads an "
            + "existing test, editRegressionTest creates or overwrites a test, runRegressionTest executes one and "
            + "reports per-step results.",
            searchBehavior = SearchBehavior.ALWAYS_VISIBLE)
    @ReadOnly
    public String getRegressionGrammar() {
        return RegressionTestGrammar.getGrammar();
    }

    @Tool("Creates a new, empty regression test file (.regtest) at the given path. Use this to add a regression "
            + "test to the workspace; afterwards write its content with editRegressionTest. editRegressionTest also "
            + "creates the file on its own if it is missing, so this tool is only needed to add an empty test up " +
                    "front.")
    public String createRegressionTest(@P("New regression test path without extension, e.g. " +
            "'project1/car_smoke'") String filePath) {
        String path = normalize(filePath);
        if (fileService.fileExists(path)) {
            return "Regression test '" + path + "' already exists.";
        }
        fileService.createFile(path, FILE_TYPE);
        return "Created regression test '" + path + "'.";
    }

    @Tool("Reads the current content of a regression test file. Use this before editRegressionTest when modifying "
            + "an existing test, since editRegressionTest fully replaces the file content. Element IDs in the test's "
            + "define lines are translated back to element names automatically, so you read and write names only.")
    @ReadOnly
    public String readRegressionTest(@P("Path to the regression test file, with or without the .regtest extension, " +
            "e.g. 'project1/car_smoke'") String filePath) {
        String path = normalize(filePath);
        String editingId = fileService.openFile(path);
        String content = regressionTestService.getContent();
        String names = nameTranslator.idsToNames(content);
        fileService.closeFile(editingId);
        return names;
    }

    @Tool("Creates or overwrites a regression test file with the given content and saves it. The content fully "
            + "REPLACES any previous content — read the file first with readRegressionTest if you only want to "
            + "modify it. The content must follow the grammar from getRegressionGrammar. The file is created "
            + "automatically if it does not exist yet. The element names in your define lines are translated to "
            + "internal IDs automatically; a name that does not match any product or element fails the save with "
            + "an error telling you which name was wrong.")
    public String editRegressionTest(@P("Path to the regression test file, with or without the .regtest extension, " +
            "e.g. 'project1/car_smoke'") String filePath,
                                     @P("The new full content of the regression test") String content) {
        String path = normalize(filePath);
        String translated = nameTranslator.namesToIds(content);
        boolean existed = fileService.fileExists(path);
        if (!existed) {
            fileService.createFile(path, FILE_TYPE);
        }
        fileService.openFile(path);
        regressionTestService.updateContent(translated);
        fileService.saveFile();
        fileService.closeFile();
        return (existed ? "Updated" : "Created") + " and saved regression test '" + path + "'.";
    }

    @Tool("Runs the given regression test file against the workspace and waits for it to finish (this may take up "
            + "to two minutes), then returns a report with the result of every step. Failed assertions include "
            + "expected-vs-actual details. Does not modify the model, but starting a run aborts any regression "
            + "test run already in progress for the workspace. Run this after writing a test, and re-run after "
            + "fixing the model or the test to confirm.")
    @ReadOnly
    public String runRegressionTest(@P("Path to the regression test file, with or without the .regtest extension, " +
            "e.g. 'project1/car_smoke'") String filePath) {
        String path = normalize(filePath);
        RegressionTestRunResponse response = regressionTestService.runAndWait(path);
        return RegressionTestReportFormatter.format(path, response);
    }

    @Tool(value = "Checks that a product or knowledge module can actually be configured — that at least "
            + "one valid configuration exists. The static checkers (runWorkspaceCheckers) do NOT catch a "
            + "model that has no possible configuration (an over-constrained mandatory feature, or rules "
            + "that contradict each other); this does, by actually starting a configuration session for "
            + "it. Call this after you finish creating or changing a product (its features, attributes, "
            + "variables, rules, or relationships), once the checkers are clean. It does not modify the "
            + "model. Returns a line starting with 'OK' if the model loads, or 'FAILED' with the reason "
            + "if no valid configuration exists — in that case fix the model and call this again. May "
            + "take up to about two minutes. You may tell the user what this verifies (that the "
            + "model has a valid configuration), but not how it works: it internally creates and "
            + "removes a throwaway test, and that mechanism is an implementation detail to keep to "
            + "yourself.",
            searchBehavior = SearchBehavior.ALWAYS_VISIBLE)
    @ReadOnly
    public String checkModelLoads(@P("Exact product or knowledge-module name, or its path, e.g. 'my_car' or " +
            "'project1/my_car'") String product) {
        ProductEntry target = resolveProduct(product);
        if (target == null) {
            return "FAILED — no product or knowledge module named or at '" + product
                    + "' exists. Call getAllElements to find the exact name, then try again.";
        }

        if (ctx().configCheckFailureCount(target.name()) >= MAX_CONFIG_CHECK_FAILURES) {
            return stopVerdict(target.name(), ctx().configCheckFailureCount(target.name()),
                    ctx().lastConfigCheckReasonFor(target.name()));
        }

        String location = target.location() != null ? target.location() : target.name();
        String folder = parentOf(location);
        String unique = stripExt(baseName(location)) + "__selfcheck_"
                + UUID.randomUUID().toString().substring(0, 8);
        String testPath = (folder.isEmpty() ? unique : folder + "/" + unique) + FILE_EXTENSION;
        String content = "define p = " + target.id() + ";\nproduct p;\n";

        String editingId = null;
        try {
            fileService.createFile(testPath, FILE_TYPE);
            editingId = fileService.openFile(testPath);
            regressionTestService.updateContent(content);
            fileService.saveFile();
            RegressionTestRunResponse response = regressionTestService.runAndWait(testPath);
            String verdict = verdict(target.name(), response);
            if (verdict.startsWith("OK")) {
                ctx().resetConfigCheck(target.name());
                return verdict;
            }
            if (verdict.startsWith("FAILED")) {
                String reason = failureReason(response);
                int attempts = ctx().recordConfigCheckFailure(target.name(), reason);
                if (attempts >= MAX_CONFIG_CHECK_FAILURES) {
                    return stopVerdict(target.name(), attempts, reason);
                }
            }
            return verdict;
        } finally {
            try {
                fileService.closeFile(editingId);
            } catch (RuntimeException e) {
                log.warn("Failed to close self-check working copy '{}': {}", testPath, e.toString());
            }
            try {
                fileService.deleteFile(testPath);
            } catch (RuntimeException e) {
                log.warn("Failed to delete self-check test '{}': {}", testPath, e.toString());
            }
        }
    }

    private ProductEntry resolveProduct(String input) {
        if (input == null || input.isBlank()) {
            return null;
        }
        String trimmed = input.trim();
        ProductResponse products = productService.getAllProducts();
        if (products == null || products.products() == null) {
            return null;
        }
        List<ProductEntry> all = products.products();
        for (ProductEntry p : all) {
            if (trimmed.equals(p.name())) {
                return p;
            }
        }
        if (trimmed.contains("/")) {
            for (ProductEntry p : all) {
                if (p.location() != null && stripExt(p.location()).equals(stripExt(trimmed))) {
                    return p;
                }
            }
        }
        String key = stripExt(baseName(trimmed));
        for (ProductEntry p : all) {
            if (key.equals(p.name())) {
                return p;
            }
            if (p.location() != null && key.equals(stripExt(baseName(p.location())))) {
                return p;
            }
        }
        return null;
    }

    private static String verdict(String productName, RegressionTestRunResponse response) {
        List<RegressionTestResult> tests = response == null ? null : response.tests();
        if (tests == null || tests.isEmpty()) {
            return "INCONCLUSIVE — the configuration check for '" + productName
                    + "' returned no result. You may try again once.";
        }
        RegressionTestResult test = tests.get(0);
        String result = test.result() == null ? "" : test.result();
        String problem = findFailingStep(test.steps());
        if ("ERROR".equals(result) || "FAILURE".equals(result) || problem != null) {
            String reason = problem != null ? problem : ("run result " + (result.isEmpty() ? "UNKNOWN" : result));
            return "FAILED — '" + productName + "' has no possible configuration: " + reason
                    + ". The static checkers do not catch this. Fix the model (commonly an over-constrained "
                    + "mandatory feature or contradictory rules), then call checkModelLoads again.";
        }
        if ("SUCCESS".equals(result)) {
            return "OK — '" + productName + "' can be configured (a valid configuration exists).";
        }
        return "INCONCLUSIVE — the configuration check for '" + productName + "' did not complete ("
                + (result.isEmpty() ? "no result" : result) + "). You may try again once.";
    }

    private static String failureReason(RegressionTestRunResponse response) {
        List<RegressionTestResult> tests = response == null ? null : response.tests();
        if (tests == null || tests.isEmpty()) {
            return "";
        }
        RegressionTestResult test = tests.get(0);
        String result = test.result() == null ? "" : test.result();
        String problem = findFailingStep(test.steps());
        if (problem != null) {
            return problem;
        }
        return "run result " + (result.isEmpty() ? "UNKNOWN" : result);
    }

    private static String stopVerdict(String productName, int attempts, String reason) {
        String lastReason = reason == null || reason.isBlank() ? "no reason reported" : reason;
        return "STOP — '" + productName + "' still has no possible configuration after " + attempts
                + " configuration checks; the last failure was: " + lastReason
                + ". Do NOT call checkModelLoads on this product again, and do NOT delete or rebuild the product, "
                + "its features, or its rules in another attempt — re-checking will keep failing. Stop now and tell "
                + "the user plainly that '" + productName + "' cannot be configured as currently modelled, quoting "
                + "this reason. A common culprit is a hard assignment equation: a bare (:= ...) rule, or (:= ...) "
                + "under ->, must hold at all times, so two assignments of the same variable collide — leaving no "
                + "possible configuration, or silently making the triggering options unselectable. Value assignments "
                + "belong under :-> (implies as default), with the product on the left for always-on values and "
                + "formulas. Contradictory rules are another cause. Reporting this clearly is completing the task.";
    }

    private static String findFailingStep(List<RegressionTestStep> steps) {
        if (steps == null) {
            return null;
        }
        for (RegressionTestStep step : steps) {
            if (step == null) {
                continue;
            }
            if ("ERROR".equals(step.result()) || "FAILURE".equals(step.result())) {
                StringBuilder sb = new StringBuilder();
                if (step.caption() != null && !step.caption().isBlank()) {
                    sb.append(step.caption());
                }
                if (step.details() != null && !step.details().isBlank()) {
                    if (sb.length() > 0) {
                        sb.append(" — ");
                    }
                    sb.append(step.details());
                }
                if (sb.length() > 0) {
                    return sb.toString();
                }
            }
            String nested = findFailingStep(step.steps());
            if (nested != null) {
                return nested;
            }
        }
        return null;
    }

    private static String baseName(String path) {
        if (path == null) {
            return "";
        }
        int slash = path.lastIndexOf('/');
        return slash >= 0 ? path.substring(slash + 1) : path;
    }

    private static String parentOf(String path) {
        if (path == null) {
            return "";
        }
        int slash = path.lastIndexOf('/');
        return slash >= 0 ? path.substring(0, slash) : "";
    }

    private static String stripExt(String name) {
        if (name == null) {
            return "";
        }
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private static String normalize(String filePath) {
        String trimmed = filePath == null ? "" : filePath.trim();
        return trimmed.endsWith(FILE_EXTENSION) ? trimmed : trimmed + FILE_EXTENSION;
    }
}
