package tn.esprit.rh.produit.util;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * #45 on a real HTTP port (random, like a 2nd instance on another port): the filter is registered and names the
 * port Tomcat really bound, on business answers and on errors alike.
 * Real config file imported (config-repo/produit-service.yml); H2 instead of MySQL.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"spring.config.import=file:../config-repo/produit-service.yml",
		"spring.datasource.url=jdbc:h2:mem:instanceid;DB_CLOSE_DELAY=-1",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
		"management.endpoint.health.probes.enabled=true"
})
class InstanceIdHeaderIntegrationTest {

	@LocalServerPort
	private int port;

	@Autowired
	private TestRestTemplate http;

	@Test
	void everyAnswerNamesTheInstanceThatProducedIt() {
		ResponseEntity<String> ok = http.getForEntity("/produit/retrieve-all-produits", String.class);
		assertEquals(HttpStatus.OK, ok.getStatusCode());
		assertEquals("produit-service:" + port, ok.getHeaders().getFirst(InstanceIdHeaderFilter.HEADER));

		ResponseEntity<String> notFound = http.getForEntity("/produit/retrieve-produit/999", String.class);
		assertEquals(HttpStatus.NOT_FOUND, notFound.getStatusCode());
		assertEquals("produit-service:" + port, notFound.getHeaders().getFirst(InstanceIdHeaderFilter.HEADER));
	}
}
