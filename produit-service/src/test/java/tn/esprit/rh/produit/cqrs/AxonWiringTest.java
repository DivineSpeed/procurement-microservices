package tn.esprit.rh.produit.cqrs;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.axonframework.eventsourcing.eventstore.EmbeddedEventStore;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.axonframework.serialization.Serializer;
import org.axonframework.serialization.json.JacksonSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Axon really wired by Spring Boot with the REAL config file (config-repo/produit-service.yml), Phase 7:
 * the three serializers Axon builds are Jackson ones (not XStream, Axon's default), and without Axon Server (test
 * properties) the event store is Axon's embedded one on the test database. Only differences with production: H2,
 * the shared readiness setting, no Axon Server.
 */
@SpringBootTest(properties = {
		"spring.config.import=file:../config-repo/produit-service.yml",
		"spring.datasource.url=jdbc:h2:mem:axonwiring;DB_CLOSE_DELAY=-1",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
		"management.endpoint.health.probes.enabled=true"
})
class AxonWiringTest {

	@Autowired
	@Qualifier("serializer")
	private Serializer generalSerializer;

	@Autowired
	@Qualifier("eventSerializer")
	private Serializer eventSerializer;

	@Autowired
	@Qualifier("messageSerializer")
	private Serializer messageSerializer;

	@Autowired
	private EventStore eventStore;

	@Autowired
	private ApplicationContext context;

	@Autowired
	private RequestMappingHandlerAdapter mvc;

	@Test
	void everySerializerIsJackson() {
		assertInstanceOf(JacksonSerializer.class, generalSerializer);
		assertInstanceOf(JacksonSerializer.class, eventSerializer);
		assertInstanceOf(JacksonSerializer.class, messageSerializer);
	}

	@Test
	void withoutAxonServerTheEventStoreIsTheEmbeddedOne() {
		assertInstanceOf(EmbeddedEventStore.class, eventStore);
	}

	/**
	 * #61 (finding of #60): Axon's "defaultAxonObjectMapper" (a plain ObjectMapper) used to replace Boot's for the
	 * REST API. Now ONE mapper, built by Boot's builder (JacksonConfig), serves Spring MVC and Axon's serializer.
	 */
	@Test
	void theRestApiAndAxonShareBootsObjectMapper() {
		assertFalse(context.containsBean("defaultAxonObjectMapper"), "Axon's own plain mapper must not be created");
		ObjectMapper mvcMapper = mvc.getMessageConverters().stream()
				.filter(MappingJackson2HttpMessageConverter.class::isInstance)
				.map(c -> ((MappingJackson2HttpMessageConverter) c).getObjectMapper())
				.findFirst().orElseThrow();

		assertSame(mvcMapper, ((JacksonSerializer) eventSerializer).getObjectMapper());
		// Boot's settings (a plain ObjectMapper has both enabled)
		assertFalse(mvcMapper.isEnabled(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES));
		assertFalse(mvcMapper.isEnabled(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS));
	}
}
