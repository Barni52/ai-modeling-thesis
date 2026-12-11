package com.barnabas.aimodeling.feature.regressiontest;

import com.barnabas.aimodeling.model.regressiontest.RegressionTestResult;
import com.barnabas.aimodeling.model.regressiontest.RegressionTestRunResponse;
import com.barnabas.aimodeling.model.regressiontest.RegressionTestStep;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class RegressionTestReportFormatter {

    private static final int MAX_STEPS_RENDERED = 100;

    private static final List<String> RESULT_ORDER = List.of("SUCCESS", "FAILURE", "ERROR", "CANCELED", "PENDING");

    private RegressionTestReportFormatter() {
    }

    static String format(String filePath, RegressionTestRunResponse response) {
        List<RegressionTestResult> tests = response == null ? null : response.tests();
        if (tests == null || tests.isEmpty()) {
            return "The regression test run completed but returned no test results for '" + filePath
                    + "'. Verify the file exists and is a valid regression test.";
        }

        Map<String, Integer> counts = countByResult(tests);

        StringBuilder sb = new StringBuilder();
        sb.append("Regression test run for '")
                .append(filePath)
                .append("': ")
                .append(tests.size())
                .append(tests.size() == 1 ? " test" : " tests")
                .append(" — ")
                .append(summarize(counts))
                .append(".\n");

        for (RegressionTestResult test : tests) {
            sb.append('\n');
            appendTest(sb, test);
        }

        appendGuidance(sb, counts);
        return sb.toString();
    }

    private static void appendTest(StringBuilder sb, RegressionTestResult test) {
        String result = resultOf(test.result());
        sb.append('[').append(result).append("] ").append(test.path() == null ? "(unknown path)" : test.path());
        if (test.duration() != null) {
            sb.append(" (").append(Math.round(test.duration())).append(" ms)");
        }
        if ("SUCCESS".equals(result)) {
            int stepCount = countSteps(test.steps());
            if (stepCount > 0) {
                sb.append(" — all ").append(stepCount).append(stepCount == 1 ? " step" : " steps").append(" passed");
            }
            sb.append('\n');
            return;
        }
        sb.append('\n');

        int[] rendered = {0};
        appendSteps(sb, test.steps(), 1, rendered);
        int total = countSteps(test.steps());
        if (total > MAX_STEPS_RENDERED) {
            sb.append("  … and ").append(total - MAX_STEPS_RENDERED).append(" more steps\n");
        }
    }

    private static void appendSteps(StringBuilder sb, List<RegressionTestStep> steps, int depth, int[] rendered) {
        if (steps == null) {
            return;
        }
        for (RegressionTestStep step : steps) {
            if (step == null) continue;
            if (rendered[0] >= MAX_STEPS_RENDERED) {
                return;
            }
            rendered[0]++;
            String indent = "  ".repeat(depth);
            sb.append(indent)
                    .append('[').append(resultOf(step.result())).append("] ")
                    .append(step.type() == null ? "STEP" : step.type())
                    .append(" — ")
                    .append(step.caption() == null ? "(no caption)" : step.caption());
            if (step.duration() != null) {
                sb.append(" (").append(Math.round(step.duration())).append(" ms)");
            }
            sb.append('\n');
            if (step.details() != null && !step.details().isBlank()) {
                sb.append(indent).append("  details: ").append(step.details()).append('\n');
            }
            appendSteps(sb, step.steps(), depth + 1, rendered);
        }
    }

    private static void appendGuidance(StringBuilder sb, Map<String, Integer> counts) {
        if (counts.getOrDefault("FAILURE", 0) > 0) {
            sb.append("\nA FAILURE means an assertion did not hold. Compare expected vs actual in the details, ")
                    .append("then either fix the model with the modeling tools or fix the test with " +
                            "editRegressionTest, ")
                    .append("and run this tool again to confirm.\n");
        }
        if (counts.getOrDefault("ERROR", 0) > 0) {
            sb.append("\nAn ERROR means the test could not be executed (e.g. it references elements that do not exist ")
                    .append("or has invalid syntax). Fix the test file with editRegressionTest (check it against ")
                    .append("getRegressionGrammar) or fix the model, then run again.\n");
        }
        if (counts.getOrDefault("PENDING", 0) > 0 || counts.getOrDefault("CANCELED", 0) > 0) {
            sb.append("\nSome tests did not reach a terminal result — the run may have been aborted ")
                    .append("(starting a new run cancels the previous one for this workspace). Run this tool again.\n");
        }
    }

    private static int countSteps(List<RegressionTestStep> steps) {
        if (steps == null) {
            return 0;
        }
        int count = 0;
        for (RegressionTestStep step : steps) {
            if (step == null) continue;
            count += 1 + countSteps(step.steps());
        }
        return count;
    }

    private static Map<String, Integer> countByResult(List<RegressionTestResult> tests) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (RegressionTestResult test : tests) {
            counts.merge(resultOf(test.result()), 1, Integer::sum);
        }
        return counts;
    }

    private static String summarize(Map<String, Integer> counts) {
        List<String> parts = new ArrayList<>();
        for (String result : RESULT_ORDER) {
            int count = counts.getOrDefault(result, 0);
            if (count > 0) {
                parts.add(count + " " + result);
            }
        }
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            if (!RESULT_ORDER.contains(entry.getKey())) {
                parts.add(entry.getValue() + " " + entry.getKey());
            }
        }
        return String.join(", ", parts);
    }

    private static String resultOf(String result) {
        return result == null ? "UNKNOWN" : result;
    }
}
