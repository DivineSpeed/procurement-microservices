package tn.esprit.rh.demo.scenario;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import tn.esprit.rh.demo.DemoProperties;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ProduitStoreTest {

	@Test
	void readsAxonServersEventStream() {
		var properties = new DemoProperties("", "", "", "", "http://axonserver:8024", "", "", List.of(), "", "", "");
		var store = new ProduitStore(null, null, new ObjectMapper(), properties);
		assertThat(store.parseEvents("""
				data:{"aggregateSequenceNumber":0,"payload":{"data":"{\\"idProduit\\":15,\\"prix\\":25.0}","type":"tn.esprit.rh.produit.cqrs.api.ProduitCreatedEvent"}}

				data:{"aggregateSequenceNumber":1,"payload":{"data":"{\\"idProduit\\":15}","type":"tn.esprit.rh.produit.cqrs.api.ProduitDeletedEvent"}}

				:End of stream
				""")).containsExactly("ProduitCreatedEvent, prix 25,00 DT", "ProduitDeletedEvent");
	}
}
