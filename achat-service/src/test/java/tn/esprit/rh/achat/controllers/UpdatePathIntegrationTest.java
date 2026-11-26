package tn.esprit.rh.achat.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import tn.esprit.rh.achat.dto.FournisseurDTO;
import tn.esprit.rh.achat.dto.OperateurRequestDTO;
import tn.esprit.rh.achat.dto.ProduitDTO;
import tn.esprit.rh.achat.entities.*;
import tn.esprit.rh.achat.repositories.*;
import tn.esprit.rh.achat.services.FournisseurServiceImpl;
import tn.esprit.rh.achat.services.OperateurServiceImpl;
import tn.esprit.rh.achat.services.ProduitServiceImpl;

import java.util.Collections;
import java.util.Date;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Database-level proof that the modify-* endpoints keep the owning-side relations:
 * each test saves, calls the controller, flushes, clears the persistence context and reloads from H2.
 */
@DataJpaTest
@Import({ProduitServiceImpl.class, OperateurServiceImpl.class, FournisseurServiceImpl.class,
        ProduitRestController.class, OperateurController.class, FournisseurRestController.class})
@TestPropertySource(properties = {
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class UpdatePathIntegrationTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private ProduitRestController produitController;
    @Autowired
    private OperateurController operateurController;
    @Autowired
    private FournisseurRestController fournisseurController;

    @Autowired
    private ProduitRepository produitRepository;
    @Autowired
    private StockRepository stockRepository;
    @Autowired
    private CategorieProduitRepository categorieProduitRepository;
    @Autowired
    private OperateurRepository operateurRepository;
    @Autowired
    private FactureRepository factureRepository;
    @Autowired
    private FournisseurRepository fournisseurRepository;
    @Autowired
    private SecteurActiviteRepository secteurActiviteRepository;

    /** Writes pending changes to H2 and forgets every loaded entity, so the next read hits the database. */
    private void flushAndClear() {
        em.flush();
        em.clear();
    }

    // ---------------------------------------------------------------
    // Produit: stock + categorieProduit (ManyToOne, owning side)
    // ---------------------------------------------------------------

    @Test
    void modifyProduitKeepsStockAndCategorieInDatabase() {
        Stock stock = new Stock();
        stock.setLibelleStock("Depot central");
        stock.setQte(100);
        stock.setQteMin(10);
        stock = stockRepository.save(stock);
        CategorieProduit categorie = new CategorieProduit();
        categorie.setCodeCategorie("C1");
        categorie.setLibelleCategorie("Informatique");
        categorie = categorieProduitRepository.save(categorie);
        Produit produit = new Produit();
        produit.setCodeProduit("P1");
        produit.setLibelleProduit("Ecran");
        produit.setPrix(300f);
        produit.setStock(stock);
        produit.setCategorieProduit(categorie);
        produit = produitRepository.save(produit);
        flushAndClear();

        produitController.modifyProduit(new ProduitDTO(produit.getIdProduit(), "P1", "Ecran 27 pouces", 350f, new Date(), new Date()));
        flushAndClear();

        Produit reloaded = produitRepository.findById(produit.getIdProduit()).orElseThrow(AssertionError::new);
        assertEquals("Ecran 27 pouces", reloaded.getLibelleProduit());
        assertEquals(350f, reloaded.getPrix(), 0.01f);
        assertNotNull(reloaded.getStock(), "stock link must survive the update");
        assertEquals(stock.getIdStock(), reloaded.getStock().getIdStock());
        assertNotNull(reloaded.getCategorieProduit(), "categorie link must survive the update");
        assertEquals(categorie.getIdCategorieProduit(), reloaded.getCategorieProduit().getIdCategorieProduit());
    }

    // ---------------------------------------------------------------
    // Operateur: factures (unidirectional OneToMany = join table)
    // ---------------------------------------------------------------

    @Test
    void modifyOperateurKeepsFacturesAndPasswordInDatabase() {
        Facture facture = new Facture();
        facture.setMontantFacture(120f);
        facture.setArchivee(false);
        facture = factureRepository.save(facture);
        Operateur operateur = new Operateur();
        operateur.setNom("Salhi");
        operateur.setPrenom("Ahmed");
        operateur.setPassword("pwd");
        operateur.setFactures(new HashSet<>(Collections.singleton(facture)));
        operateur = operateurRepository.save(operateur);
        flushAndClear();

        operateurController.modifyOperateur(new OperateurRequestDTO(operateur.getIdOperateur(), "Ben Salah", "Ahmed", null));
        flushAndClear();

        Operateur reloaded = operateurRepository.findById(operateur.getIdOperateur()).orElseThrow(AssertionError::new);
        assertEquals("Ben Salah", reloaded.getNom());
        assertEquals("pwd", reloaded.getPassword(), "password unchanged when not provided");
        assertEquals(1, reloaded.getFactures().size(), "join table rows must survive the update");
        assertEquals(facture.getIdFacture(), reloaded.getFactures().iterator().next().getIdFacture());
    }

    // ---------------------------------------------------------------
    // Fournisseur: secteurActivites (ManyToMany owning side) + DetailFournisseur (OneToOne)
    // ---------------------------------------------------------------

    @Test
    void modifyFournisseurKeepsSecteursAndDetailIdInDatabase() {
        SecteurActivite secteur = new SecteurActivite();
        secteur.setCodeSecteurActivite("S1");
        secteur.setLibelleSecteurActivite("Industrie");
        secteur = secteurActiviteRepository.save(secteur);
        FournisseurDTO created = fournisseurController.addFournisseur(
                new FournisseurDTO(null, "F1", "Fournisseur 1", CategorieFournisseur.ORDINAIRE, "old@f1.tn", "Tunis", "M1"));
        Fournisseur fournisseur = fournisseurRepository.findById(created.getIdFournisseur()).orElseThrow(AssertionError::new);
        fournisseur.setSecteurActivites(new HashSet<>(Collections.singleton(secteur)));
        fournisseurRepository.save(fournisseur);
        flushAndClear();
        Fournisseur before = fournisseurRepository.findById(created.getIdFournisseur()).orElseThrow(AssertionError::new);
        Long detailId = before.getDetailFournisseur().getIdDetailFournisseur();
        Date dateDebut = before.getDetailFournisseur().getDateDebutCollaboration();
        flushAndClear();

        fournisseurController.modifyFournisseur(new FournisseurDTO(created.getIdFournisseur(), "F1", "Fournisseur Un",
                CategorieFournisseur.CONVENTIONNE, "new@f1.tn", "Sfax", "M1"));
        flushAndClear();

        Fournisseur reloaded = fournisseurRepository.findById(created.getIdFournisseur()).orElseThrow(AssertionError::new);
        assertEquals("Fournisseur Un", reloaded.getLibelle());
        assertEquals(CategorieFournisseur.CONVENTIONNE, reloaded.getCategorieFournisseur());
        assertEquals(1, reloaded.getSecteurActivites().size(), "secteurs must survive the update");
        assertEquals(detailId, reloaded.getDetailFournisseur().getIdDetailFournisseur(), "same DetailFournisseur row");
        assertEquals(dateDebut, reloaded.getDetailFournisseur().getDateDebutCollaboration(),
                "collaboration start date unchanged");
        assertEquals("new@f1.tn", reloaded.getDetailFournisseur().getEmail());
        assertEquals("Sfax", reloaded.getDetailFournisseur().getAdresse());
    }

    @Test
    void addFournisseurPersistsDetailFieldsAndCollaborationDate() {
        FournisseurDTO created = fournisseurController.addFournisseur(
                new FournisseurDTO(null, "F2", "Fournisseur 2", CategorieFournisseur.ORDINAIRE, "contact@f2.tn", "Sousse", "M2"));
        flushAndClear();

        Fournisseur reloaded = fournisseurRepository.findById(created.getIdFournisseur()).orElseThrow(AssertionError::new);
        assertNotNull(reloaded.getDetailFournisseur());
        assertEquals("contact@f2.tn", reloaded.getDetailFournisseur().getEmail());
        assertEquals("Sousse", reloaded.getDetailFournisseur().getAdresse());
        assertEquals("M2", reloaded.getDetailFournisseur().getMatricule());
        assertNotNull(reloaded.getDetailFournisseur().getDateDebutCollaboration());
    }
}
