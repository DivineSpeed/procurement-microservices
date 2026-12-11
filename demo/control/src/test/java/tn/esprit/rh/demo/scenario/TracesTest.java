package tn.esprit.rh.demo.scenario;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import tn.esprit.rh.demo.run.Step;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class TracesTest {

	@Test
	void theSpansAsATreeInPlainWords() throws Exception {
		List<JsonNode> spans = new ArrayList<>();
		new ObjectMapper().readTree("""
				[{"id":"c","parentId":"b","kind":"CLIENT","name":"http get","timestamp":34000,"duration":1023000,
				  "localEndpoint":{"serviceName":"facture-service"},
				  "tags":{"clientName":"tn.esprit.rh.facture.clients.ProduitClient","error":"Connect timed out"}},
				 {"id":"d","parentId":"b","kind":"CLIENT","name":"http get","timestamp":1575000,"duration":16000,
				  "localEndpoint":{"serviceName":"facture-service"},
				  "tags":{"clientName":"tn.esprit.rh.facture.clients.ProduitClient","http.status_code":"503"}},
				 {"id":"e","parentId":"d","kind":"SERVER","name":"http get","timestamp":1579000,"duration":12000,
				  "localEndpoint":{"serviceName":"produit-service","ipv4":"172.19.0.18"}},
				 {"id":"f","parentId":"e","name":"querybus.query","timestamp":1580000,"duration":1000,
				  "localEndpoint":{"serviceName":"produit-service"}},
				 {"id":"a","parentId":"notInZipkin","kind":"SERVER","name":"http post","timestamp":10000,"duration":1600000,
				  "localEndpoint":{"serviceName":"gateway-service"}},
				 {"id":"b","parentId":"a","kind":"SERVER","name":"http post","timestamp":15000,"duration":1590000,
				  "localEndpoint":{"serviceName":"facture-service"}}]""").forEach(spans::add);

		List<Step.Span> tree = Traces.spans(spans, Map.of("172.19.0.18", 8191));
		assertThat(tree).extracting(Step.Span::label).containsExactly("gateway-service", "facture-service",
				"Feign : appel de produit-service", "Feign : appel de produit-service", "produit-service (8191)");
		assertThat(tree).extracting(Step.Span::depth).containsExactly(0, 1, 2, 2, 3);
		assertThat(tree.get(2).error()).isEqualTo("connexion impossible en 1 s");
		// no "error" tag for an HTTP error, only its status
		assertThat(tree.get(3).error()).isEqualTo("aucune instance disponible");
		assertThat(tree.get(4).error()).isNull();
		assertThat(tree.get(2).startMs()).isEqualTo(24);
	}
}
