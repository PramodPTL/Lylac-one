package com.salesmanager.test.shop.integration.search;

import static org.hamcrest.core.Is.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.HttpStatus.OK;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.ResponseEntity;

import com.salesmanager.core.business.constants.Constants;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.ReadableSearchProductList;
import com.salesmanager.shop.model.catalog.SearchProductRequest;
import com.salesmanager.shop.model.catalog.product.product.PersistableProduct;
import com.salesmanager.shop.model.entity.ValueList;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * POST /api/v1/search and /search/autocomplete on the database search.
 * Re-enabled after OpenSearch was removed (it needed a running Elasticsearch before).
 * Store isolation of the search itself is covered by ProductSearchCrossStoreTest (sm-core).
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class SearchApiIntegrationTest extends ServicesTestSupport {

    @Autowired
    private TestRestTemplate testRestTemplate;

    /**
     * Add a product, then search for it. The response has the shape the storefront
     * reads: {products: [ReadableProduct], count}.
     */
    @Test
    public void searchItem() throws Exception {

        PersistableProduct product = super.product("SEARCHAPIPRODUCT");
        product.setSku("SEARCHAPIPRODUCT");
        // Public search lists published products only (release 0); this product is published.
        // (The v1 product API takes "published" from the visible field.)
        product.setVisible(true);

        final HttpEntity<PersistableProduct> entity = new HttpEntity<>(product, getHeader());
        final ResponseEntity<PersistableProduct> response = testRestTemplate.postForEntity(
                "/api/v1/private/product?store=" + Constants.DEFAULT_STORE, entity, PersistableProduct.class);
        assertThat(response.getStatusCode(), is(CREATED));

        SearchProductRequest searchRequest = new SearchProductRequest();
        searchRequest.setQuery("searchapiproduct");
        final HttpEntity<SearchProductRequest> searchEntity = new HttpEntity<>(searchRequest, getHeader());

        final ResponseEntity<ReadableSearchProductList> searchResponse = testRestTemplate.postForEntity(
                "/api/v1/search?store=" + Constants.DEFAULT_STORE, searchEntity, ReadableSearchProductList.class);
        assertThat(searchResponse.getStatusCode(), is(OK));
        ReadableSearchProductList body = searchResponse.getBody();
        assertNotNull(body);
        assertEquals(1L, body.getCount());
        assertEquals(1, body.getProducts().size());
        assertEquals("SEARCHAPIPRODUCT", body.getProducts().get(0).getSku());
        assertEquals("SEARCHAPIPRODUCT", body.getProducts().get(0).getDescription().getName());

        // no match
        searchRequest.setQuery("nothing-matches-this");
        final ResponseEntity<ReadableSearchProductList> empty = testRestTemplate.postForEntity(
                "/api/v1/search?store=" + Constants.DEFAULT_STORE, new HttpEntity<>(searchRequest, getHeader()),
                ReadableSearchProductList.class);
        assertThat(empty.getStatusCode(), is(OK));
        assertEquals(0L, empty.getBody().getCount());
        assertTrue(empty.getBody().getProducts().isEmpty());

        // auto-complete keeps {values: [...]}
        searchRequest.setQuery("searchapi");
        final ResponseEntity<ValueList> keywords = testRestTemplate.postForEntity(
                "/api/v1/search/autocomplete?store=" + Constants.DEFAULT_STORE,
                new HttpEntity<>(searchRequest, getHeader()), ValueList.class);
        assertThat(keywords.getStatusCode(), is(OK));
        assertTrue(keywords.getBody().getValues().contains("SEARCHAPIPRODUCT"));
    }

    /** An unpublished product is never found by the public search or auto-complete (release 0). */
    @Test
    public void searchLeavesOutUnpublishedProducts() throws Exception {
        PersistableProduct product = super.product("SEARCHHIDDENPRODUCT");
        product.setSku("SEARCHHIDDENPRODUCT");
        // The v1 product API takes "published" from the visible field.
        product.setVisible(false);
        final ResponseEntity<PersistableProduct> created = testRestTemplate.postForEntity(
                "/api/v1/private/product?store=" + Constants.DEFAULT_STORE, new HttpEntity<>(product, getHeader()),
                PersistableProduct.class);
        assertThat(created.getStatusCode(), is(CREATED));

        SearchProductRequest searchRequest = new SearchProductRequest();
        searchRequest.setQuery("searchhiddenproduct");
        final ResponseEntity<ReadableSearchProductList> found = testRestTemplate.postForEntity(
                "/api/v1/search?store=" + Constants.DEFAULT_STORE, new HttpEntity<>(searchRequest),
                ReadableSearchProductList.class);
        assertThat(found.getStatusCode(), is(OK));
        assertEquals(0L, found.getBody().getCount());
        assertTrue(found.getBody().getProducts().isEmpty());

        searchRequest.setQuery("searchhidden");
        final ResponseEntity<ValueList> keywords = testRestTemplate.postForEntity(
                "/api/v1/search/autocomplete?store=" + Constants.DEFAULT_STORE, new HttpEntity<>(searchRequest),
                ValueList.class);
        assertThat(keywords.getStatusCode(), is(OK));
        assertTrue(keywords.getBody().getValues() == null || keywords.getBody().getValues().isEmpty());
    }

}
