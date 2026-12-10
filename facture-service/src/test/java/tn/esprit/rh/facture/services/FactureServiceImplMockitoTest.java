package tn.esprit.rh.facture.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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

import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * FactureServiceImpl with its repository AND its three Feign clients mocked: no database, no other service running.
 * The adapter mocks answer like the real ones: a DTO, FeignException.NotFound when the remote service says 404, DependencyUnavailableException when it stays unavailable.
 */
@ExtendWith(MockitoExtension.class)
class FactureServiceImplMockitoTest {

    @Mock
    private FactureRepository factureRepository;
    @Mock
    private ReglementServiceImpl reglementService;
    @Mock
    private ProduitRemote produitRemote;
    @Mock
    private FournisseurRemote fournisseurRemote;
    @Mock
    private OperateurRemote operateurRemote;

    @InjectMocks
    private FactureServiceImpl factureService;

    // ---------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------

    private static ProduitDTO produit(long id, float prix) {
        ProduitDTO p = new ProduitDTO();
        p.setIdProduit(id);
        p.setLibelleProduit("Produit " + id);
        p.setPrix(prix);
        return p;
    }

    private static FournisseurDTO fournisseur(long id) {
        FournisseurDTO f = new FournisseurDTO();
        f.setIdFournisseur(id);
        f.setLibelle("Fournisseur " + id);
        return f;
    }

    private static OperateurDTO operateur(long id) {
        OperateurDTO o = new OperateurDTO();
        o.setIdOperateur(id);
        o.setNom("Salhi");
        o.setPrenom("Ahmed");
        return o;
    }

    private static DetailFacture ligne(Long produitId, Integer qte, Integer pourcentageRemise) {
        DetailFacture d = new DetailFacture();
        d.setProduitId(produitId);
        d.setQteCommandee(qte);
        d.setPourcentageRemise(pourcentageRemise);
        return d;
    }

    private static Facture factureAvec(DetailFacture... lignes) {
        Facture f = new Facture();
        f.setDetailsFacture(new HashSet<>(Arrays.asList(lignes)));
        return f;
    }

    private static final long FOURNISSEUR_ID = 3L;

    /** #71: what addFacture requires: a fournisseur and at least one line */
    private static Facture nouvelleFacture(DetailFacture... lignes) {
        Facture f = factureAvec(lignes);
        f.setFournisseurId(FOURNISSEUR_ID);
        return f;
    }

    private void fournisseurConnu() {
        when(fournisseurRemote.retrieveFournisseur(FOURNISSEUR_ID)).thenReturn(fournisseur(FOURNISSEUR_ID));
    }

