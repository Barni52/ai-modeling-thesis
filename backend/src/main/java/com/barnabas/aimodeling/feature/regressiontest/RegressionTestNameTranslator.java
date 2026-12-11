package com.barnabas.aimodeling.feature.regressiontest;

import com.barnabas.aimodeling.feature.file.MerlinFileService;
import com.barnabas.aimodeling.feature.product.MerlinProductService;
import com.barnabas.aimodeling.feature.product.MerlinProductStructureService;
import com.barnabas.aimodeling.model.product.Element;
import com.barnabas.aimodeling.model.product.ProductEntry;
import com.barnabas.aimodeling.model.product.ProductResponse;
import com.barnabas.aimodeling.model.product.ProductStructure;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class RegressionTestNameTranslator {

    private static final Pattern DEFINE_LINE =
            Pattern.compile("^(\\s*define\\s+)(\\S+)(\\s*=\\s*)(.+?)(\\s*;?\\s*)$");
    private static final Pattern UUID_PATTERN =
            Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    private final MerlinProductService productService;
    private final MerlinProductStructureService productStructureService;
    private final MerlinFileService fileService;

    public RegressionTestNameTranslator(MerlinProductService productService,
                                        MerlinProductStructureService productStructureService,
                                        MerlinFileService fileService) {
        this.productService = productService;
        this.productStructureService = productStructureService;
        this.fileService = fileService;
    }

    public String namesToIds(String content) {
        return translate(content, true);
    }

    public String idsToNames(String content) {
        return translate(content, false);
    }

    private String translate(String content, boolean namesToIds) {
        if (content == null || content.isEmpty()) {
            return content;
        }

        String[] lines = content.split("\n", -1);
        if (!containsDefine(lines)) {
            return content;
        }

        ProductResponse products = productService.getAllProducts();
        Map<String, ProductEntry> productByName = new LinkedHashMap<>();
        Map<String, ProductEntry> productByFileName = new LinkedHashMap<>();
        Map<String, ProductEntry> productById = new LinkedHashMap<>();
        if (products != null && products.products() != null) {
            for (ProductEntry product : products.products()) {
                if (product.name() != null) productByName.putIfAbsent(product.name(), product);
                if (product.location() != null) productByFileName.putIfAbsent(
                        stripExtension(fileName(product.location())), product);
                if (product.id() != null) productById.putIfAbsent(product.id(), product);
            }
        }

        List<ProductEntry> inScope = new ArrayList<>();
        Map<String, Map<String, String>> elementMapCache = new LinkedHashMap<>();

        StringBuilder out = new StringBuilder(content.length() + 64);
        for (int i = 0; i < lines.length; i++) {
            String carriage = "";
            String line = lines[i];
            if (line.endsWith("\r")) {
                carriage = "\r";
                line = line.substring(0, line.length() - 1);
            }

            Matcher matcher = DEFINE_LINE.matcher(line);
            if (matcher.matches()) {
                String value = stripQuotes(matcher.group(4));
                String replacement = namesToIds
                        ? resolveNameToId(value, productByName, productByFileName, inScope, elementMapCache)
                        : resolveIdToName(value, productById, inScope, elementMapCache);
                out.append(matcher.group(1)).append(matcher.group(2)).append(matcher.group(3))
                        .append(replacement).append(matcher.group(5));
            } else {
                out.append(line);
            }
            out.append(carriage);
            if (i < lines.length - 1) {
                out.append("\n");
            }
        }
        return out.toString();
    }

    private static boolean containsDefine(String[] lines) {
        for (String line : lines) {
            String stripped = line.endsWith("\r") ? line.substring(0, line.length() - 1) : line;
            if (DEFINE_LINE.matcher(stripped).matches()) {
                return true;
            }
        }
        return false;
    }

    private String resolveNameToId(String name,
                                   Map<String, ProductEntry> productByName,
                                   Map<String, ProductEntry> productByFileName,
                                   List<ProductEntry> inScope,
                                   Map<String, Map<String, String>> elementMapCache) {
        if (UUID_PATTERN.matcher(name).matches()) {
            return name;
        }

        ProductEntry product = productByName.get(name);
        if (product == null) {
            product = productByFileName.get(name);
        }
        if (product != null) {
            if (!inScope.contains(product)) {
                inScope.add(product);
            }
            return product.id();
        }

        for (ProductEntry scoped : inScope) {
            String id = elementMap(scoped, true, elementMapCache).get(name);
            if (id != null) {
                return id;
            }
        }

        throw new RuntimeException(
                "Regression test 'define' refers to '" + name + "', which is not a product/module name nor an "
                        + "element of " + describeScope(inScope) + ". Define the product before its elements, and use "
                        + "the exact names returned by getProductStructure.");
    }

    private String resolveIdToName(String id,
                                   Map<String, ProductEntry> productById,
                                   List<ProductEntry> inScope,
                                   Map<String, Map<String, String>> elementMapCache) {
        if (!UUID_PATTERN.matcher(id).matches()) {
            return id;
        }

        ProductEntry product = productById.get(id);
        if (product != null) {
            if (!inScope.contains(product)) {
                inScope.add(product);
            }
            return product.name();
        }

        for (ProductEntry scoped : inScope) {
            String name = elementMap(scoped, false, elementMapCache).get(id);
            if (name != null) {
                return name;
            }
        }

        return id;
    }

    private Map<String, String> elementMap(ProductEntry product, boolean nameToId,
                                           Map<String, Map<String, String>> cache) {
        return cache.computeIfAbsent(product.id(), key -> {
            Map<String, String> map = new LinkedHashMap<>();
            for (Element element : structureOf(product)) {
                if (element.name() == null || element.id() == null) {
                    continue;
                }
                if (nameToId) {
                    map.putIfAbsent(element.name(), element.id());
                } else {
                    map.putIfAbsent(element.id(), element.name());
                }
            }
            return map;
        });
    }

    private List<Element> structureOf(ProductEntry product) {
        String editingId = fileService.openFile(toRuletreePath(product.location()));
        try {
            ProductStructure structure = productStructureService.getProductStructure();
            if (structure == null || structure.elements() == null) {
                return List.of();
            }
            return structure.elements();
        } finally {
            fileService.closeFile(editingId);
        }
    }

    private static String describeScope(List<ProductEntry> inScope) {
        if (inScope.isEmpty()) {
            return "any product (no product has been defined yet)";
        }
        List<String> names = new ArrayList<>();
        for (ProductEntry product : inScope) {
            names.add(product.name());
        }
        return "the defined product(s) " + String.join(", ", names);
    }

    private static String toRuletreePath(String location) {
        if (location == null) {
            return null;
        }
        return fileName(location).contains(".") ? location : location + ".ruletree";
    }

    private static String fileName(String path) {
        if (path == null) {
            return "";
        }
        int slash = path.lastIndexOf('/');
        return slash >= 0 ? path.substring(slash + 1) : path;
    }

    private static String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private static String stripQuotes(String value) {
        String trimmed = value.trim();
        if (trimmed.length() >= 2) {
            char first = trimmed.charAt(0);
            char last = trimmed.charAt(trimmed.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                return trimmed.substring(1, trimmed.length() - 1);
            }
        }
        return trimmed;
    }
}
