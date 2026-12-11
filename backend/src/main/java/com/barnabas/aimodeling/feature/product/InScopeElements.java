package com.barnabas.aimodeling.feature.product;

import com.barnabas.aimodeling.model.product.Element;
import com.barnabas.aimodeling.model.product.ProductEntry;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class InScopeElements {

    private final List<Element> currentElements;
    private final List<RelatedElement> relatedElements;
    private final List<ProductEntry> products;

    public InScopeElements(List<Element> currentElements,
                           List<RelatedElement> relatedElements,
                           List<ProductEntry> products) {
        this.currentElements = currentElements == null ? List.of() : currentElements;
        this.relatedElements = relatedElements == null ? List.of() : relatedElements;
        this.products = products == null ? List.of() : products;
    }

    public List<RelatedElement> relatedElements() {
        return relatedElements;
    }

    public List<ProductEntry> products() {
        return products;
    }

    public Element elementByName(String name) {
        for (Element element : currentElements) {
            if (Objects.equals(element.name(), name)) {
                return element;
            }
        }
        Element match = null;
        for (RelatedElement related : relatedElements) {
            Element element = related.element();
            if (Objects.equals(element.name(), name)) {
                if (match != null && !Objects.equals(match.id(), element.id())) {
                    throw new RuntimeException("Element name '" + name + "' is ambiguous across the "
                            + "related products/modules (" + describeSources(name) + "); it maps to more than "
                            + "one element. Reference it from the product that owns it, or use a name that is "
                            + "unique across the linked files.");
                }
                match = element;
            }
        }
        return match;
    }

    public Element elementById(String id) {
        for (Element element : currentElements) {
            if (Objects.equals(element.id(), id)) {
                return element;
            }
        }
        for (RelatedElement related : relatedElements) {
            if (Objects.equals(related.element().id(), id)) {
                return related.element();
            }
        }
        return null;
    }

    public ProductEntry productByName(String name) {
        for (ProductEntry product : products) {
            if (Objects.equals(product.name(), name)) {
                return product;
            }
        }
        return null;
    }

    public ProductEntry productById(String id) {
        for (ProductEntry product : products) {
            if (Objects.equals(product.id(), id)) {
                return product;
            }
        }
        return null;
    }

    private String describeSources(String name) {
        Set<String> sources = new LinkedHashSet<>();
        for (RelatedElement related : relatedElements) {
            if (Objects.equals(related.element().name(), name)) {
                ProductEntry product = productById(related.productId());
                sources.add(product != null && product.name() != null ? product.name() : related.productId());
            }
        }
        return String.join(", ", new ArrayList<>(sources));
    }

    public record RelatedElement(String productId, Element element) {
    }
}
