package com.barnabas.aimodeling.feature.product;

import com.barnabas.aimodeling.feature.file.MerlinFileService;
import com.barnabas.aimodeling.feature.structuralrule.MerlinDefinitionService;
import com.barnabas.aimodeling.model.file.EntityType;
import com.barnabas.aimodeling.model.product.Element;
import com.barnabas.aimodeling.model.product.ProductEntry;
import com.barnabas.aimodeling.model.product.ProductResponse;
import com.barnabas.aimodeling.model.product.ProductStructure;
import com.barnabas.aimodeling.model.structuralrule.DefinitionInfo;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContext;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class InScopeElementResolver {

    private final MerlinProductStructureService productStructureService;
    private final MerlinProductService productService;
    private final MerlinDefinitionService definitionService;
    private final MerlinFileService fileService;

    public InScopeElementResolver(MerlinProductStructureService productStructureService,
                                  MerlinProductService productService,
                                  MerlinDefinitionService definitionService,
                                  MerlinFileService fileService) {
        this.productStructureService = productStructureService;
        this.productService = productService;
        this.definitionService = definitionService;
        this.fileService = fileService;
    }

    private MerlinContext ctx() {
        return MerlinContextHolder.get();
    }

    public InScopeElements resolve() {
        List<Element> current = currentElements();
        List<ProductEntry> products = allProducts();
        Map<String, ProductEntry> productById = new LinkedHashMap<>();
        for (ProductEntry product : products) {
            if (product.id() != null) {
                productById.putIfAbsent(product.id(), product);
            }
        }

        List<InScopeElements.RelatedElement> related = new ArrayList<>();

        String savedEditingId = ctx().getEditingId();
        EntityType savedEntityType = ctx().getEntityType();
        try {
            Deque<String> frontier = new ArrayDeque<>(relatedIds());
            Set<String> visited = new HashSet<>();
            while (!frontier.isEmpty()) {
                String id = frontier.poll();
                if (id == null || !visited.add(id)) {
                    continue;
                }
                ProductEntry product = productById.get(id);
                if (product == null || product.location() == null) {
                    continue;
                }
                try {
                    String editingId = fileService.openFile(toRuletreePath(product.location()));
                    try {
                        ProductStructure structure = productStructureService.getProductStructure();
                        if (structure != null && structure.elements() != null) {
                            for (Element element : structure.elements()) {
                                related.add(new InScopeElements.RelatedElement(id, element));
                            }
                        }
                        for (String next : relatedIds()) {
                            if (next != null && !visited.contains(next)) {
                                frontier.add(next);
                            }
                        }
                    } finally {
                        fileService.closeFile(editingId);
                    }
                } catch (RuntimeException ignored) {
                    // A relative we can't open/read is skipped; the rest of the scope stays usable.
                }
            }
        } finally {
            ctx().setEditingId(savedEditingId);
            ctx().setEntityType(savedEntityType);
        }

        return new InScopeElements(current, related, products);
    }

    private List<Element> currentElements() {
        try {
            ProductStructure structure = productStructureService.getProductStructure();
            if (structure != null && structure.elements() != null) {
                return structure.elements();
            }
        } catch (RuntimeException ignored) {
            // Fall through to empty — resolution then behaves as current-product-had-no-elements.
        }
        return List.of();
    }

    private List<ProductEntry> allProducts() {
        try {
            ProductResponse response = productService.getAllProducts();
            if (response != null && response.products() != null) {
                return response.products();
            }
        } catch (RuntimeException ignored) {
            // Fall through to empty.
        }
        return List.of();
    }

    private List<String> relatedIds() {
        try {
            DefinitionInfo definition = definitionService.getDefinition();
            List<String> ids = new ArrayList<>();
            definition.basedOn().forEach(entry -> ids.add(entry.basedOnId()));
            definition.consistsOf().forEach(entry -> ids.add(entry.consistsOfId()));
            definition.influences().forEach(entry -> ids.add(entry.influenceeId()));
            return ids;
        } catch (RuntimeException ignored) {
            return List.of();
        }
    }

    private static String toRuletreePath(String location) {
        if (location == null) {
            return null;
        }
        int slash = location.lastIndexOf('/');
        String fileName = slash >= 0 ? location.substring(slash + 1) : location;
        return fileName.contains(".") ? location : location + ".ruletree";
    }
}
