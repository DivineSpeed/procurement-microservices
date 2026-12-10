package tn.esprit.rh.facture.services;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.esprit.rh.facture.clients.resilience.FournisseurRemote;
import tn.esprit.rh.facture.clients.resilience.OperateurRemote;
import tn.esprit.rh.facture.clients.resilience.ProduitRemote;
import tn.esprit.rh.facture.clients.dto.FournisseurDTO;
import tn.esprit.rh.facture.clients.dto.OperateurDTO;
import tn.esprit.rh.facture.clients.dto.ProduitDTO;
import tn.esprit.rh.facture.entities.DetailFacture;
import tn.esprit.rh.facture.entities.Facture;
import tn.esprit.rh.facture.entities.Reglement;
import tn.esprit.rh.facture.entities.StatutFacture;
import tn.esprit.rh.facture.exceptions.DependencyUnavailableException;
import tn.esprit.rh.facture.repositories.DetailFactureRepository;
import tn.esprit.rh.facture.repositories.FactureRepository;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;

/**
 * facture-service on a real database (H2) with the real repositories and services; only the three Feign clients
 * are replaced by Mockito mocks (@MockitoBean), so no other service has to run.
 */
@DataJpaTest
@Import({FactureServiceImpl.class, ReglementServiceImpl.class})
@TestPropertySource(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class FactureServiceImplIntegrationTest {

    @Autowired
    private IFactureService factureService;
    @Autowired
    private IReglementService reglementService;
    @Autowired
    private FactureRepository factureRepository;
    @Autowired
    private DetailFactureRepository detailFactureRepository;
    @Autowired
    private TestEntityManager em;

    @MockitoBean
    private ProduitRemote produitRemote;
    @MockitoBean
    private FournisseurRemote fournisseurRemote;
    @MockitoBean
    private OperateurRemote operateurRemote;

    private void flushAndClear() {
        em.flush();
        em.clear();
    }

    private static ProduitDTO produit(long id, float prix) {
        ProduitDTO p = new ProduitDTO();
        p.setIdProduit(id);
        p.setPrix(prix);
        return p;
    }

    private static DetailFacture ligne(Long produitId, int qte, Integer pourcentageRemise) {
        DetailFacture d = new DetailFacture();
        d.setProduitId(produitId);
        d.setQteCommandee(qte);
        d.setPourcentageRemise(pourcentageRemise);
        return d;
    }

    /**
     * #71: an invoice needs a fournisseur and a line (amounts come from the priced lines): one line of 1 x produit
     * "montant", a produit whose price is its id (produitsAtTheirIdPrice), so the invoice is worth exactly montant.
     */
    private Facture factureDuFournisseur(long fournisseurId, float montant) {
        produitsAtTheirIdPrice();
        Facture f = new Facture();
        f.setFournisseurId(fournisseurId);
        f.setDetailsFacture(new HashSet<>(List.of(ligne((long) montant, 1, 0))));
        return factureService.addFacture(f);
    }

    private void produitsAtTheirIdPrice() {
        when(produitRemote.retrieveProduit(anyLong())).thenAnswer(inv -> {
            long id = inv.getArgument(0);
            return produit(id, id);
        });
    }

    private void fournisseurExists() {
        when(fournisseurRemote.retrieveFournisseur(anyLong())).thenAnswer(inv -> {
            FournisseurDTO f = new FournisseurDTO();
            f.setIdFournisseur(inv.getArgument(0));
            return f;
        });
    }

    @Test
    void addFactureWithLinesStoresTheLinesAndTheComputedAmounts() {
        fournisseurExists();
        when(produitRemote.retrieveProduit(1L)).thenReturn(produit(1L, 45.5f));
        when(produitRemote.retrieveProduit(2L)).thenReturn(produit(2L, 120f));
        Facture f = new Facture();
        f.setFournisseurId(1L);
        f.setDetailsFacture(new HashSet<>(Arrays.asList(ligne(1L, 2, 0), ligne(2L, 1, 10))));

        Long id = factureService.addFacture(f).getIdFacture();
        flushAndClear();

        Facture reloaded = factureRepository.findById(id).orElseThrow(AssertionError::new);
        // 2 x 45.5 = 91 ; 1 x 120 = 120, remise 10% = 12 -> 108 ; total 199, remise 12
        assertEquals(199f, reloaded.getMontantFacture(), 0.001f);
        assertEquals(12f, reloaded.getMontantRemise(), 0.001f);
        assertEquals(2, reloaded.getDetailsFacture().size());
        assertEquals(2, detailFactureRepository.count());
        assertTrue(reloaded.getDetailsFacture().stream().allMatch(d -> d.getFacture().getIdFacture().equals(id)));
        assertNotNull(reloaded.getDateCreationFacture());
        assertFalse(reloaded.getArchivee());
    }

    @Test
    void retrieveFactureReturnsNullWhenFactureDoesNotExist() {
        assertNull(factureService.retrieveFacture(9999L));
    }

    @Test
    void getFacturesByFournisseurReadsTheInvoicesStoredHere() {
        fournisseurExists();
        factureDuFournisseur(1L, 100f);
        factureDuFournisseur(1L, 200f);
        factureDuFournisseur(2L, 300f);
        flushAndClear();

        List<Facture> factures = factureService.getFacturesByFournisseur(1L).factures();

        assertEquals(2, factures.size());
        assertTrue(factures.stream().allMatch(f -> f.getFournisseurId() == 1L));
    }

    @Test
    void pendingInvoiceIsStoredWithItsLinesThenCompletedInTheDatabase() {
        // produit-service down at creation time
        fournisseurExists();
        when(produitRemote.retrieveProduit(1L)).thenThrow(new DependencyUnavailableException("produit-service", null));
        Facture f = new Facture();
        f.setFournisseurId(1L);
        f.setDetailsFacture(new HashSet<>(Arrays.asList(ligne(1L, 2, 0))));
        Long id = factureService.addFacture(f).getIdFacture();
        flushAndClear();

        Facture pending = factureRepository.findById(id).orElseThrow(AssertionError::new);
        assertEquals(StatutFacture.EN_ATTENTE, pending.getStatut());
        assertEquals(1, pending.getDetailsFacture().size(), "the lines are kept for later");
        assertEquals(List.of(id), factureService.idsFacturesEnAttente());
        flushAndClear();

        // produit-service back: the job's call completes it (doReturn: when(...) would call the throwing stub)
        doReturn(produit(1L, 45.5f)).when(produitRemote).retrieveProduit(1L);
        assertEquals(StatutFacture.VALIDEE, factureService.revaliderFacture(id));
        flushAndClear();

        Facture done = factureRepository.findById(id).orElseThrow(AssertionError::new);
        assertEquals(StatutFacture.VALIDEE, done.getStatut());
        assertEquals(91f, done.getMontantFacture(), 0.001f);
        assertTrue(factureService.idsFacturesEnAttente().isEmpty());
    }

    @Test
    void assignOperateurStoresTheOperateurIdInTheDatabase() {
        fournisseurExists();
        Long id = factureDuFournisseur(1L, 100f).getIdFacture();
        OperateurDTO o = new OperateurDTO();
        o.setIdOperateur(5L);
        when(operateurRemote.retrieveOperateur(5L)).thenReturn(o);

        factureService.assignOperateurToFacture(5L, id);
        flushAndClear();

        assertEquals(5L, factureRepository.findById(id).orElseThrow(AssertionError::new).getOperateurId());
    }

    @Test
    void cancelFactureMarksFactureAsArchived() {
        fournisseurExists();
        Long id = factureDuFournisseur(1L, 100f).getIdFacture();

        factureService.cancelFacture(id);
        flushAndClear();

        assertTrue(factureService.retrieveFacture(id).getArchivee());
    }

    @Test
    void pourcentageRecouvrementOnTheRealQueries() {
        fournisseurExists();
        Facture facture = factureDuFournisseur(1L, 1000f);
        Reglement r = new Reglement();
        r.setMontantPaye(250f);
        r.setDateReglement(new Date());
        r.setFacture(facture);
        reglementService.addReglement(r);
        flushAndClear();

        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DATE, -1);
        Date yesterday = cal.getTime();
        cal.add(Calendar.DATE, 2);
        Date tomorrow = cal.getTime();

        assertEquals(25f, factureService.pourcentageRecouvrement(yesterday, tomorrow), 0.01f);
    }
}
