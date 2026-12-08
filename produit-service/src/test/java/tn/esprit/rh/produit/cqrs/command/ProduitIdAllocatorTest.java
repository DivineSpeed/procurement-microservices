package tn.esprit.rh.produit.cqrs.command;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.rh.produit.entities.Produit;
import tn.esprit.rh.produit.repositories.ProduitRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Id allocation of new produits (H2): a sequence row in the database, started after the highest existing id.
 * NOT_SUPPORTED: no test-wide transaction, every repository call commits (the allocator works in its OWN
 * transactions, which would not see the uncommitted rows of a test transaction).
 */
@DataJpaTest
@Import(ProduitIdAllocator.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@TestPropertySource(properties = {
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class ProduitIdAllocatorTest {

	@Autowired
	private ProduitIdAllocator ids;
	@Autowired
	private ProduitIdSequenceRepository sequences;
	@Autowired
	private ProduitRepository produits;

	@BeforeEach
	void cleanDatabase() {
		sequences.deleteAll();
		produits.deleteAll();
	}

	private void existingProduit(long id) {
		Produit p = new Produit();
		p.setIdProduit(id);
		p.setCodeProduit("P-" + id);
		produits.save(p);
	}

	@Test
	void emptyReadModelStartsAtOneAndCountsUp() {
		assertEquals(1L, ids.next());
		assertEquals(2L, ids.next());
		assertEquals(3L, ids.next());
		assertEquals(4L, sequences.findById(ProduitIdAllocator.SEQUENCE_ROW).orElseThrow().getNextVal());
	}

	@Test
	void sequenceStartsAfterTheProduitsThatAlreadyExist() {
		// produits from before CQRS keep their ids (imported): new ones must not collide with them
		existingProduit(5L);
		existingProduit(12L);

		assertEquals(13L, ids.next());
		assertEquals(14L, ids.next());
	}
}
