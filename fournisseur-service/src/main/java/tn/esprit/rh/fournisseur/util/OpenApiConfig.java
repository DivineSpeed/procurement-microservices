package tn.esprit.rh.fournisseur.util;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 3 documentation (springdoc), replacing the Springfox Docket.
 * Swagger UI: http://localhost:8092/swagger-ui/index.html, JSON spec: /v3/api-docs.
 * Only the controllers package is scanned (springdoc.packages-to-scan in application.properties).
 */
@Configuration
public class OpenApiConfig {

	public static final String AUTHORIZATION_HEADER = "Authorization";
	private static final String SCHEME_NAME = "Bearer";

	@Bean
	public OpenAPI achatOpenApi() {
		return new OpenAPI()
				.info(new Info()
						.title("fournisseur-service")
						.description("Fournisseurs, details et secteurs d'activite (microservice achat)")
						.version("1.0.0"))
				// Same "Bearer" API key in the Authorization header as the old Springfox config
				.components(new Components().addSecuritySchemes(SCHEME_NAME, new SecurityScheme()
						.type(SecurityScheme.Type.APIKEY)
						.in(SecurityScheme.In.HEADER)
						.name(AUTHORIZATION_HEADER)))
				.addSecurityItem(new SecurityRequirement().addList(SCHEME_NAME));
	}
}
