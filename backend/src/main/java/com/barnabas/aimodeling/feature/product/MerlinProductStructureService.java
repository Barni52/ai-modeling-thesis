package com.barnabas.aimodeling.feature.product;

import com.barnabas.aimodeling.model.file.FileRestriction;
import com.barnabas.aimodeling.model.product.Cardinality;
import com.barnabas.aimodeling.model.product.Element;
import com.barnabas.aimodeling.model.product.NumberUnit;
import com.barnabas.aimodeling.model.product.ProductStructure;
import com.barnabas.aimodeling.model.product.VariableType;
import com.barnabas.aimodeling.platform.merlin.MerlinRestExecutor;
import com.barnabas.aimodeling.platform.merlin.config.MerlinProperties;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContext;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class MerlinProductStructureService {

    private final RestClient defaultRestClient;
    private final MerlinProperties properties;
    private final MerlinRestExecutor restExecutor;

    public MerlinProductStructureService(@Qualifier("defaultRestClient") RestClient defaultRestClient,
                                         MerlinProperties properties,
                                         MerlinRestExecutor restExecutor) {
        this.defaultRestClient = defaultRestClient;
        this.properties = properties;
        this.restExecutor = restExecutor;
    }

    private MerlinContext ctx() {
        return MerlinContextHolder.get();
    }

    public void addFeature(String featureName, Cardinality cardinality, String parentFolderName) {
        String parentId = null;
        if (parentFolderName != null && !parentFolderName.isBlank()) {
            parentId = resolveFolderId(fetchElements(), parentFolderName);
        }

        String addFeatureUri =
                properties.getBaseUrl() + "/secure/workspace/" + ctx().entityUrlSegment() + "/"
                        + ctx().getWorkspaceId() + "/" + ctx().getEditingId() +
                        "/productstructure";

        Element feature = new Element(UUID.randomUUID().toString(), featureName, parentId, null,
                "ProductStructureFeature", cardinality.name(), null);

        Map<String, Element> payload = Map.of(
                "element", feature
        );

        restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.post()
                    .uri(addFeatureUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toEntity(String.class);
        });
    }

    public void addAttribute(String attributeName, String parentName) {
        String parentId = this.getElementIdFromElementName(parentName);
        String addAttributeUri =
                properties.getBaseUrl() + "/secure/workspace/" + ctx().entityUrlSegment() + "/"
                        + ctx().getWorkspaceId() + "/" + ctx().getEditingId() +
                        "/productstructure";

        Element attribute = new Element(UUID.randomUUID().toString(), attributeName, parentId,
                new ArrayList<String>(),
                "ProductStructureCharacteristic", null, null);

        Map<String, Element> payload = Map.of(
                "element", attribute
        );

        //System.out.println(attribute);

        restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.post()
                    .uri(addAttributeUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toEntity(String.class);
        });
    }

    public void addVariable(String name, String parentName, VariableType type) {
        String apiType = type.apiType();

        ProductStructure structure = getProductStructure();
        Element parent = null;
        for (Element element : structure.elements()) {
            if (Objects.equals(element.name(), parentName)) {
                parent = element;
                break;
            }
        }
        if (parent == null) {
            throw new RuntimeException("Parent not found: " + parentName);
        }

        String uri = properties.getBaseUrl() + "/secure/workspace/" + ctx().entityUrlSegment() + "/"
                + ctx().getWorkspaceId() + "/" + ctx().getEditingId() +
                "/productstructure";

        if (!"ProductStructureFeature".equals(parent.type())) {
            throw new RuntimeException("Parent '" + parentName + "' must be a feature. Each variable needs its own " +
                    "dedicated feature (a feature can hold at most one variable and nothing else). Create a feature " +
                    "first with addFeature, then call addVariable with that feature as the parent.");
        }
        String variableParentId = parent.id();

        Map<String, Object> variable = new HashMap<>();
        variable.put("id", UUID.randomUUID().toString());
        variable.put("name", name);
        variable.put("parentId", variableParentId);
        variable.put("traits", List.of("ACCEPTS_USER_INPUT"));
        variable.put("type", apiType);
        switch (type) {
            case INTEGER -> variable.put("numberType", "NONE");
            case FLOAT -> {
                variable.put("numberType", "NONE");
                variable.put("precision", 2);
            }
            case CURRENCY -> variable.put("precision", 2);
            default -> {
            }
        }

        restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.post()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("element", variable))
                    .retrieve()
                    .toEntity(String.class);
        });
    }

    public void addFolder(String folderName, String parentFolderName) {
        String parentId = null;
        if (parentFolderName != null && !parentFolderName.isBlank()) {
            parentId = resolveFolderId(fetchElements(), parentFolderName);
        }

        Map<String, Object> folder = new HashMap<>();
        folder.put("id", UUID.randomUUID().toString());
        folder.put("name", folderName);
        folder.put("parentId", parentId);
        folder.put("traits", new ArrayList<String>());
        folder.put("type", "ProductStructureFolder");
        postElement(folder);
    }

    public void moveElement(String elementName, String destinationFolderName) {
        List<Map<String, Object>> elements = fetchElements();

        Map<String, Object> moved = null;
        for (Map<String, Object> element : elements) {
            if (Objects.equals(element.get("name"), elementName)) {
                moved = element;
                break;
            }
        }
        if (moved == null) {
            throw new RuntimeException("Element not found: " + elementName);
        }

        String movedType = (String) moved.get("type");
        if (!"ProductStructureFeature".equals(movedType) && !"ProductStructureFolder".equals(movedType)) {
            throw new RuntimeException("Only features and folders can be moved, but '" + elementName + "' is "
                    + movedType + ". Attributes stay under their feature and variables under their holder feature.");
        }

        String newParentId = null;
        if (destinationFolderName != null && !destinationFolderName.isBlank()) {
            newParentId = resolveFolderId(elements, destinationFolderName);

            Map<String, String> parentIdsById = new HashMap<>();
            for (Map<String, Object> element : elements) {
                parentIdsById.put((String) element.get("id"), (String) element.get("parentId"));
            }
            String movedId = (String) moved.get("id");
            String cursor = newParentId;
            int steps = 0;
            while (cursor != null && steps++ < elements.size()) {
                if (cursor.equals(movedId)) {
                    throw new RuntimeException("Cannot move " +
                            "'" + elementName + "' into '" + destinationFolderName + "' - that folder is inside '"
                            + elementName + "' itself.");
                }
                cursor = parentIdsById.get(cursor);
            }
        }

        Map<String, Object> updated = new HashMap<>(moved);
        updated.put("parentId", newParentId);
        putElement((String) updated.get("id"), updated);
    }

    private String resolveFolderId(List<Map<String, Object>> elements, String folderName) {
        for (Map<String, Object> element : elements) {
            if (Objects.equals(element.get("name"), folderName)) {
                if (!"ProductStructureFolder".equals(element.get("type"))) {
                    throw new RuntimeException("Element '" + folderName + "' is " + element.get("type")
                            + ", not a folder. The parent must be a folder created with ADD_FOLDER.");
                }
                return (String) element.get("id");
            }
        }
        throw new RuntimeException("Folder not found: " + folderName);
    }

    public void createQuantityVariable(String targetName, VariableType type) {
        if (type != VariableType.INTEGER && type != VariableType.FLOAT && type != VariableType.CURRENCY) {
            throw new RuntimeException("Quantity variables must be INTEGER, FLOAT, or CURRENCY, but got: " + type);
        }

        List<Map<String, Object>> elements = fetchElements();

        Map<String, Object> target = null;
        for (Map<String, Object> element : elements) {
            if (Objects.equals(element.get("name"), targetName)) {
                target = element;
                break;
            }
        }
        if (target == null) {
            throw new RuntimeException("Element not found: " + targetName);
        }

        String targetType = (String) target.get("type");
        boolean isFeature = "ProductStructureFeature".equals(targetType);
        boolean isAttribute = "ProductStructureCharacteristic".equals(targetType);
        if (!isFeature && !isAttribute) {
            throw new RuntimeException("A quantity variable can only be attached to a feature or an attribute, but '"
                    + targetName + "' is " + targetType + ".");
        }

        if (target.get("linkedQuantity") != null) {
            throw new RuntimeException("Element '" + targetName + "' already has a quantity variable (only one is " +
                    "allowed per element).");
        }

        String cardinalitySource;
        if (isFeature) {
            String cardinality = (String) target.get("cardinality");
            String targetId = (String) target.get("id");
            for (Map<String, Object> element : elements) {
                String childType = (String) element.get("type");
                if (Objects.equals(element.get("parentId"), targetId) && childType != null
                        && childType.contains("Variable")) {
                    throw new RuntimeException("Feature '" + targetName + "' already holds a variable; a feature " +
                            "that contains a variable cannot also carry a quantity variable.");
                }
            }
            cardinalitySource = cardinality;
        } else {
            String parentId = (String) target.get("parentId");
            Map<String, Object> parent = null;
            for (Map<String, Object> element : elements) {
                if (Objects.equals(element.get("id"), parentId)) {
                    parent = element;
                    break;
                }
            }
            if (parent == null) {
                throw new RuntimeException("Could not resolve the parent feature of attribute '" + targetName + "'.");
            }
            String parentCardinality = (String) parent.get("cardinality");
            if (!isMultiSelect(parentCardinality)) {
                throw new RuntimeException("Attribute '" + targetName + "' can only carry a quantity variable when " +
                        "its parent feature is multi-select.");
            }
            cardinalitySource = parentCardinality;
        }

        String variableName = "quantity_" + targetName;
        String holderName = variableName + "_holder";
        ensureNameIsFree(elements, variableName);
        ensureNameIsFree(elements, holderName);

        Cardinality holderCardinality = Cardinality.of(isMandatory(cardinalitySource), false);

        String holderId = UUID.randomUUID().toString();
        Map<String, Object> holder = new HashMap<>();
        holder.put("id", holderId);
        holder.put("name", holderName);
        holder.put("parentId", findQuantityHolderParentId(elements, target));
        holder.put("traits", List.of("INVISIBLE"));
        holder.put("type", "ProductStructureFeature");
        holder.put("cardinality", holderCardinality.name());
        postElement(holder);

        String variableId = UUID.randomUUID().toString();
        Map<String, Object> variable = new HashMap<>();
        variable.put("id", variableId);
        variable.put("name", variableName);
        variable.put("parentId", holderId);
        variable.put("traits", List.of("ACCEPTS_USER_INPUT", "INVISIBLE"));
        variable.put("type", type.apiType());
        switch (type) {
            case INTEGER -> variable.put("numberType", "NONE");
            case FLOAT -> {
                variable.put("numberType", "NONE");
                variable.put("precision", 2);
            }
            case CURRENCY -> variable.put("precision", 2);
            default -> {
            }
        }
        postElement(variable);

        Map<String, Object> linkedTarget = new HashMap<>(target);
        linkedTarget.put("linkedQuantity", holderId);
        putElement((String) target.get("id"), linkedTarget);
    }

    private static void ensureNameIsFree(List<Map<String, Object>> elements, String name) {
        if (findElementByName(elements, name) != null) {
            throw new RuntimeException("An element named '" + name + "' already exists, but ADD_QUANTITY_VARIABLE " +
                    "needs that name for the quantity it creates. Rename or delete the existing element first.");
        }
    }

    private static String findQuantityHolderParentId(List<Map<String, Object>> elements,
                                                     Map<String, Object> target) {
        String ancestorId = (String) target.get("parentId");
        while (ancestorId != null) {
            Map<String, Object> ancestor = findElementById(elements, ancestorId);
            if (ancestor == null) {
                return null;
            }
            if ("ProductStructureFolder".equals(ancestor.get("type"))) {
                return ancestorId;
            }
            ancestorId = (String) ancestor.get("parentId");
        }
        return null;
    }

    public void saveProduct() {
        String saveUri =
                properties.getBaseUrl() + "/secure/workspace/editing/" + ctx().getWorkspaceId() + "/"
                        + ctx().getEditingId() + "/save";

        restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.put()
                    .uri(saveUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .toEntity(String.class);
        });
    }

    public ProductStructure getProductStructure() {
        String uri = properties.getBaseUrl() + "/secure/workspace/" + ctx().entityUrlSegment() + "/"
                + ctx().getWorkspaceId() + "/" + ctx().getEditingId() +
                "/productstructure";

        return restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.get()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .retrieve()
                    .body(ProductStructure.class);
        });
    }

    public String getElementIdFromElementName(String elementName) {
        ProductStructure productStructure = this.getProductStructure();

        for (Element element : productStructure.elements()) {
            if (Objects.equals(element.name(), elementName)) {
                return element.id();
            }
        }
        System.out.println("No element found with name: " + elementName);
        return null;
    }

    public void setNumberConstraints(String name, Double min, Double max, Double defaultValue) {
        Map<String, Object> element = fetchElementByName(name);
        if (element == null) {
            throw new RuntimeException("Variable not found: " + name);
        }
        if (min != null) element.put("minValue", min);
        if (max != null) element.put("maxValue", max);
        if (defaultValue != null) element.put("defaultValue", defaultValue);
        putElement((String) element.get("id"), element);
    }

    public void setNumberUnit(String name, NumberUnit unit, String customUnit) {
        Map<String, Object> element = fetchElementByName(name);
        if (element == null) {
            throw new RuntimeException("Variable not found: " + name);
        }
        if ("ProductStructureCurrencyVariable".equals(element.get("type"))) {
            throw new RuntimeException("Variable '" + name + "' is CURRENCY - currency variables don't have a " +
                    "numberType (the unit is the currency symbol, configured elsewhere in M.Sales). setNumberUnit " +
                    "applies only to INTEGER and FLOAT variables.");
        }
        element.put("numberType", unit.apiValue());
        if (unit == NumberUnit.USER_DEFINED) {
            element.put("numberTypeOverride", customUnit);
        }
        putElement((String) element.get("id"), element);
    }

    public void setNumberPrecision(String name, int precision) {
        Map<String, Object> element = fetchElementByName(name);
        if (element == null) {
            throw new RuntimeException("Variable not found: " + name);
        }
        String type = (String) element.get("type");
        if ("ProductStructureIntVariable".equals(type)) {
            throw new RuntimeException("Variable '" + name + "' is INTEGER - integers have no decimal places. " +
                    "setNumberPrecision applies only to FLOAT and CURRENCY variables.");
        }
        element.put("precision", precision);
        putElement((String) element.get("id"), element);
    }

    public void setTextConstraints(
            String name,
            Integer minLength,
            Integer maxLength,
            String pattern,
            String defaultValue) {
        Map<String, Object> element = fetchElementByName(name);
        if (element == null) {
            throw new RuntimeException("Variable not found: " + name);
        }
        if (minLength != null) element.put("textMinLength", minLength);
        if (maxLength != null) element.put("textMaxLength", maxLength);
        if (pattern != null) element.put("inputPattern", pattern);
        if (defaultValue != null) element.put("defaultValue", defaultValue);
        putElement((String) element.get("id"), element);
    }

    public void setFileConstraints(String name, boolean allowMultiple, FileRestriction restriction) {
        Map<String, Object> element = fetchElementByName(name);
        if (element == null) {
            throw new RuntimeException("Variable not found: " + name);
        }
        element.put("allowMultipleFiles", allowMultiple);
        element.put("fileTypeRestriction", restriction.name());
        putElement((String) element.get("id"), element);
    }

    public void setVariableComputed(String name, boolean computed) {
        Map<String, Object> element = fetchElementByName(name);
        if (element == null) {
            throw new RuntimeException("Variable not found: " + name);
        }

        @SuppressWarnings("unchecked")
        List<String> existingTraits = (List<String>) element.get("traits");
        List<String> traits = new ArrayList<>(existingTraits == null ? List.of() : existingTraits);
        if (computed) {
            traits.remove("ACCEPTS_USER_INPUT");
        } else {
            if (!traits.contains("ACCEPTS_USER_INPUT")) {
                traits.add("ACCEPTS_USER_INPUT");
            }
        }
        element.put("traits", traits);

        putElement((String) element.get("id"), element);
    }

    public List<Map<String, Object>> getRawElements() {
        return fetchElements();
    }

    public void updateElementRaw(Map<String, Object> element) {
        Object id = element.get("id");
        if (id == null) {
            throw new RuntimeException("Cannot update an element without an id");
        }
        putElement(id.toString(), element);
    }

    public void createElementRaw(Map<String, Object> element) {
        postElement(element);
    }

    public void deleteElementById(String elementId) {
        deleteElement(elementId);
    }

    private List<Map<String, Object>> fetchElements() {
        String uri = properties.getBaseUrl() + "/secure/workspace/" + ctx().entityUrlSegment() + "/"
                + ctx().getWorkspaceId() + "/" + ctx().getEditingId() +
                "/productstructure";

        Map<String, Object> structure = restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.get()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {});
        });

        if (structure == null) {
            return List.of();
        }

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> elements = (List<Map<String, Object>>) structure.get("elements");
        return elements == null ? List.of() : elements;
    }

    private Map<String, Object> fetchElementByName(String name) {
        for (Map<String, Object> element : fetchElements()) {
            if (Objects.equals(element.get("name"), name)) {
                return new HashMap<>(element);
            }
        }
        return null;
    }

    private void putElement(String elementId, Map<String, Object> element) {
        String uri = properties.getBaseUrl() + "/secure/workspace/" + ctx().entityUrlSegment() + "/"
                + ctx().getWorkspaceId() + "/" + ctx().getEditingId() +
                "/productstructure/" + elementId;

        restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.put()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("element", element))
                    .retrieve()
                    .toEntity(String.class);
        });
    }

    public void deleteElementByName(String elementName) {
        List<Map<String, Object>> elements = fetchElements();
        Map<String, Object> element = findElementByName(elements, elementName);
        if (element == null) {
            throw new RuntimeException("Element not found: " + elementName);
        }
        String elementId = (String) element.get("id");

        String holderId = findQuantityHolderIdOf(elements, element);
        if (holderId != null) {
            Map<String, Object> countable = findCountableLinkedTo(elements, holderId);
            unlinkQuantity(countable);
            deleteElement(holderId);
            return;
        }

        List<String> linkedHolderIds = collectLinkedHolderIds(elements, element);
        deleteElement(elementId);
        for (String linkedHolderId : linkedHolderIds) {
            deleteElement(linkedHolderId);
        }
    }

    private static String findQuantityHolderIdOf(List<Map<String, Object>> elements, Map<String, Object> element) {
        String elementId = (String) element.get("id");
        if (findCountableLinkedTo(elements, elementId) != null) {
            return elementId;
        }
        String parentId = (String) element.get("parentId");
        if (isVariable(element) && parentId != null && findCountableLinkedTo(elements, parentId) != null) {
            return parentId;
        }
        return null;
    }

    private static Map<String, Object> findCountableLinkedTo(List<Map<String, Object>> elements, String holderId) {
        for (Map<String, Object> element : elements) {
            if (Objects.equals(element.get("linkedQuantity"), holderId)) {
                return element;
            }
        }
        return null;
    }

    private static List<String> collectLinkedHolderIds(List<Map<String, Object>> elements,
                                                       Map<String, Object> element) {
        List<String> holderIds = new ArrayList<>();
        addExistingHolderId(elements, element, holderIds);
        if ("ProductStructureFeature".equals(element.get("type"))) {
            for (Map<String, Object> child : elements) {
                if (Objects.equals(child.get("parentId"), element.get("id"))) {
                    addExistingHolderId(elements, child, holderIds);
                }
            }
        }
        return holderIds;
    }

    private static void addExistingHolderId(List<Map<String, Object>> elements, Map<String, Object> countable,
                                            List<String> holderIds) {
        String holderId = (String) countable.get("linkedQuantity");
        if (holderId != null && findElementById(elements, holderId) != null) {
            holderIds.add(holderId);
        }
    }

    private void unlinkQuantity(Map<String, Object> countable) {
        Map<String, Object> unlinked = new HashMap<>(countable);
        unlinked.remove("linkedQuantity");
        putElement((String) countable.get("id"), unlinked);
    }

    private static boolean isVariable(Map<String, Object> element) {
        String type = (String) element.get("type");
        return type != null && type.endsWith("Variable");
    }

    private static Map<String, Object> findElementByName(List<Map<String, Object>> elements, String name) {
        for (Map<String, Object> element : elements) {
            if (Objects.equals(element.get("name"), name)) {
                return element;
            }
        }
        return null;
    }

    private static Map<String, Object> findElementById(List<Map<String, Object>> elements, String id) {
        for (Map<String, Object> element : elements) {
            if (Objects.equals(element.get("id"), id)) {
                return element;
            }
        }
        return null;
    }

    private void deleteElement(String elementId) {
        String uri = properties.getBaseUrl() + "/secure/workspace/" + ctx().entityUrlSegment() + "/"
                + ctx().getWorkspaceId() + "/" + ctx().getEditingId() +
                "/productstructure/" + elementId;

        restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.delete()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .retrieve()
                    .toEntity(String.class);
        });
    }

    private void postElement(Map<String, Object> element) {
        String uri = properties.getBaseUrl() + "/secure/workspace/" + ctx().entityUrlSegment() + "/"
                + ctx().getWorkspaceId() + "/" + ctx().getEditingId() +
                "/productstructure";

        restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.post()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("element", element))
                    .retrieve()
                    .toEntity(String.class);
        });
    }

    private static boolean isMultiSelect(String cardinality) {
        return "ZERO_STAR".equals(cardinality) || "ONE_STAR".equals(cardinality);
    }

    private static boolean isMandatory(String cardinality) {
        return "ONE_ONE".equals(cardinality) || "ONE_STAR".equals(cardinality);
    }
}
