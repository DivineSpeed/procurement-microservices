package tn.esprit.rh.achat.dto.mapper;

import org.junit.jupiter.api.Test;
import tn.esprit.rh.achat.dto.*;
import tn.esprit.rh.achat.entities.*;

import java.util.Collections;
import java.util.Date;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

/** Pure unit tests (no Spring): mapping in both directions and the relation-preserving updateEntity. */
class DtoMappersTest {

    // ---------------------------------------------------------------
    // null handling
    // ---------------------------------------------------------------

    @Test
    void mappersReturnNullForNullInput() {
        assertNull(ProduitMapper.toDTO(null));
        assertNull(ProduitMapper.toEntity(null));
        assertNull(CategorieProduitMapper.toDTO(null));
        assertNull(CategorieProduitMapper.toEntity(null));
        assertNull(FactureMapper.toDTO(null));
        assertNull(FactureMapper.toEntity(null));
        assertNull(FournisseurMapper.toDTO(null));
        assertNull(FournisseurMapper.toEntity(null));
        assertNull(OperateurMapper.toDTO(null));
        assertNull(OperateurMapper.toEntity(null));
        assertNull(ReglementMapper.toDTO(null));
        assertNull(ReglementMapper.toEntity(null));
        assertNull(SecteurActiviteMapper.toDTO(null));
        assertNull(SecteurActiviteMapper.toEntity(null));
        assertNull(StockMapper.toDTO(null));
        assertNull(StockMapper.toEntity(null));
    }

    // ---------------------------------------------------------------
    // Produit
    // ---------------------------------------------------------------

    @Test
    void produitRoundTripKeepsScalarFields() {
        Date now = new Date();
        ProduitDTO dto = new ProduitDTO(1L, "P001", "Clavier", 80f, now, now);

        ProduitDTO back = ProduitMapper.toDTO(ProduitMapper.toEntity(dto));

        assertEquals(1L, back.getIdProduit());
        assertEquals("P001", back.getCodeProduit());
        assertEquals("Clavier", back.getLibelleProduit());
        assertEquals(80f, back.getPrix(), 0.001f);
        assertEquals(now, back.getDateCreation());
        assertEquals(now, back.getDateDerniereModification());
    }

    @Test
    void produitUpdateEntityKeepsIdStockAndCategorie() {
        Stock stock = new Stock();
        CategorieProduit categorie = new CategorieProduit();
        Produit existing = new Produit();
        existing.setIdProduit(5L);
        existing.setStock(stock);
        existing.setCategorieProduit(categorie);

        ProduitMapper.updateEntity(existing, new ProduitDTO(99L, "P002", "Souris", 40f, null, null));

        assertEquals(5L, existing.getIdProduit(), "the id comes from the loaded entity, not the DTO");
        assertSame(stock, existing.getStock());
        assertSame(categorie, existing.getCategorieProduit());
        assertEquals("Souris", existing.getLibelleProduit());
        assertEquals(40f, existing.getPrix(), 0.001f);
    }

    // ---------------------------------------------------------------
    // CategorieProduit / SecteurActivite / Stock
    // ---------------------------------------------------------------

    @Test
    void categorieSecteurAndStockRoundTripKeepScalarFields() {
        CategorieProduitDTO c = CategorieProduitMapper.toDTO(CategorieProduitMapper.toEntity(new CategorieProduitDTO(3L, "C1", "Info")));
        assertEquals(3L, c.getIdCategorieProduit());
        assertEquals("C1", c.getCodeCategorie());

        SecteurActiviteDTO s = SecteurActiviteMapper.toDTO(SecteurActiviteMapper.toEntity(new SecteurActiviteDTO(4L, "S1", "Industrie")));
        assertEquals(4L, s.getIdSecteurActivite());
        assertEquals("Industrie", s.getLibelleSecteurActivite());

        StockDTO st = StockMapper.toDTO(StockMapper.toEntity(new StockDTO(6L, "Depot", 50, 5)));
        assertEquals(6L, st.getIdStock());
        assertEquals(50, st.getQte());
        assertEquals(5, st.getQteMin());
    }

