package tn.esprit.rh.facture.services;

import lombok.extern.log4j.Log4j2;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.esprit.rh.facture.entities.StatutFacture;
import tn.esprit.rh.facture.exceptions.DependencyUnavailableException;

import java.util.List;

/**
 * Second half of the invoice fallback (#35): every facture.revalidation.interval-ms (30 s), the invoices accepted
 * EN_ATTENTE while a dependency was down are checked and priced again, through the same resilient adapters
 * (Retry + Circuit Breaker): VALIDEE when it works, REJETEE if a reference does not exist.
 * One transaction per invoice (revaliderFacture), so one bad invoice does not block the others. As soon as a
 * dependency is still unavailable the run stops: the next ones would fail the same way, and hammering a service that
 * is down is exactly what the Circuit Breaker avoids. Disabled with facture.revalidation.enabled=false (tests).
 */
@Component
@Log4j2
@ConditionalOnProperty(name = "facture.revalidation.enabled", havingValue = "true", matchIfMissing = true)
public class FactureRevalidationJob {

	private final IFactureService factureService;

	public FactureRevalidationJob(IFactureService factureService) {
		this.factureService = factureService;
	}

	@Scheduled(fixedDelayString = "${facture.revalidation.interval-ms:30000}",
			initialDelayString = "${facture.revalidation.interval-ms:30000}")
	public void revaliderFacturesEnAttente() {
		List<Long> ids = factureService.idsFacturesEnAttente();
		if (ids.isEmpty()) {
			return;
		}
		log.info("REVALIDATION: {} facture(s) EN_ATTENTE: {}", ids.size(), ids);
		int done = 0;
		for (Long id : ids) {
			try {
				StatutFacture statut = factureService.revaliderFacture(id);
				log.info("REVALIDATION: facture id={} -> {}", id, statut);
				done++;
			} catch (DependencyUnavailableException e) {
				log.info("REVALIDATION: {} still unavailable, {} facture(s) left EN_ATTENTE, next try later",
						e.getService(), ids.size() - done);
				return;
			}
		}
	}
}
