package tn.esprit.rh.produit.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import tn.esprit.rh.produit.entities.Stock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@Import(StockServiceImpl.class)
@TestPropertySource(properties = {
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class StockServiceImplIntegrationTest {

    @Autowired
    private IStockService stockService;

    @BeforeEach
    void cleanDatabase() {
        stockService.retrieveAllStocks().forEach(stock ->
                stockService.deleteStock(stock.getIdStock()));
    }

    // ---------------------------------------------------------------
    // add + retrieve
    // ---------------------------------------------------------------

    @Test
    void addAndRetrieveStockUsesDatabase() {
        Stock saved = stockService.addStock(new Stock("Matières premières", 100, 10));

        assertNotNull(saved.getIdStock());
        Stock retrieved = stockService.retrieveStock(saved.getIdStock());
        assertEquals("Matières premières", retrieved.getLibelleStock());
        assertEquals(100, retrieved.getQte());
        assertEquals(10, retrieved.getQteMin());
    }

    // ---------------------------------------------------------------
    // retrieveAllStocks
    // ---------------------------------------------------------------

    @Test
    void retrieveAllStocksReturnsPersistedStocks() {
        stockService.addStock(new Stock("Stock A", 50, 5));
        stockService.addStock(new Stock("Stock B", 200, 20));

        List<Stock> stocks = stockService.retrieveAllStocks();

        assertEquals(2, stocks.size());
    }

    // ---------------------------------------------------------------
    // update + delete
    // ---------------------------------------------------------------

    @Test
    void updateAndDeleteStockUseDatabase() {
        Stock stock = stockService.addStock(new Stock("Produits finis", 80, 8));
        stock.setLibelleStock("Produits finis révisés");
        stockService.updateStock(stock);

        assertEquals("Produits finis révisés",
                stockService.retrieveStock(stock.getIdStock()).getLibelleStock());

        stockService.deleteStock(stock.getIdStock());

        assertNull(stockService.retrieveStock(stock.getIdStock()));
    }

    // ---------------------------------------------------------------
    // retrieveStatusStock — stocks en rouge (qte < qteMin)
    // ---------------------------------------------------------------

    @Test
    void retrieveStatusStockIncludesStocksWhereQteIsLessThanQteMin() {
        // qte (3) < qteMin (10) → en rouge
        stockService.addStock(new Stock("Pièces détachées", 3, 10));
        // qte (50) >= qteMin (5) → pas en rouge
        stockService.addStock(new Stock("Consommables", 50, 5));

        String status = stockService.retrieveStatusStock();

        assertTrue(status.contains("Pièces détachées"),
                "Le stock en rouge doit apparaître dans le statut");
        assertFalse(status.contains("Consommables"),
                "Le stock normal ne doit pas apparaître dans le statut");
    }

    @Test
    void retrieveStatusStockReturnsEmptyStringWhenNoStocksEnRouge() {
        stockService.addStock(new Stock("Produits abondants", 500, 10));

        String status = stockService.retrieveStatusStock();

        assertEquals("", status);
    }
}
