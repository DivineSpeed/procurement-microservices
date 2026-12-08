package tn.esprit.rh.produit.cqrs;

import org.axonframework.eventsourcing.eventstore.EmbeddedEventStore;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.axonframework.serialization.Serializer;
import org.axonframework.serialization.json.JacksonSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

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
}
