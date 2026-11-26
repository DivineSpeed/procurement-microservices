package tn.esprit.rh.achat.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.rh.achat.entities.Facture;
import tn.esprit.rh.achat.entities.Fournisseur;
import tn.esprit.rh.achat.entities.Operateur;
import tn.esprit.rh.achat.repositories.FactureRepository;
import tn.esprit.rh.achat.repositories.FournisseurRepository;
import tn.esprit.rh.achat.repositories.OperateurRepository;

import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FactureServiceImplMockitoTest {

    @Mock
    private FactureRepository factureRepository;

    @Mock
    private FournisseurRepository fournisseurRepository;

    @Mock
    private OperateurRepository operateurRepository;

    @Mock
    private ReglementServiceImpl reglementService;

    @InjectMocks
    private FactureServiceImpl factureService;

    @Test
    void retrieveAllFacturesReturnsRepositoryResults() {
        List<Facture> factures = Arrays.asList(new Facture(), new Facture());
        when(factureRepository.findAll()).thenReturn(factures);

        assertEquals(factures, factureService.retrieveAllFactures());
        verify(factureRepository).findAll();
    }

    @Test
    void addFactureSavesAndReturnsFacture() {
        Facture facture = new Facture();
        when(factureRepository.save(facture)).thenReturn(facture);

        assertSame(facture, factureService.addFacture(facture));
        verify(factureRepository).save(facture);
    }

    @Test
    void retrieveFactureReturnsFoundFacture() {
        Long id = 1L;
        Facture facture = new Facture();
        when(factureRepository.findById(id)).thenReturn(Optional.of(facture));

        assertSame(facture, factureService.retrieveFacture(id));
        verify(factureRepository).findById(id);
    }

    @Test
    void retrieveFactureReturnsNullWhenFactureDoesNotExist() {
        Long id = 1L;
        when(factureRepository.findById(id)).thenReturn(Optional.empty());

        assertNull(factureService.retrieveFacture(id));
        verify(factureRepository).findById(id);
    }

    @Test
    void cancelFactureArchivesExistingFacture() {
        Long id = 1L;
        Facture facture = new Facture();
        facture.setArchivee(false);
        when(factureRepository.findById(id)).thenReturn(Optional.of(facture));

        factureService.cancelFacture(id);

        assertTrue(facture.getArchivee());
        verify(factureRepository).save(facture);
        verify(factureRepository).updateFacture(id);
    }

    @Test
    void cancelFactureWithUnknownIdSavesNewArchivedFacture() {
        Long id = 1L;
        when(factureRepository.findById(id)).thenReturn(Optional.empty());

        factureService.cancelFacture(id);

        verify(factureRepository).save(any(Facture.class));
        verify(factureRepository).updateFacture(id);
    }

    @Test
    void assignOperateurToFactureAddsFactureToOperateurAndSaves() {
        Long idOperateur = 1L;
        Long idFacture = 2L;
        Facture facture = new Facture();
        Operateur operateur = new Operateur();
        operateur.setFactures(new HashSet<>());
        when(factureRepository.findById(idFacture)).thenReturn(Optional.of(facture));
        when(operateurRepository.findById(idOperateur)).thenReturn(Optional.of(operateur));

        factureService.assignOperateurToFacture(idOperateur, idFacture);

        assertTrue(operateur.getFactures().contains(facture));
        verify(operateurRepository).save(operateur);
    }

    @Test
    void pourcentageRecouvrementComputesRatioOfRecouvrementOverFactures() {
        Date start = new Date(0L);
        Date end = new Date();
        when(factureRepository.getTotalFacturesEntreDeuxDates(start, end)).thenReturn(200f);
        when(reglementService.getChiffreAffaireEntreDeuxDate(start, end)).thenReturn(100f);

        float pourcentage = factureService.pourcentageRecouvrement(start, end);

        assertEquals(50f, pourcentage, 0.001f);
        verify(factureRepository).getTotalFacturesEntreDeuxDates(start, end);
        verify(reglementService).getChiffreAffaireEntreDeuxDate(start, end);
    }

    @Test
    void getFacturesByFournisseurReturnsFournisseurFactures() {
        Long idFournisseur = 1L;
        Facture f1 = new Facture();
        Facture f2 = new Facture();
        Fournisseur fournisseur = new Fournisseur();
        fournisseur.setFactures(new HashSet<>(Arrays.asList(f1, f2)));
        when(fournisseurRepository.findById(idFournisseur)).thenReturn(Optional.of(fournisseur));

        List<Facture> result = factureService.getFacturesByFournisseur(idFournisseur);

        assertEquals(2, result.size());
        verify(fournisseurRepository).findById(idFournisseur);
    }
}