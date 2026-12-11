package com.barnabas.aimodeling.feature.rule.grammar;

import com.barnabas.aimodeling.feature.product.InScopeElementResolver;
import com.barnabas.aimodeling.feature.product.InScopeElements;
import com.barnabas.aimodeling.model.product.Element;
import com.barnabas.aimodeling.model.product.ProductEntry;
import com.barnabas.aimodeling.model.rule.NodeKind;
import com.barnabas.aimodeling.model.rule.Rule;
import com.barnabas.aimodeling.model.rule.RuleElementRef;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class RuleExpressionParser {

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$"
    );

    private final InScopeElementResolver inScopeResolver;

    public RuleExpressionParser(InScopeElementResolver inScopeResolver) {
        this.inScopeResolver = inScopeResolver;
    }

    public Rule parse(String expression) {
        InScopeElements scope = inScopeResolver.resolve();
        return parseInternal(expression, (nameOrId, sigil) -> resolveRef(nameOrId, scope));
    }

    public RenderParseResult parseForRendering(String expression) {
        LenientRenderResolver lenient = new LenientRenderResolver();
        Rule rule = parseInternal(expression, lenient);
        return new RenderParseResult(rule, lenient.kindByName());
    }

    private Rule parseInternal(String expression, RefResolver resolver) {
        if (expression == null || expression.isBlank()) {
            throw new RuleExpressionException("Rule expression is empty");
        }

        LiteralExtractor.Result extracted = LiteralExtractor.extract(expression);
        String aliased = AliasRewriter.rewrite(extracted.rewritten());

        ThrowingErrorListener errors = new ThrowingErrorListener(expression);
        RuntimeLexer lexer = new RuntimeLexer(CharStreams.fromString(aliased));
        lexer.removeErrorListeners();
        lexer.addErrorListener(errors);
        RuntimeParser parser = new RuntimeParser(new CommonTokenStream(lexer));
        parser.removeErrorListeners();
        parser.addErrorListener(errors);

        RuntimeParser.ExpContext tree = parser.exp();

        RuleBuildContext ctx = new RuleBuildContext();
        RuleExpressionVisitor visitor = new RuleExpressionVisitor(
                ctx, extracted.literals(), resolver);
        visitor.visit(tree);
        return ctx.build();
    }

    private RuleElementRef resolveRef(String nameOrId, InScopeElements scope) {
        if (UUID_PATTERN.matcher(nameOrId).matches()) {
            Element element = scope.elementById(nameOrId);
            if (element != null) {
                return refFor(element);
            }
            ProductEntry product = scope.productById(nameOrId);
            if (product != null) {
                return new RuleElementRef(product.id(), NodeKind.PRODUCT, false, false);
            }
        }
        Element element = scope.elementByName(nameOrId);
        if (element != null) {
            return refFor(element);
        }
        ProductEntry product = scope.productByName(nameOrId);
        if (product != null) {
            return new RuleElementRef(product.id(), NodeKind.PRODUCT, false, false);
        }
        throw new RuntimeException("No product or element found with name: " + nameOrId);
    }

    private static RuleElementRef refFor(Element element) {
        String type = element.type();
        boolean isVariable = type != null && type.contains("Variable");
        boolean isNumericVariable = "ProductStructureIntVariable".equals(type)
                || "ProductStructureFloatVariable".equals(type)
                || "ProductStructureCurrencyVariable".equals(type);
        return new RuleElementRef(element.id(), NodeKind.FEATURE, isVariable, isNumericVariable);
    }

    private static final class LenientRenderResolver implements RefResolver {
        private final Map<String, String> kindByName = new LinkedHashMap<>();

        @Override
        public RuleElementRef resolve(String nameOrId, String sigil) {
            kindByName.put(nameOrId, kindForSigil(sigil));
            boolean isVariable = "$v".equals(sigil);
            NodeKind nodeKind = "$p".equals(sigil) || "$pdef".equals(sigil) ? NodeKind.PRODUCT : NodeKind.FEATURE;
            return new RuleElementRef(nameOrId, nodeKind, isVariable, false);
        }

        Map<String, String> kindByName() {
            return kindByName;
        }

        private static String kindForSigil(String sigil) {
            return switch (sigil) {
                case "$v" -> "VARIABLE";
                case "$c" -> "CHARACTERISTIC";
                case "$f" -> "FEATURE";
                case "$d" -> "FOLDER";
                case "$p", "$pdef" -> "PRODUCT";
                case "$m", "$mdef" -> "MODULE";
                default -> "CHARACTERISTIC";
            };
        }
    }
}
