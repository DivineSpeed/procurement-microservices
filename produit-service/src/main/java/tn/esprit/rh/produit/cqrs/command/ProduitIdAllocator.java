package tn.esprit.rh.produit.cqrs.command;

import lombok.extern.log4j.Log4j2;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tn.esprit.rh.produit.repositories.ProduitRepository;

/**
 * Hands out the id of a new produit BEFORE its CreateProduitCommand is sent: the aggregate identifier must be known
 * by the sender (TP5 uses a random UUID; we keep Long ids because the front, facture-service's Feign client and the
 * invoice lines use them). Same idea as a database sequence, in a table of produit_db:
 * one short transaction of its own per id (REQUIRES_NEW), row locked while it is read and incremented.
 * First use: the sequence starts after the highest id already in the read model (the produits imported from before
 * CQRS keep theirs). An id taken by a command that is then refused (400) is not reused: gaps are normal.
 */
@Component
@Log4j2
public class ProduitIdAllocator {

	static final int SEQUENCE_ROW = 1;

	private final ProduitIdSequenceRepository sequences;
	private final ProduitRepository produits;
	private final TransactionTemplate ownTransaction;

	public ProduitIdAllocator(ProduitIdSequenceRepository sequences, ProduitRepository produits,
							  PlatformTransactionManager transactionManager) {
		this.sequences = sequences;
		this.produits = produits;
		this.ownTransaction = new TransactionTemplate(transactionManager);
		this.ownTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
	}

	public long next() {
		try {
			return allocate();
		} catch (DataAccessException firstUseRace) {
			// only possible at the very first allocation: both instances created the row at the same time (duplicate
			// key or lock conflict); the row exists now, the second attempt locks it normally
			log.info("ID sequence created concurrently, retrying once: {}", firstUseRace.getMessage());
			return allocate();
		}
	}

	private long allocate() {
		Long id = ownTransaction.execute(status -> {
			ProduitIdSequence sequence = sequences.lockById(SEQUENCE_ROW)
					.orElseGet(() -> sequences.saveAndFlush(new ProduitIdSequence(SEQUENCE_ROW, firstFreeId())));
			long allocated = sequence.getNextVal();
			sequence.setNextVal(allocated + 1);
			return allocated;
		});
		log.debug("ID allocated for a new produit: {}", id);
		return id;
	}

	private long firstFreeId() {
		long first = produits.findMaxId().map(max -> max + 1).orElse(1L);
		log.info("ID sequence created, first produit id = {}", first);
		return first;
	}
}
