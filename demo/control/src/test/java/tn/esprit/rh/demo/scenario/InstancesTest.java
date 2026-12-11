package tn.esprit.rh.demo.scenario;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class InstancesTest {

	@Test
	void addsTheCountersOfOneUri() {
		String metrics = """
				# TYPE http_server_requests_seconds summary
				http_server_requests_seconds_count{status="200",uri="/produit/retrieve-produit/{produit-id}"} 8
				http_server_requests_seconds_count{status="429",uri="/produit/retrieve-produit/{produit-id}"} 2.0
				http_server_requests_seconds_sum{status="200",uri="/produit/retrieve-produit/{produit-id}"} 99
				http_server_requests_seconds_count{status="200",uri="/produit/retrieve-all-produits"} 50
				""";
		assertThat(Instances.sumCounter(metrics, "uri=\"/produit/retrieve-produit/{produit-id}\"")).isEqualTo(10);
		assertThat(Instances.sumCounter("", "uri=\"x\"")).isZero();
	}
}
