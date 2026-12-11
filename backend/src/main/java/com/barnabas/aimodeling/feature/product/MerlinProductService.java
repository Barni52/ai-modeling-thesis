package com.barnabas.aimodeling.feature.product;

import com.barnabas.aimodeling.model.product.ProductEntry;
import com.barnabas.aimodeling.model.product.ProductResponse;
import com.barnabas.aimodeling.platform.merlin.MerlinRestExecutor;
import com.barnabas.aimodeling.platform.merlin.config.MerlinProperties;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContext;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class MerlinProductService {

    private final RestClient defaultRestClient;
    private final MerlinProperties properties;
    private final MerlinRestExecutor restExecutor;

    public MerlinProductService(@Qualifier("defaultRestClient") RestClient defaultRestClient,
                                MerlinProperties properties,
                                MerlinRestExecutor restExecutor) {
        this.defaultRestClient = defaultRestClient;
        this.properties = properties;
        this.restExecutor = restExecutor;
    }

    private MerlinContext ctx() {
        return MerlinContextHolder.get();
    }

    public ProductResponse getAllProducts() {
        String allProductsUri = properties.getBaseUrl() + "/secure/workspace/" + ctx().getWorkspaceId()
                + "/allproducts";

        return restExecutor.execute(() -> {
            String token = ctx().getToken();
            return defaultRestClient.get()
                    .uri(allProductsUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header("clientkey", "MMODEL")
                    .header(HttpHeaders.COOKIE, "MERLIN_CLIENT_KEY=MMODEL; MERLIN_AUTH_TOKEN=" + token)
                    .retrieve()
                    .body(ProductResponse.class);
        });
    }

    public String getProductIdFromName(String productName) {
        ProductResponse response = this.getAllProducts();

        if (response != null && response.products() != null) {
            for (ProductEntry product : response.products()) {
                if (productName.equals(product.name())) {
                    return product.id();
                }
            }
        }

        throw new RuntimeException("Product not found: " + productName);
    }

    public String getProductNameFromId(String productId) {
        ProductResponse response = this.getAllProducts();

        if (response != null && response.products() != null) {
            for (ProductEntry product : response.products()) {
                if (productId.equals(product.id())) {
                    return product.name();
                }
            }
        }

        return productId;
    }
}
