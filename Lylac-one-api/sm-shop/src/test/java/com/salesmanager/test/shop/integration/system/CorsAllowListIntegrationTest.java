package com.salesmanager.test.shop.integration.system;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.web.server.context.WebServerApplicationContext;

import com.salesmanager.shop.application.ShopApplication;

/**
 * Lylac-One: the API sends CORS headers only to origins in lylac.cors.allowed-origins, on public,
 * customer (/auth) and admin (/private) paths alike.
 *
 * <p>Uses java.net.http.HttpClient because HttpURLConnection silently drops the Origin header.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT,
		properties = "lylac.cors.allowed-origins=https://shop.example.in")
@org.springframework.test.context.ContextConfiguration(initializers = com.salesmanager.test.shop.common.OwnTestDatabase.Cors.class)
public class CorsAllowListIntegrationTest {

	private static final String ALLOWED = "https://shop.example.in";
	private static final String OTHER = "https://evil.example.com";
	private static final String ALLOW_ORIGIN = "Access-Control-Allow-Origin";

	// The app's legacy PropertyPlaceholderConfigurer can't resolve ${local.server.port}, so ask the context.
	@Autowired
	private WebServerApplicationContext context;

	private final HttpClient client = HttpClient.newHttpClient();

	private HttpResponse<Void> get(String path, String origin) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + context.getWebServer().getPort() + path))
				.header("Origin", origin)
				.GET()
				.build();
		return client.send(request, HttpResponse.BodyHandlers.discarding());
	}

	private static Optional<String> header(HttpResponse<?> response, String name) {
		return response.headers().firstValue(name);
	}

	@Test
	public void publicApiAnswersAllowedOriginOnly() throws Exception {
		HttpResponse<Void> allowed = get("/api/v1/products?store=DEFAULT", ALLOWED);
		assertEquals(Optional.of(ALLOWED), header(allowed, ALLOW_ORIGIN));
		assertEquals(Optional.of("true"), header(allowed, "Access-Control-Allow-Credentials"));

		HttpResponse<Void> other = get("/api/v1/products?store=DEFAULT", OTHER);
		assertTrue(header(other, ALLOW_ORIGIN).isEmpty());
		assertTrue(header(other, "Access-Control-Allow-Credentials").isEmpty());
	}

	@Test
	public void customerAndAdminPathsDoNotEchoOtherOrigins() throws Exception {
		assertTrue(header(get("/api/v1/auth/customer/profile?store=DEFAULT", OTHER), ALLOW_ORIGIN).isEmpty());
		assertTrue(header(get("/api/v1/private/products?store=DEFAULT", OTHER), ALLOW_ORIGIN).isEmpty());
		assertEquals(Optional.of(ALLOWED),
				header(get("/api/v1/private/products?store=DEFAULT", ALLOWED), ALLOW_ORIGIN));
	}
}
