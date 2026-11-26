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

/** Pure unit tests (no Spring) of the produit-service mappers (from the monolith's DtoMappersTest). */
class ProduitMappersTest {

    @Test
    void mappersReturnNullForNullInput() {
        assertNull(ProduitMapper.toDTO(null));
        assertNull(ProduitMapper.toEntity(null));
        assertNull(CategorieProduitMapper.toDTO(null));
        assertNull(CategorieProduitMapper.toEntity(null));
        assertNull(StockMapper.toDTO(null));
        assertNull(StockMapper.toEntity(null));
    }

    @Test
    void produitRoundTripKeepsEditableFields() {
        ProduitDTO back = ProduitMapper.toDTO(ProduitMapper.toEntity(new ProduitDTO(1L, "P001", "Clavier", 80f, null, null)));

        assertEquals(1L, back.getIdProduit());
        assertEquals("P001", back.getCodeProduit());
        assertEquals("Clavier", back.getLibelleProduit());
        assertEquals(80f, back.getPrix(), 0.001f);
    }

    @Test
    void produitDatesAreNotTakenFromTheClient() {
        Date clientDate = new Date(0);

        Produit entity = ProduitMapper.toEntity(new ProduitDTO(1L, "P001", "Clavier", 80f, clientDate, clientDate));

        assertNull(entity.getDateCreation(), "dateCreation is set by the service, not by the client");
        assertNull(entity.getDateDerniereModification());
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
    void produitUpdateEntityKeepsIdStockCategorieAndDates() {
        Date created = new Date(1000);
        Stock stock = new Stock();
        CategorieProduit categorie = new CategorieProduit();
        Produit existing = new Produit();
        existing.setIdProduit(5L);
        existing.setStock(stock);
        existing.setCategorieProduit(categorie);
        existing.setDateCreation(created);

        ProduitMapper.updateEntity(existing, new ProduitDTO(99L, "P002", "Souris", 40f, null, null));

        assertEquals(5L, existing.getIdProduit(), "the id comes from the loaded entity, not the DTO");
        assertSame(stock, existing.getStock());
        assertSame(categorie, existing.getCategorieProduit());
        assertEquals(created, existing.getDateCreation(), "a modify without dates no longer erases dateCreation");
        assertEquals("Souris", existing.getLibelleProduit());
        assertEquals(40f, existing.getPrix(), 0.001f);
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