    @Test
    void categorieProduitUpdateEntityKeepsProduits() {
        CategorieProduit existing = new CategorieProduit();
        existing.setIdCategorieProduit(3L);
        existing.setProduits(new HashSet<>(Collections.singleton(new Produit())));

        CategorieProduitMapper.updateEntity(existing, new CategorieProduitDTO(3L, "C1", "Informatique"));

        assertEquals(1, existing.getProduits().size());
        assertEquals("C1", existing.getCodeCategorie());
        assertEquals("Informatique", existing.getLibelleCategorie());
        assertEquals("Informatique", CategorieProduitMapper.toDTO(existing).getLibelleCategorie());
    }

    @Test
    void secteurActiviteUpdateEntityKeepsFournisseurs() {
        SecteurActivite existing = new SecteurActivite();
        existing.setIdSecteurActivite(4L);
        existing.setFournisseurs(new HashSet<>(Collections.singleton(new Fournisseur())));

        SecteurActiviteMapper.updateEntity(existing, new SecteurActiviteDTO(4L, "S1", "Industrie"));

        assertEquals(1, existing.getFournisseurs().size());
        assertEquals("S1", existing.getCodeSecteurActivite());
        assertEquals("Industrie", SecteurActiviteMapper.toDTO(existing).getLibelleSecteurActivite());
    }

    @Test
    void stockUpdateEntityKeepsProduits() {
        Stock existing = new Stock();
        existing.setIdStock(6L);
        existing.setProduits(new HashSet<>(Collections.singleton(new Produit())));

        StockMapper.updateEntity(existing, new StockDTO(6L, "Accessoires", 50, 5));

        assertEquals(1, existing.getProduits().size());
        assertEquals("Accessoires", existing.getLibelleStock());
        assertEquals(50, existing.getQte());
        assertEquals(5, StockMapper.toDTO(existing).getQteMin());
    }

    // ---------------------------------------------------------------
    // Fournisseur (flattened DetailFournisseur)
    // ---------------------------------------------------------------

    @Test
    void fournisseurUpdateEntityKeepsDetailIdDateAndSecteurs() {
        Date debut = new Date();
        DetailFournisseur detail = new DetailFournisseur();
        detail.setIdDetailFournisseur(10L);
        detail.setDateDebutCollaboration(debut);
        detail.setEmail("old@mail.tn");
        Fournisseur existing = new Fournisseur();
        existing.setIdFournisseur(7L);
        existing.setDetailFournisseur(detail);
        existing.setSecteurActivites(new HashSet<>(Collections.singleton(new SecteurActivite())));

        FournisseurDTO dto = new FournisseurDTO(7L, "F1", "Fournisseur 1", CategorieFournisseur.CONVENTIONNE,
                "new@mail.tn", "Tunis", "M123");
        FournisseurMapper.updateEntity(existing, dto);

        assertSame(detail, existing.getDetailFournisseur(), "the existing detail is updated in place");
        assertEquals(10L, existing.getDetailFournisseur().getIdDetailFournisseur());
        assertEquals(debut, existing.getDetailFournisseur().getDateDebutCollaboration());
        assertEquals("new@mail.tn", existing.getDetailFournisseur().getEmail());
        assertEquals("Tunis", existing.getDetailFournisseur().getAdresse());
        assertEquals(1, existing.getSecteurActivites().size());
        assertEquals(CategorieFournisseur.CONVENTIONNE, existing.getCategorieFournisseur());
    }

    @Test
    void fournisseurApplyDetailCreatesDetailWhenMissing() {
        Fournisseur fournisseur = new Fournisseur();
        FournisseurDTO dto = new FournisseurDTO(null, "F2", "F", CategorieFournisseur.ORDINAIRE, "a@b.tn", null, null);

        FournisseurMapper.applyDetail(fournisseur, dto);

        assertNotNull(fournisseur.getDetailFournisseur());
        assertEquals("a@b.tn", fournisseur.getDetailFournisseur().getEmail());
    }

