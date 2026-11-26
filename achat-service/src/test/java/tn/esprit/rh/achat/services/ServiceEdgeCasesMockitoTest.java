package tn.esprit.rh.achat.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.rh.achat.entities.*;
import tn.esprit.rh.achat.repositories.*;

import java.util.Date;
import java.util.HashSet;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Edge cases of the services: missing entities, empty periods, repositories returning null.
 * These tests document the current behaviour (warn/error log, then NullPointerException where the
 * original code dereferences a missing entity).
 */
@ExtendWith(MockitoExtension.class)
class ServiceEdgeCasesMockitoTest {

    @Mock
    private FactureRepository factureRepository;
    @Mock
    private OperateurRepository operateurRepository;
    @Mock
    private DetailFactureRepository detailFactureRepository;
    @Mock
    private FournisseurRepository fournisseurRepository;
    @Mock
    private DetailFournisseurRepository detailFournisseurRepository;
    @Mock
    private ProduitRepository produitRepository;
    @Mock
    private StockRepository stockRepository;
    @Mock
    private CategorieProduitRepository categorieProduitRepository;
    @Mock
    private SecteurActiviteRepository secteurActiviteRepository;
    @Mock
    private ReglementServiceImpl reglementService;

    @InjectMocks
    private FactureServiceImpl factureService;
    @InjectMocks
    private ProduitServiceImpl produitService;
    @InjectMocks
    private StockServiceImpl stockService;
    @InjectMocks
    private FournisseurServiceImpl fournisseurService;

    // ---------------------------------------------------------------
    // FactureServiceImpl
    // ---------------------------------------------------------------

    @Test
    void addFactureReturnsNullWhenRepositoryReturnsNull() {
        Facture facture = new Facture();
        facture.setMontantFacture(100f);

        assertNull(factureService.addFacture(facture));
        verify(factureRepository).save(facture);
    }

    @Test
    void getFacturesByFournisseurFailsWhenFournisseurDoesNotExist() {
        when(fournisseurRepository.findById(42L)).thenReturn(Optional.empty());

        assertThrows(NullPointerException.class, () -> factureService.getFacturesByFournisseur(42L));
    }

    @Test
    void assignOperateurToMissingFactureStillSavesTheOperateur() {
        Operateur operateur = new Operateur();
        operateur.setFactures(new HashSet<>());
        when(factureRepository.findById(9L)).thenReturn(Optional.empty());
        when(operateurRepository.findById(1L)).thenReturn(Optional.of(operateur));

        factureService.assignOperateurToFacture(1L, 9L);

        verify(operateurRepository).save(operateur);
    }

    @Test
    void assignOperateurFailsWhenOperateurDoesNotExist() {
        when(factureRepository.findById(9L)).thenReturn(Optional.of(new Facture()));
        when(operateurRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(NullPointerException.class, () -> factureService.assignOperateurToFacture(1L, 9L));
        verify(operateurRepository, never()).save(any());
    }

    @Test
    void pourcentageRecouvrementIsUndefinedWithoutFactures() {
        Date start = new Date(0);
        Date end = new Date();
        when(factureRepository.getTotalFacturesEntreDeuxDates(start, end)).thenReturn(0f);
        when(reglementService.getChiffreAffaireEntreDeuxDate(start, end)).thenReturn(0f);

        assertTrue(Float.isNaN(factureService.pourcentageRecouvrement(start, end)));
    }

    // ---------------------------------------------------------------
    // ProduitServiceImpl.assignProduitToStock
    // ---------------------------------------------------------------

    @Test
    void assignProduitToStockFailsWhenProduitDoesNotExist() {
        when(produitRepository.findById(1L)).thenReturn(Optional.empty());
        when(stockRepository.findById(2L)).thenReturn(Optional.of(new Stock()));

        assertThrows(NullPointerException.class, () -> produitService.assignProduitToStock(1L, 2L));
        verify(produitRepository, never()).save(any());
    }

    @Test
    void assignProduitToMissingStockDetachesTheProduit() {
        Produit produit = new Produit();
        produit.setStock(new Stock());
        when(produitRepository.findById(1L)).thenReturn(Optional.of(produit));
        when(stockRepository.findById(2L)).thenReturn(Optional.empty());

        produitService.assignProduitToStock(1L, 2L);

        assertNull(produit.getStock());
        verify(produitRepository).save(produit);
    }

    // ---------------------------------------------------------------
    // StockServiceImpl
    // ---------------------------------------------------------------

    @Test
    void addStockReturnsNullWhenRepositoryReturnsNull() {
        Stock stock = new Stock();
        stock.setLibelleStock("Depot");

        assertNull(stockService.addStock(stock));
        verify(stockRepository).save(stock);
    }

    // ---------------------------------------------------------------
    // FournisseurServiceImpl.assignSecteurActiviteToFournisseur
    // ---------------------------------------------------------------

    @Test
    void assignMissingSecteurStillSavesTheFournisseur() {
        Fournisseur fournisseur = new Fournisseur();
        fournisseur.setSecteurActivites(new HashSet<>());
        when(fournisseurRepository.findById(1L)).thenReturn(Optional.of(fournisseur));
        when(secteurActiviteRepository.findById(5L)).thenReturn(Optional.empty());

        fournisseurService.assignSecteurActiviteToFournisseur(5L, 1L);

        verify(fournisseurRepository).save(fournisseur);
    }
}
