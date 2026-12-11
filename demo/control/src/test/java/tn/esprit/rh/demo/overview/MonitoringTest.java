package tn.esprit.rh.demo.overview;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MonitoringTest {

	@Test
	void theApplicationsTargetsOnly() throws Exception {
		var targets = Monitoring.parse(new ObjectMapper().readTree("""
				{"data":{"activeTargets":[
				 {"labels":{"instance":"4685e3e20389:produit-service:8191","job":"microservices"},"health":"down"},
				 {"labels":{"instance":"d06b664e7cb5:produit-service:8091","job":"microservices"},"health":"up"},
				 {"labels":{"instance":"axonserver","job":"axonserver"},"health":"up"},
				 {"labels":{"instance":"jenkins:8080","job":"jenkins"},"health":"down"}]}}"""));
		assertThat(targets).containsExactly(new Monitoring.Target("axonserver", null, true),
				new Monitoring.Target("produit-service", "8091", true),
				new Monitoring.Target("produit-service", "8191", false));
	}
}
