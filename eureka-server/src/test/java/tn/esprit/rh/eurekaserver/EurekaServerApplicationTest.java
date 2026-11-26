package tn.esprit.rh.eurekaserver;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Starts the Eureka Server on a random port and checks the dashboard and the registry API.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EurekaServerApplicationTest {

	@Autowired
	private TestRestTemplate rest;

	@Test
	void dashboardIsServed() {
		ResponseEntity<String> response = rest.getForEntity("/", String.class);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).contains("Eureka");
	}

	@Test
	void registryApiAnswers() {
		ResponseEntity<String> response = rest.getForEntity("/eureka/apps", String.class);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).contains("applications");
	}
}
