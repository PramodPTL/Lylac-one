package com.salesmanager.shop.application.config;

import static org.springframework.http.HttpHeaders.AUTHORIZATION;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * API documentation with springdoc-openapi (replaces springfox, stack modernization Q9).
 *
 * UI: http://localhost:8080/swagger-ui.html (redirects to /swagger-ui/index.html).
 * Spec: http://localhost:8080/v3/api-docs/shopizer (springfox served /v2/api-docs). The group
 * name stays "shopizer" so that URL keeps working (rebranding plan, item A7).
 *
 * Same content as the springfox Docket: controllers of the v1 and v2 api packages,
 * a "JWT" api key in the Authorization header applied to every operation, and the
 * global 500 / 403 / 401 responses on GET operations.
 */
@Configuration
public class DocumentationConfiguration {

	private static final String JWT = "JWT";

	@Bean
	public OpenAPI api() {
		return new OpenAPI()
				.info(new Info().title("Lylac-One API")
						.description("Lylac-One pharmacy platform REST API (built on Shopizer)."))
				.components(new Components().addSecuritySchemes(JWT,
						new SecurityScheme().type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.HEADER).name(AUTHORIZATION)))
				.addSecurityItem(new SecurityRequirement().addList(JWT));
	}

	@Bean
	public GroupedOpenApi shopizerApi() {
		return GroupedOpenApi.builder()
				.group("shopizer")
				.packagesToScan("com.salesmanager.shop.store.api.v1", "com.salesmanager.shop.store.api.v2")
				.addOpenApiCustomizer(globalGetResponses())
				.build();
	}

	private static OpenApiCustomizer globalGetResponses() {
		return openApi -> {
			if (openApi.getPaths() == null) {
				return;
			}
			openApi.getPaths().values().forEach(pathItem -> {
				Operation get = pathItem.getGet();
				if (get == null) {
					return;
				}
				ApiResponses responses = get.getResponses();
				if (responses == null) {
					responses = new ApiResponses();
					get.setResponses(responses);
				}
				responses.putIfAbsent("500", new ApiResponse().description("500 message")
						.content(new Content().addMediaType("application/json",
								new MediaType().schema(new Schema<>().$ref("Error")))));
				responses.putIfAbsent("403", new ApiResponse().description("Forbidden"));
				responses.putIfAbsent("401", new ApiResponse().description("Unauthorized"));
			});
		};
	}

}