    @Test
    void fournisseurToDtoFlattensDetailAndHasDetail() {
        Fournisseur fournisseur = FournisseurMapper.toEntity(
                new FournisseurDTO(8L, "F3", "F", CategorieFournisseur.ORDINAIRE, "x@y.tn", "Sfax", "M9"));

        FournisseurDTO dto = FournisseurMapper.toDTO(fournisseur);

        assertEquals("x@y.tn", dto.getEmail());
        assertEquals("Sfax", dto.getAdresse());
        assertEquals("M9", dto.getMatricule());
        assertTrue(FournisseurMapper.hasDetail(dto));
        assertFalse(FournisseurMapper.hasDetail(new FournisseurDTO()));
        // Any single detail field is enough
        assertTrue(FournisseurMapper.hasDetail(new FournisseurDTO(null, null, null, null, null, "Tunis", null)));
        assertTrue(FournisseurMapper.hasDetail(new FournisseurDTO(null, null, null, null, null, null, "M1")));
        assertNull(FournisseurMapper.toDTO(new Fournisseur()).getEmail(), "no detail: detail fields stay null");
    }

    // ---------------------------------------------------------------
    // Operateur (password never returned)
    // ---------------------------------------------------------------

    @Test
    void operateurUpdateEntityKeepsFacturesAndPasswordWhenNotProvided() {
        Operateur existing = new Operateur();
        existing.setIdOperateur(2L);
        existing.setPassword("secret");
        existing.setFactures(new HashSet<>(Collections.singleton(new Facture())));

        OperateurMapper.updateEntity(existing, new OperateurRequestDTO(2L, "Salhi", "Ahmed", null));

        assertEquals("secret", existing.getPassword());
        assertEquals(1, existing.getFactures().size());
        assertEquals("Salhi", existing.getNom());
        assertEquals("Ahmed", existing.getPrenom());
    }

    @Test
    void operateurUpdateEntityChangesPasswordWhenProvided() {
        Operateur existing = new Operateur();
        existing.setPassword("old");

        OperateurMapper.updateEntity(existing, new OperateurRequestDTO(2L, "N", "P", "new"));

        assertEquals("new", existing.getPassword());
    }

    @Test
    void operateurToEntityCarriesPasswordAndToDtoExposesNameOnly() {
        Operateur entity = OperateurMapper.toEntity(new OperateurRequestDTO(1L, "Nom", "Prenom", "pwd"));
        assertEquals("pwd", entity.getPassword());

        OperateurDTO dto = OperateurMapper.toDTO(entity);
        assertEquals(1L, dto.getIdOperateur());
        assertEquals("Nom", dto.getNom());
        assertEquals("Prenom", dto.getPrenom());
    }

    // ---------------------------------------------------------------
    // Facture / Reglement
    // ---------------------------------------------------------------

    @Test
    void factureRoundTripKeepsScalarFields() {
        Date now = new Date();
        FactureDTO dto = new FactureDTO(1L, 10f, 100f, now, now, false);

        FactureDTO back = FactureMapper.toDTO(FactureMapper.toEntity(dto));

        assertEquals(1L, back.getIdFacture());
        assertEquals(10f, back.getMontantRemise(), 0.001f);
        assertEquals(100f, back.getMontantFacture(), 0.001f);
        assertEquals(now, back.getDateCreationFacture());
        assertEquals(false, back.getArchivee());
    }

    @Test
    void reglementMapsFactureById() {
        ReglementDTO dto = new ReglementDTO(1L, 50f, 25f, false, new Date(), 9L);

        Reglement entity = ReglementMapper.toEntity(dto);
        assertEquals(9L, entity.getFacture().getIdFacture());

        ReglementDTO back = ReglementMapper.toDTO(entity);
        assertEquals(9L, back.getFactureId());
        assertEquals(50f, back.getMontantPaye(), 0.001f);

        ReglementDTO withoutFacture = new ReglementDTO(2L, 1f, 0f, true, null, null);
        assertNull(ReglementMapper.toEntity(withoutFacture).getFacture());
        assertNull(ReglementMapper.toDTO(ReglementMapper.toEntity(withoutFacture)).getFactureId());
    }
}
