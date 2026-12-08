package tn.esprit.rh.produit.cqrs;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

/**
 * ONE ObjectMapper for the REST API and for Axon's Jackson serializer, built exactly like Spring Boot builds its own
 * (Jackson2ObjectMapperBuilder: Boot's settings, modules and spring.jackson.* properties).
 * Why (found in #61, checked with javap): with axon.serializer.* = jackson, Axon's ObjectMapperAutoConfiguration
 * defines "defaultAxonObjectMapper" (a plain new ObjectMapper().findAndRegisterModules()). Auto-configurations are
 * sorted by name and Boot's JacksonAutoConfiguration has no order: Axon's runs first, and Boot's
 * jacksonObjectMapper (@ConditionalOnMissingBean) was skipped, so since #60 Spring MVC used Axon's plain mapper
 * (unknown JSON fields -> 400, java.util.Date written as a number). A user-defined bean is registered before every
 * auto-configuration: both conditional beans step aside, and Axon's serializer takes this one (it uses
 * "defaultAxonObjectMapper" if present, else the first ObjectMapper bean).
 */
@Configuration
public class JacksonConfig {

	@Bean
	@Primary
	public ObjectMapper objectMapper(Jackson2ObjectMapperBuilder builder) {
		return builder.createXmlMapper(false).build();
	}
}
