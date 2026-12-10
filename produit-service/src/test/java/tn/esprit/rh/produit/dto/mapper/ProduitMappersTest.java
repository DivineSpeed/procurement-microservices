package tn.esprit.rh.produit.dto.mapper;

import org.junit.jupiter.api.Test;
import tn.esprit.rh.produit.dto.CategorieProduitDTO;
import tn.esprit.rh.produit.dto.ProduitDTO;
import tn.esprit.rh.produit.dto.StockDTO;
import tn.esprit.rh.produit.entities.CategorieProduit;
import tn.esprit.rh.produit.entities.Produit;
import tn.esprit.rh.produit.entities.Stock;

import java.util.Collections;
import java.util.Date;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure unit tests (no Spring) of the produit-service mappers (from the monolith's DtoMappersTest).
 * #61: ProduitMapper only maps read model -> DTO now (the DTO -> entity cases became command/projection tests).
 */
class ProduitMappersTest {

    @Test
    void mappersReturnNullForNullInput() {
        assertNull(ProduitMapper.toDTO(null));
        assertNull(CategorieProduitMapper.toDTO(null));
        assertNull(CategorieProduitMapper.toEntity(null));
        assertNull(StockMapper.toDTO(null));
        assertNull(StockMapper.toEntity(null));
    }

    @Test
    void produitToDtoCopiesTheReadModelFields() {
        Produit produit = new Produit();
        produit.setIdProduit(1L);
        produit.setCodeProduit("P001");
        produit.setLibelleProduit("Clavier");
        produit.setPrix(80f);

        ProduitDTO dto = ProduitMapper.toDTO(produit);

        assertEquals(1L, dto.getIdProduit());
        assertEquals("P001", dto.getCodeProduit());
        assertEquals("Clavier", dto.getLibelleProduit());
        assertEquals(80f, dto.getPrix(), 0.001f);
    }

    @Test
    void produitToDtoExposesItsStockAndCategorie() {
        Stock stock = new Stock();
        stock.setIdStock(6L);
        stock.setLibelleStock("Depot");
        CategorieProduit categorie = new CategorieProduit();
        categorie.setIdCategorieProduit(3L);
        categorie.setLibelleCategorie("Informatique");
        Produit produit = new Produit();
        produit.setStock(stock);
        produit.setCategorieProduit(categorie);

        ProduitDTO dto = ProduitMapper.toDTO(produit);

        assertEquals(6L, dto.getIdStock());
        assertEquals("Depot", dto.getLibelleStock());
        assertEquals(3L, dto.getIdCategorieProduit());
        assertEquals("Informatique", dto.getLibelleCategorie());
    }

    @Test
    void produitToDtoWithoutStockOrCategorieLeavesThemEmpty() {
        ProduitDTO dto = ProduitMapper.toDTO(new Produit());

        assertNull(dto.getIdStock());
        assertNull(dto.getLibelleStock());
        assertNull(dto.getIdCategorieProduit());
        assertNull(dto.getLibelleCategorie());
    }

    @Test
    void produitToDtoExposesTheDates() {
        Date created = new Date();
        Produit produit = new Produit();
        produit.setDateCreation(created);
        produit.setDateDerniereModification(created);

        ProduitDTO dto = ProduitMapper.toDTO(produit);

        assertEquals(created, dto.getDateCreation());
        assertEquals(created, dto.getDateDerniereModification());
    }

    @Test
    void categorieAndStockRoundTripKeepScalarFields() {
        CategorieProduitDTO c = CategorieProduitMapper.toDTO(CategorieProduitMapper.toEntity(new CategorieProduitDTO(3L, "C1", "Info")));
        assertEquals(3L, c.getIdCategorieProduit());
        assertEquals("C1", c.getCodeCategorie());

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
        assertEquals("Informatique", CategorieProduitMapper.toDTO(existing).getLibelleCategorie());
    }

    @Test
    void stockUpdateEntityKeepsProduits() {
        Stock existing = new Stock();
        existing.setIdStock(6L);
        existing.setProduits(new HashSet<>(Collections.singleton(new Produit())));

        StockMapper.updateEntity(existing, new StockDTO(6L, "Accessoires", 50, 5));

        assertEquals(1, existing.getProduits().size());
        assertEquals("Accessoires", existing.getLibelleStock());
        assertEquals(5, StockMapper.toDTO(existing).getQteMin());
    }
}
