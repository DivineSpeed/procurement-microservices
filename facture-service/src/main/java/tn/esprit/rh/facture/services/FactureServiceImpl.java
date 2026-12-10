package tn.esprit.rh.facture.services;

import feign.FeignException;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tn.esprit.rh.facture.clients.resilience.FournisseurRemote;
import tn.esprit.rh.facture.clients.resilience.OperateurRemote;
import tn.esprit.rh.facture.clients.resilience.ProduitRemote;
import tn.esprit.rh.facture.clients.dto.FournisseurDTO;
import tn.esprit.rh.facture.clients.dto.OperateurDTO;
import tn.esprit.rh.facture.clients.dto.ProduitDTO;
import tn.esprit.rh.facture.entities.DetailFacture;
import tn.esprit.rh.facture.entities.Facture;
import tn.esprit.rh.facture.entities.StatutFacture;
import tn.esprit.rh.facture.exceptions.BadRequestException;
import tn.esprit.rh.facture.exceptions.DependencyUnavailableException;
import tn.esprit.rh.facture.exceptions.NotFoundException;
import tn.esprit.rh.facture.repositories.FactureRepository;

import jakarta.transaction.Transactional;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Invoices. Fournisseurs, operateurs and produits belong to other services: they are referenced by id and checked
 * (produits also priced) through resilient adapters (clients.resilience: Feign + Retry + Circuit Breaker).
 * A reference that its service reports as missing (404) becomes a NotFoundException here, so the caller gets a 404
 * too (the monolith threw NullPointerException). A dependency that stays unavailable after the retries (or whose
 * circuit is open) arrives as DependencyUnavailableException: the business fallbacks (#35) keep working with it
 * (invoice accepted EN_ATTENTE, degraded read); elsewhere it gives a 503.
 */
@Service
@Log4j2
@Transactional
public class FactureServiceImpl implements IFactureService {

	@Autowired
	FactureRepository factureRepository;
	@Autowired
	ReglementServiceImpl reglementService;
	@Autowired
	ProduitRemote produitRemote;
	@Autowired
	FournisseurRemote fournisseurRemote;
	@Autowired
	OperateurRemote operateurRemote;

	@Override
	public List<Facture> retrieveAllFactures() {
		log.info("Fetching all factures");
		List<Facture> factures = factureRepository.findAll();
		for (Facture facture : factures) {
			log.debug("Facture id={}, montant={}, archivee={}",
					facture.getIdFacture(), facture.getMontantFacture(), facture.getArchivee());
		}
		log.info("Retrieved {} facture(s)", factures.size());
		return factures;
	}

	/**
	 * Creates an invoice. If a fournisseurId is given, fournisseur-service must know it. If lines are given, each
	 * produit's price is read from produit-service and the amounts are computed here (the client's amounts are
	 * replaced); without lines, the client's amounts are kept (the Angular form sends only the two amounts).
	 *
	 * Fallback (#35): if a dependency is unavailable (after the retries, or circuit open), the invoice is NOT refused:
	 * it is saved EN_ATTENTE, without amounts, and FactureRevalidationJob completes it when the dependency is back.
	 * The client's work is never lost, and an invoice never gets an unverified price. An unknown reference (404) or
	 * an invalid line (400) is still refused at once: waiting would not make it valid.
	 */
	@Override
	public Facture addFacture(Facture f) {
		log.info("Adding facture: fournisseurId={}, {} line(s)", f.getFournisseurId(),
				f.getDetailsFacture() == null ? 0 : f.getDetailsFacture().size());
		requireFournisseurAndLines(f);
		validateLines(f.getDetailsFacture());
		Date now = new Date();
		f.setIdFacture(null);   // "add" always creates (an id sent by the client would overwrite an existing invoice)
		f.setDateCreationFacture(now);
		f.setDateDerniereModificationFacture(now);
		f.setArchivee(false);
		try {
			verifyAndPrice(f);
			f.setStatut(StatutFacture.VALIDEE);
			f.setMotifStatut(null);
		} catch (DependencyUnavailableException e) {
			markPending(f, e);
		}
		Facture saved = factureRepository.save(f);
		log.info("Facture added with id={}, statut={}, montant={}", saved == null ? null : saved.getIdFacture(),
				f.getStatut(), f.getMontantFacture());
		return saved;
	}

	/** Fallback of addFacture: accepted, to be completed later. Partial pricing (if any) is discarded. */
	private void markPending(Facture f, DependencyUnavailableException e) {
		log.warn("FALLBACK: {} -> facture accepted EN_ATTENTE, it will be completed automatically", e.getMessage());
		f.setStatut(StatutFacture.EN_ATTENTE);
		f.setMotifStatut(e.getService() + " indisponible: facture enregistree, elle sera validee automatiquement");
		Set<DetailFacture> lignes = f.getDetailsFacture();
		if (lignes != null && !lignes.isEmpty()) {
			f.setMontantFacture(0f);
			f.setMontantRemise(0f);
			for (DetailFacture d : lignes) {
				d.setMontantRemise(0f);
				d.setPrixTotalDetail(0f);
				d.setFacture(f);
			}
		}
	}

	/**
	 * Re-validates one pending invoice (called by FactureRevalidationJob, one transaction per invoice):
	 * references confirmed and lines priced -> VALIDEE; a reference does not exist -> REJETEE with the reason.
	 * If a dependency is still unavailable, DependencyUnavailableException propagates and nothing changes.
	 */
	@Override
	public StatutFacture revaliderFacture(Long idFacture) {
		Facture f = requireFacture(idFacture);
		if (f.getStatut() != StatutFacture.EN_ATTENTE) {
			return f.getStatut();
		}
		try {
			verifyAndPrice(f);
			f.setStatut(StatutFacture.VALIDEE);
			f.setMotifStatut(null);
			log.info("Facture id={} re-validated: VALIDEE, montant={}", idFacture, f.getMontantFacture());
		} catch (NotFoundException e) {
			f.setStatut(StatutFacture.REJETEE);
			f.setMotifStatut(e.getMessage());
			log.warn("Facture id={} re-validated: REJETEE ({})", idFacture, e.getMessage());
		}
		f.setDateDerniereModificationFacture(new Date());
		factureRepository.save(f);
		return f.getStatut();
	}

	@Override
	public List<Long> idsFacturesEnAttente() {
		return factureRepository.findIdsByStatut(StatutFacture.EN_ATTENTE);
	}

	/** The remote part of creating an invoice: fournisseur checked, lines priced (both optional). */
	private void verifyAndPrice(Facture f) {
		if (f.getFournisseurId() != null) {
			FournisseurDTO fournisseur = requireFournisseur(f.getFournisseurId());
			log.info("Fournisseur id={} ({}) confirmed by fournisseur-service", fournisseur.getIdFournisseur(), fournisseur.getLibelle());
		}
		Set<DetailFacture> lignes = f.getDetailsFacture();
		if (lignes != null && !lignes.isEmpty()) {
			priceLines(f, lignes);
		}
	}

	/**
	 * #71: an invoice is for one fournisseur and has at least one line (decision of #24, applied once the Angular form
	 * sends them). Refused with 400 before any remote call. The amounts always come from the lines, priced by
	 * produit-service, never from the client. Invoices created before keep working (the job and the reads do not
	 * require them).
	 */
	private static void requireFournisseurAndLines(Facture f) {
		if (f.getFournisseurId() == null) {
			throw new BadRequestException("fournisseurId is required");
		}
		if (f.getDetailsFacture() == null || f.getDetailsFacture().isEmpty()) {
			throw new BadRequestException("An invoice needs at least one line (produitId, qteCommandee)");
		}
	}

	/** Every line is checked before any remote call: an invalid request is refused (400), never put on hold. */
	private void validateLines(Set<DetailFacture> lignes) {
		if (lignes == null) {
			return;
		}
		for (DetailFacture d : lignes) {
			if (d.getProduitId() == null) {
				throw new BadRequestException("Each invoice line needs a produitId");
			}
			if (d.getQteCommandee() == null || d.getQteCommandee() <= 0) {
				throw new BadRequestException("qteCommandee must be > 0 (produit " + d.getProduitId() + ")");
			}
			if (d.getPourcentageRemise() != null && (d.getPourcentageRemise() < 0 || d.getPourcentageRemise() > 100)) {
				throw new BadRequestException("pourcentageRemise must be between 0 and 100 (produit " + d.getProduitId() + ")");
			}
		}
	}

	/** Prices the (already validated) lines from produit-service. */
	private void priceLines(Facture f, Set<DetailFacture> lignes) {
		float montantFacture = 0f;
		float montantRemise = 0f;
		for (DetailFacture d : lignes) {
			ProduitDTO produit = requireProduit(d.getProduitId());
			int pourcentage = d.getPourcentageRemise() == null ? 0 : d.getPourcentageRemise();
			float prixBrut = produit.getPrix() * d.getQteCommandee();
			float remise = prixBrut * pourcentage / 100;
			d.setPourcentageRemise(pourcentage);
			d.setMontantRemise(remise);
			d.setPrixTotalDetail(prixBrut - remise);
			d.setFacture(f);
			montantFacture += prixBrut - remise;
			montantRemise += remise;
			log.debug("Line: produit id={} ({}), prix={}, qte={}, remise={}%, total={}", produit.getIdProduit(),
					produit.getLibelleProduit(), produit.getPrix(), d.getQteCommandee(), pourcentage, d.getPrixTotalDetail());
		}
		f.setMontantFacture(montantFacture);
		f.setMontantRemise(montantRemise);
	}

	@Override
	public void cancelFacture(Long factureId) {
		log.info("Cancelling facture id={}", factureId);
		Facture facture = requireFacture(factureId);
		facture.setArchivee(true);
		facture.setDateDerniereModificationFacture(new Date());
		factureRepository.save(facture);
		log.info("Facture id={} archived", factureId);
	}

	@Override
	public Facture retrieveFacture(Long factureId) {
		log.info("Fetching facture id={}", factureId);
		Facture facture = factureRepository.findById(factureId).orElse(null);
		if (facture == null) {
			log.warn("No facture found with id={}", factureId);
		} else {
			log.debug("Found facture: montant={}, archivee={}", facture.getMontantFacture(), facture.getArchivee());
		}
		return facture;
	}

	/**
	 * The fournisseur must exist in fournisseur-service (404 otherwise); its invoices are stored here.
	 * Fallback (#35), degraded read: if fournisseur-service is unavailable, the local invoices are still served,
	 * flagged fournisseurVerifie = false (a read must not fail because a check could not be made).
	 */
	@Override
	public FacturesDuFournisseur getFacturesByFournisseur(Long idFournisseur) {
		log.info("Fetching factures of fournisseur id={}", idFournisseur);
		boolean verifie = true;
		try {
			requireFournisseur(idFournisseur);
		} catch (DependencyUnavailableException e) {
			log.warn("FALLBACK: {} -> local invoices served, fournisseur not verified", e.getMessage());
			verifie = false;
		}
		List<Facture> factures = factureRepository.findByFournisseurId(idFournisseur);
		log.info("Found {} facture(s) for fournisseur id={} (verified: {})", factures.size(), idFournisseur, verifie);
		return new FacturesDuFournisseur(factures, verifie);
	}

	/**
	 * Both must exist: the facture here, the operateur in operateur-service. If operateur-service is unavailable the
	 * 503 is kept on purpose (decision #35): a quick action the user simply redoes, not worth a pending state.
	 */
	@Override
	public void assignOperateurToFacture(Long idOperateur, Long idFacture) {
		log.info("Assigning operateur id={} to facture id={}", idOperateur, idFacture);
		Facture facture = requireFacture(idFacture);
		OperateurDTO operateur = requireOperateur(idOperateur);
		facture.setOperateurId(operateur.getIdOperateur());
		facture.setDateDerniereModificationFacture(new Date());
		factureRepository.save(facture);
		log.info("Operateur id={} ({} {}) assigned to facture id={}", idOperateur, operateur.getPrenom(), operateur.getNom(), idFacture);
	}

	@Override
	public float pourcentageRecouvrement(Date startDate, Date endDate) {
		log.info("Computing pourcentage de recouvrement between {} and {}", startDate, endDate);
		float totalFacturesEntreDeuxDates = factureRepository.getTotalFacturesEntreDeuxDates(startDate, endDate);
		float totalRecouvrementEntreDeuxDates = reglementService.getChiffreAffaireEntreDeuxDate(startDate, endDate);
		log.debug("Total factures={}, total recouvrement={}", totalFacturesEntreDeuxDates, totalRecouvrementEntreDeuxDates);
		if (totalFacturesEntreDeuxDates == 0) {
			// The monolith divided by zero here and returned NaN (not valid JSON)
			log.warn("No factures between {} and {}: pourcentage = 0", startDate, endDate);
			return 0f;
		}
		float pourcentage = (totalRecouvrementEntreDeuxDates / totalFacturesEntreDeuxDates) * 100;
		log.info("Pourcentage de recouvrement={}", pourcentage);
		return pourcentage;
	}

	// ---------------------------------------------------------------
	// References: local facture, remote produit / fournisseur / operateur
	// ---------------------------------------------------------------

	private Facture requireFacture(Long idFacture) {
		return factureRepository.findById(idFacture).orElseThrow(() -> {
			log.warn("Facture id={} not found", idFacture);
			return new NotFoundException("Facture", idFacture);
		});
	}

	private ProduitDTO requireProduit(Long id) {
		return remote("Produit", id, () -> produitRemote.retrieveProduit(id));
	}

	private FournisseurDTO requireFournisseur(Long id) {
		return remote("Fournisseur", id, () -> fournisseurRemote.retrieveFournisseur(id));
	}

	private OperateurDTO requireOperateur(Long id) {
		return remote("Operateur", id, () -> operateurRemote.retrieveOperateur(id));
	}

	/** One Feign call; the remote service's 404 becomes our NotFoundException (-> 404 for our caller). */
	private <T> T remote(String type, Long id, Supplier<T> call) {
		T result;
		try {
			result = call.get();
		} catch (FeignException.NotFound e) {
			log.warn("{} id={} not found by its service ({})", type, id, e.request() == null ? "?" : e.request().url());
			throw new NotFoundException(type, id);
		}
		if (result == null) {
			throw new NotFoundException(type, id);
		}
		return result;
	}
}