    private void saveReturnsItsArgument() {
        when(factureRepository.save(any(Facture.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    // ---------------------------------------------------------------
    // retrieve
    // ---------------------------------------------------------------

    @Test
    void retrieveAllFacturesReturnsRepositoryResults() {
        List<Facture> factures = Arrays.asList(new Facture(), new Facture());
        when(factureRepository.findAll()).thenReturn(factures);

        assertEquals(factures, factureService.retrieveAllFactures());
        verify(factureRepository).findAll();
    }

    @Test
    void retrieveFactureReturnsFoundFacture() {
        Facture facture = new Facture();
        when(factureRepository.findById(1L)).thenReturn(Optional.of(facture));

        assertSame(facture, factureService.retrieveFacture(1L));
    }

    @Test
    void retrieveFactureReturnsNullWhenFactureDoesNotExist() {
        when(factureRepository.findById(1L)).thenReturn(Optional.empty());

        assertNull(factureService.retrieveFacture(1L));
    }

    // ---------------------------------------------------------------
    // addFacture: fournisseur check + line pricing through Feign
    // ---------------------------------------------------------------

    @Test
    void addFactureWithoutFournisseurIsRefusedWith400BeforeAnyRemoteCall() {
        Facture f = factureAvec(ligne(1L, 1, 0));   // no fournisseurId

        BadRequestException e = assertThrows(BadRequestException.class, () -> factureService.addFacture(f));

        assertEquals("fournisseurId is required", e.getMessage());
        verifyNoInteractions(produitRemote, fournisseurRemote, operateurRemote);
        verify(factureRepository, never()).save(any());
    }

    @Test
    void addFactureWithoutLinesIsRefusedWith400BeforeAnyRemoteCall() {
        Facture sansLigne = new Facture();
        sansLigne.setFournisseurId(FOURNISSEUR_ID);
        Facture listeVide = nouvelleFacture();       // empty set of lines
        sansLigne.setMontantFacture(100f);           // a client amount alone is not an invoice

        assertThrows(BadRequestException.class, () -> factureService.addFacture(sansLigne));
        assertThrows(BadRequestException.class, () -> factureService.addFacture(listeVide));
        verifyNoInteractions(produitRemote, fournisseurRemote, operateurRemote);
        verify(factureRepository, never()).save(any());
    }

    @Test
    void addFactureIgnoresTheClientsIdDatesAndArchiveFlag() {
        saveReturnsItsArgument();
        fournisseurConnu();
        when(produitRemote.retrieveProduit(1L)).thenReturn(produit(1L, 10f));
        Facture f = nouvelleFacture(ligne(1L, 1, 0));
        f.setIdFacture(7L);   // sent by the client: ignored, "add" always creates
        f.setArchivee(true);

        Facture saved = factureService.addFacture(f);

        assertNull(saved.getIdFacture());
        assertFalse(saved.getArchivee());
        assertNotNull(saved.getDateCreationFacture());
        assertNotNull(saved.getDateDerniereModificationFacture());
        verifyNoInteractions(operateurRemote);
    }

    @Test
    void addFactureChecksTheFournisseurThroughFeign() {
        saveReturnsItsArgument();
        fournisseurConnu();
        when(produitRemote.retrieveProduit(1L)).thenReturn(produit(1L, 10f));
        Facture f = nouvelleFacture(ligne(1L, 1, 0));

        Facture saved = factureService.addFacture(f);

        assertEquals(FOURNISSEUR_ID, saved.getFournisseurId());
        verify(fournisseurRemote).retrieveFournisseur(FOURNISSEUR_ID);
    }

    @Test
    void addFactureFailsWith404WhenFournisseurIsUnknown() {
        when(fournisseurRemote.retrieveFournisseur(99L))
                .thenThrow(FeignErrors.notFound("http://fournisseur-service/fournisseur/retrieve-fournisseur/99"));
        Facture f = nouvelleFacture(ligne(1L, 1, 0));
        f.setFournisseurId(99L);

        NotFoundException e = assertThrows(NotFoundException.class, () -> factureService.addFacture(f));

        assertEquals("Fournisseur 99 not found", e.getMessage());
        verify(factureRepository, never()).save(any());
    }

    @Test
    void addFacturePricesEachLineFromProduitService() {
        saveReturnsItsArgument();
        fournisseurConnu();
        when(produitRemote.retrieveProduit(1L)).thenReturn(produit(1L, 10f));
        when(produitRemote.retrieveProduit(2L)).thenReturn(produit(2L, 5f));
        DetailFacture l1 = ligne(1L, 3, 10);     // 3 x 10 = 30, remise 10% = 3, total 27
        DetailFacture l2 = ligne(2L, 2, null);   // 2 x 5 = 10, no remise, total 10
        Facture f = nouvelleFacture(l1, l2);
        f.setMontantFacture(999f);               // client amounts are always replaced by the priced lines
        f.setMontantRemise(999f);

        Facture saved = factureService.addFacture(f);

        assertEquals(27f, l1.getPrixTotalDetail(), 0.001f);
        assertEquals(3f, l1.getMontantRemise(), 0.001f);
        assertEquals(10f, l2.getPrixTotalDetail(), 0.001f);
        assertEquals(0f, l2.getMontantRemise(), 0.001f);
        assertEquals(0, l2.getPourcentageRemise());
        assertEquals(37f, saved.getMontantFacture(), 0.001f);
        assertEquals(3f, saved.getMontantRemise(), 0.001f);
        assertSame(saved, l1.getFacture(), "each line points to its invoice (foreign key)");
        assertSame(saved, l2.getFacture());
        verify(produitRemote).retrieveProduit(1L);
        verify(produitRemote).retrieveProduit(2L);
    }

    @Test
    void addFactureFailsWith404WhenAProduitIsUnknown() {
        fournisseurConnu();
        when(produitRemote.retrieveProduit(42L))
                .thenThrow(FeignErrors.notFound("http://produit-service/produit/retrieve-produit/42"));
        Facture f = nouvelleFacture(ligne(42L, 1, 0));

        NotFoundException e = assertThrows(NotFoundException.class, () -> factureService.addFacture(f));

        assertEquals("Produit 42 not found", e.getMessage());
        verify(factureRepository, never()).save(any());
    }

    @Test
    void addFactureRejectsInvalidLinesBeforeAnyRemoteCall() {
        Facture sansProduit = nouvelleFacture(ligne(null, 1, 0));
        Facture quantiteNulle = nouvelleFacture(ligne(1L, 0, 0));
        Facture remiseTropGrande = nouvelleFacture(ligne(1L, 1, 150));

        assertThrows(BadRequestException.class, () -> factureService.addFacture(sansProduit));
        assertThrows(BadRequestException.class, () -> factureService.addFacture(quantiteNulle));
        assertThrows(BadRequestException.class, () -> factureService.addFacture(remiseTropGrande));
        verifyNoInteractions(produitRemote);
        verify(factureRepository, never()).save(any());
    }

    // ---------------------------------------------------------------
    // Fallback #35: invoice accepted EN_ATTENTE, completed later
    // ---------------------------------------------------------------

    private static DependencyUnavailableException unavailable(String service) {
        return new DependencyUnavailableException(service,
                FeignErrors.serviceUnavailable("http://" + service + "/x"));
    }

    @Test
    void produitServiceUnavailableAcceptsTheInvoiceEnAttenteWithoutAmounts() {
        saveReturnsItsArgument();
        fournisseurConnu();
        // lenient: the lines are a HashSet, line 2 may be priced first and the failure stops before line 1
        lenient().when(produitRemote.retrieveProduit(1L)).thenReturn(produit(1L, 10f));
        when(produitRemote.retrieveProduit(2L)).thenThrow(unavailable("produit-service"));
        DetailFacture l1 = ligne(1L, 3, 0);
        DetailFacture l2 = ligne(2L, 1, 0);
        Facture f = nouvelleFacture(l1, l2);

        Facture saved = factureService.addFacture(f);

        assertEquals(StatutFacture.EN_ATTENTE, saved.getStatut());
        assertTrue(saved.getMotifStatut().contains("produit-service"));
        assertEquals(0f, saved.getMontantFacture(), 0.001f, "never a partial or unverified amount");
        assertEquals(0f, l1.getPrixTotalDetail(), 0.001f, "partial pricing discarded");
        assertSame(saved, l2.getFacture(), "lines kept, to be priced later");
        verify(factureRepository).save(f);
    }

    @Test
    void fournisseurServiceUnavailableAcceptsTheInvoiceEnAttenteWithoutAmounts() {
        saveReturnsItsArgument();
        when(fournisseurRemote.retrieveFournisseur(FOURNISSEUR_ID)).thenThrow(unavailable("fournisseur-service"));
        Facture f = nouvelleFacture(ligne(1L, 2, 0));
        f.setMontantFacture(500f);

        Facture saved = factureService.addFacture(f);

        assertEquals(StatutFacture.EN_ATTENTE, saved.getStatut());
        assertTrue(saved.getMotifStatut().contains("fournisseur-service"));
        assertEquals(0f, saved.getMontantFacture(), 0.001f, "priced later, never the client's amount");
        verifyNoInteractions(produitRemote);   // the fournisseur is checked first
    }

    @Test
    void healthyDependenciesGiveAValidatedInvoice() {
        saveReturnsItsArgument();
        fournisseurConnu();
        when(produitRemote.retrieveProduit(1L)).thenReturn(produit(1L, 10f));

        Facture saved = factureService.addFacture(nouvelleFacture(ligne(1L, 1, 0)));

        assertEquals(StatutFacture.VALIDEE, saved.getStatut());
        assertNull(saved.getMotifStatut());
    }

    @Test
    void revalidationPricesThePendingInvoiceWhenTheDependencyIsBack() {
        Facture f = factureAvec(ligne(1L, 2, 10));
        f.setStatut(StatutFacture.EN_ATTENTE);
        f.setMotifStatut("produit-service indisponible");
        when(factureRepository.findById(5L)).thenReturn(Optional.of(f));
        when(produitRemote.retrieveProduit(1L)).thenReturn(produit(1L, 10f));

        assertEquals(StatutFacture.VALIDEE, factureService.revaliderFacture(5L));

        assertEquals(18f, f.getMontantFacture(), 0.001f);   // 2 x 10 - 10 %
        assertNull(f.getMotifStatut());
        verify(factureRepository).save(f);
    }

    @Test
    void revalidationRejectsThePendingInvoiceWhenAReferenceDoesNotExist() {
        Facture f = factureAvec(ligne(42L, 1, 0));
        f.setStatut(StatutFacture.EN_ATTENTE);
        when(factureRepository.findById(5L)).thenReturn(Optional.of(f));
        when(produitRemote.retrieveProduit(42L))
                .thenThrow(FeignErrors.notFound("http://produit-service/produit/retrieve-produit/42"));

        assertEquals(StatutFacture.REJETEE, factureService.revaliderFacture(5L));

        assertEquals("Produit 42 not found", f.getMotifStatut());
        verify(factureRepository).save(f);
    }

    @Test
    void revalidationLeavesThePendingInvoiceUnchangedWhileTheDependencyIsStillDown() {
        Facture f = factureAvec(ligne(1L, 1, 0));
        f.setStatut(StatutFacture.EN_ATTENTE);
        when(factureRepository.findById(5L)).thenReturn(Optional.of(f));
        when(produitRemote.retrieveProduit(1L)).thenThrow(unavailable("produit-service"));

        assertThrows(DependencyUnavailableException.class, () -> factureService.revaliderFacture(5L));

        assertEquals(StatutFacture.EN_ATTENTE, f.getStatut());
        verify(factureRepository, never()).save(any());
    }

    @Test
    void revalidationIgnoresAnInvoiceThatIsNoLongerPending() {
        Facture f = new Facture();   // no statut stored = created before #35 = VALIDEE
        when(factureRepository.findById(5L)).thenReturn(Optional.of(f));

        assertEquals(StatutFacture.VALIDEE, factureService.revaliderFacture(5L));
        verifyNoInteractions(produitRemote, fournisseurRemote);
        verify(factureRepository, never()).save(any());
    }

    @Test
    void assignOperateurKeepsA503WhenOperateurServiceIsUnavailable() {
        when(factureRepository.findById(2L)).thenReturn(Optional.of(new Facture()));
        when(operateurRemote.retrieveOperateur(1L)).thenThrow(unavailable("operateur-service"));

        assertThrows(DependencyUnavailableException.class, () -> factureService.assignOperateurToFacture(1L, 2L));
        verify(factureRepository, never()).save(any());
    }

    // ---------------------------------------------------------------
    // cancelFacture
    // ---------------------------------------------------------------

    @Test
    void cancelFactureArchivesExistingFacture() {
        Facture facture = new Facture();
        facture.setArchivee(false);
        when(factureRepository.findById(1L)).thenReturn(Optional.of(facture));

        factureService.cancelFacture(1L);

        assertTrue(facture.getArchivee());
        assertNotNull(facture.getDateDerniereModificationFacture());
        verify(factureRepository).save(facture);
    }

    @Test
    void cancelFactureFailsWith404AndSavesNothingWhenUnknown() {
        // The monolith saved a brand-new archived Facture here
        when(factureRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> factureService.cancelFacture(1L));
        verify(factureRepository, never()).save(any());
    }

    // ---------------------------------------------------------------
    // assignOperateurToFacture
    // ---------------------------------------------------------------

    @Test
    void assignOperateurStoresTheOperateurIdOnTheFacture() {
        Facture facture = new Facture();
        when(factureRepository.findById(2L)).thenReturn(Optional.of(facture));
        when(operateurRemote.retrieveOperateur(1L)).thenReturn(operateur(1L));

        factureService.assignOperateurToFacture(1L, 2L);

        assertEquals(1L, facture.getOperateurId());
        verify(factureRepository).save(facture);
    }

    @Test
    void assignOperateurFailsWith404WhenOperateurIsUnknown() {
        when(factureRepository.findById(2L)).thenReturn(Optional.of(new Facture()));
        when(operateurRemote.retrieveOperateur(9L))
                .thenThrow(FeignErrors.notFound("http://operateur-service/operateur/retrieve-operateur/9"));

        NotFoundException e = assertThrows(NotFoundException.class, () -> factureService.assignOperateurToFacture(9L, 2L));

        assertEquals("Operateur 9 not found", e.getMessage());
        verify(factureRepository, never()).save(any());
    }

    @Test
    void assignOperateurToUnknownFactureFailsWith404WithoutCallingOperateurService() {
        when(factureRepository.findById(9L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> factureService.assignOperateurToFacture(1L, 9L));
        verifyNoInteractions(operateurRemote);
    }

    // ---------------------------------------------------------------
    // getFacturesByFournisseur
    // ---------------------------------------------------------------

    @Test
    void getFacturesByFournisseurChecksTheFournisseurThenReadsLocalInvoices() {
        List<Facture> factures = Arrays.asList(new Facture(), new Facture());
        when(fournisseurRemote.retrieveFournisseur(1L)).thenReturn(fournisseur(1L));
        when(factureRepository.findByFournisseurId(1L)).thenReturn(factures);

        FacturesDuFournisseur result = factureService.getFacturesByFournisseur(1L);

        assertEquals(2, result.factures().size());
        assertTrue(result.fournisseurVerifie());
        verify(fournisseurRemote).retrieveFournisseur(1L);
    }

    @Test
    void getFacturesByFournisseurServesLocalInvoicesUnverifiedWhenFournisseurServiceIsUnavailable() {
        when(fournisseurRemote.retrieveFournisseur(1L)).thenThrow(unavailable("fournisseur-service"));
        when(factureRepository.findByFournisseurId(1L)).thenReturn(Arrays.asList(new Facture(), new Facture()));

        FacturesDuFournisseur result = factureService.getFacturesByFournisseur(1L);

        assertEquals(2, result.factures().size(), "degraded read: the local data is still served");
        assertFalse(result.fournisseurVerifie());
    }

    @Test
    void getFacturesByFournisseurFailsWith404WhenFournisseurIsUnknown() {
        // The monolith threw NullPointerException here
        when(fournisseurRemote.retrieveFournisseur(42L))
                .thenThrow(FeignErrors.notFound("http://fournisseur-service/fournisseur/retrieve-fournisseur/42"));

        assertThrows(NotFoundException.class, () -> factureService.getFacturesByFournisseur(42L));
        verify(factureRepository, never()).findByFournisseurId(any());
    }

    // ---------------------------------------------------------------
    // pourcentageRecouvrement
    // ---------------------------------------------------------------

    @Test
    void pourcentageRecouvrementComputesRatioOfRecouvrementOverFactures() {
        Date start = new Date(0L);
        Date end = new Date();
        when(factureRepository.getTotalFacturesEntreDeuxDates(start, end)).thenReturn(200f);
        when(reglementService.getChiffreAffaireEntreDeuxDate(start, end)).thenReturn(100f);

        assertEquals(50f, factureService.pourcentageRecouvrement(start, end), 0.001f);
    }

    @Test
    void pourcentageRecouvrementIsZeroWithoutFactures() {
        // The monolith returned NaN (division by zero), which is not valid JSON
        Date start = new Date(0L);
        Date end = new Date();
        when(factureRepository.getTotalFacturesEntreDeuxDates(start, end)).thenReturn(0f);
        when(reglementService.getChiffreAffaireEntreDeuxDate(start, end)).thenReturn(0f);

        assertEquals(0f, factureService.pourcentageRecouvrement(start, end), 0.001f);
    }

    @Test
    void addFactureWithANullLineListIsRefusedWith400() {
        Facture f = new Facture();
        f.setFournisseurId(FOURNISSEUR_ID);
        f.setDetailsFacture(null);

        assertThrows(BadRequestException.class, () -> factureService.addFacture(f));
        verifyNoInteractions(produitRemote, fournisseurRemote);
    }
}
