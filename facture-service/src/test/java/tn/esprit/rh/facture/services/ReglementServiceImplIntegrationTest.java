package tn.esprit.rh.facture.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import tn.esprit.rh.facture.entities.Facture;
import tn.esprit.rh.facture.entities.Reglement;

import java.util.Calendar;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@Import(ReglementServiceImpl.class)
@TestPropertySource(properties = {
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class ReglementServiceImplIntegrationTest {

    @Autowired
    private IReglementService reglementService;

    // FactureRepository is loaded by @DataJpaTest — we use it to persist Factures
    @Autowired
    private tn.esprit.rh.facture.repositories.FactureRepository factureRepository;

    @Autowired
    private tn.esprit.rh.facture.repositories.ReglementRepository reglementRepository;

    @BeforeEach
    void cleanDatabase() {
        reglementRepository.deleteAll();
        factureRepository.deleteAll();
    }

    // ---------------------------------------------------------------
    // Helper
    // ---------------------------------------------------------------

    /** Persists a minimal Facture and returns it. */
    private Facture savedFacture(boolean archivee) {
        Facture f = new Facture();
        f.setMontantRemise(0f);
        f.setMontantFacture(1000f);
        f.setDateCreationFacture(new Date());
        f.setDateDerniereModificationFacture(new Date());
        f.setArchivee(archivee);
        return factureRepository.save(f);
    }

    /** Creates a Reglement linked to the given Facture. */
    private Reglement buildReglement(float montantPaye, float montantRestant,
                                     boolean payee, Date dateReglement, Facture facture) {
        Reglement r = new Reglement();
        r.setMontantPaye(montantPaye);
        r.setMontantRestant(montantRestant);
        r.setPayee(payee);
        r.setDateReglement(dateReglement);
        r.setFacture(facture);
        return r;
    }

    // ---------------------------------------------------------------
    // add + retrieve
    // ---------------------------------------------------------------

    @Test
    void addAndRetrieveReglementUsesDatabase() {
        Facture facture = savedFacture(false);
        Reglement r = buildReglement(300f, 700f, false, new Date(), facture);

        Reglement saved = reglementService.addReglement(r);

        assertNotNull(saved.getIdReglement());
        Reglement retrieved = reglementService.retrieveReglement(saved.getIdReglement());
        assertEquals(300f, retrieved.getMontantPaye());
        assertEquals(700f, retrieved.getMontantRestant());
        assertFalse(retrieved.getPayee());
    }

    // ---------------------------------------------------------------
    // retrieveAllReglements
    // ---------------------------------------------------------------

    @Test
    void retrieveAllReglementsReturnsAllPersistedReglements() {
        Facture facture = savedFacture(false);
        reglementService.addReglement(buildReglement(100f, 900f, false, new Date(), facture));
        reglementService.addReglement(buildReglement(500f, 500f, false, new Date(), facture));

        List<Reglement> all = reglementService.retrieveAllReglements();

        assertEquals(2, all.size());
    }

    // ---------------------------------------------------------------
    // retrieveReglement — not found
    // ---------------------------------------------------------------

    @Test
    void retrieveReglementReturnsNullWhenNotFound() {
        assertNull(reglementService.retrieveReglement(999L));
    }

    @Test
    void addReglementForUnknownFactureFailsWith404() {
        Facture inconnue = new Facture();
        inconnue.setIdFacture(999L);

        assertThrows(tn.esprit.rh.facture.exceptions.NotFoundException.class,
                () -> reglementService.addReglement(buildReglement(1f, 0f, true, new Date(), inconnue)));
        assertEquals(0, reglementRepository.count());
    }

    // ---------------------------------------------------------------
    // retrieveReglementByFacture
    // ---------------------------------------------------------------

    @Test
    void retrieveReglementByFactureReturnsOnlyReglementsOfThatFacture() {
        Facture factureA = savedFacture(false);
        Facture factureB = savedFacture(false);

        reglementService.addReglement(buildReglement(200f, 800f, false, new Date(), factureA));
        reglementService.addReglement(buildReglement(400f, 600f, false, new Date(), factureA));
        reglementService.addReglement(buildReglement(150f, 850f, false, new Date(), factureB));

        List<Reglement> resultA = reglementService.retrieveReglementByFacture(factureA.getIdFacture());
        List<Reglement> resultB = reglementService.retrieveReglementByFacture(factureB.getIdFacture());

        assertEquals(2, resultA.size());
        assertEquals(1, resultB.size());
    }

    @Test
    void retrieveReglementByFactureReturnsEmptyListWhenFactureHasNoReglements() {
        Facture facture = savedFacture(false);

        List<Reglement> result = reglementService.retrieveReglementByFacture(facture.getIdFacture());

        assertTrue(result.isEmpty());
    }

    // ---------------------------------------------------------------
    // getChiffreAffaireEntreDeuxDate
    // ---------------------------------------------------------------

    @Test
    void getChiffreAffaireReturnsSumOfMontantPayeForNonArchivedFacturesInRange() {
        // Facture non archivée
        Facture factureActive = savedFacture(false);
        // Facture archivée → exclue du CA
        Facture factureArchivee = savedFacture(true);

        // Dates : hier et demain pour encadrer aujourd'hui
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DATE, -1);
        Date yesterday = cal.getTime();
        cal.add(Calendar.DATE, 2);
        Date tomorrow = cal.getTime();
        Date today = new Date();

        reglementService.addReglement(buildReglement(1000f, 0f, true, today, factureActive));
        reglementService.addReglement(buildReglement(2000f, 0f, true, today, factureActive));
        // Ce règlement est sur une facture archivée → ne doit pas compter
        reglementService.addReglement(buildReglement(5000f, 0f, true, today, factureArchivee));

        float ca = reglementService.getChiffreAffaireEntreDeuxDate(yesterday, tomorrow);

        assertEquals(3000f, ca, 0.01f);
    }

    @Test
    void getChiffreAffaireReturnsZeroWhenNoReglementsInRange() {
        // Aucun règlement persisté
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DATE, -30);
        Date start = cal.getTime();
        cal.add(Calendar.DATE, -1);
        Date end = cal.getTime(); // période dans le passé lointain

        // La requête renvoie 0 (SUM sur ensemble vide) — H2 renvoie 0.0f
        float ca = reglementService.getChiffreAffaireEntreDeuxDate(start, end);

        assertEquals(0f, ca, 0.01f);
    }
}
