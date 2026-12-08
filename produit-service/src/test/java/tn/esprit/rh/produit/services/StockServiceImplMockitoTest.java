package tn.esprit.rh.produit.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.rh.produit.entities.Stock;
import tn.esprit.rh.produit.repositories.StockRepository;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StockServiceImplMockitoTest {

    @Mock
    private StockRepository stockRepository;

    @InjectMocks
    private StockServiceImpl stockService;

    // ---------------------------------------------------------------
    // retrieveAllStocks
    // ---------------------------------------------------------------

    @Test
    void retrieveAllStocksReturnsRepositoryResults() {
        List<Stock> stocks = Arrays.asList(new Stock(), new Stock());
        when(stockRepository.findAll()).thenReturn(stocks);

        assertEquals(stocks, stockService.retrieveAllStocks());
        verify(stockRepository).findAll();
    }

    // ---------------------------------------------------------------
    // addStock
    // ---------------------------------------------------------------

    @Test
    void addStockSavesAndReturnsStock() {
        Stock stock = new Stock("Matières premières", 100, 10);
        when(stockRepository.save(stock)).thenReturn(stock);

        assertSame(stock, stockService.addStock(stock));
        verify(stockRepository).save(stock);
    }

    // ---------------------------------------------------------------
    // deleteStock
    // ---------------------------------------------------------------

    @Test
    void deleteStockDeletesById() {
        Long id = 1L;

        stockService.deleteStock(id);

        verify(stockRepository).deleteById(id);
    }

    // ---------------------------------------------------------------
    // updateStock
    // ---------------------------------------------------------------

    @Test
    void updateStockSavesAndReturnsStock() {
        Stock stock = new Stock("Produits finis", 50, 5);
        when(stockRepository.save(stock)).thenReturn(stock);

        assertSame(stock, stockService.updateStock(stock));
        verify(stockRepository).save(stock);
    }

    // ---------------------------------------------------------------
    // retrieveStock
    // ---------------------------------------------------------------

    @Test
    void retrieveStockReturnsFoundStock() {
        Long id = 1L;
        Stock stock = new Stock("Emballages", 200, 20);
        when(stockRepository.findById(id)).thenReturn(Optional.of(stock));

        assertSame(stock, stockService.retrieveStock(id));
        verify(stockRepository).findById(id);
    }

    @Test
    void retrieveStockReturnsNullWhenStockDoesNotExist() {
        Long id = 99L;
        when(stockRepository.findById(id)).thenReturn(Optional.empty());

        assertNull(stockService.retrieveStock(id));
        verify(stockRepository).findById(id);
    }

    // ---------------------------------------------------------------
    // retrieveStatusStock
    // ---------------------------------------------------------------

    @Test
    void retrieveStatusStockReturnsFormattedMessageForStocksEnRouge() {
        Stock stockEnRouge = new Stock("Pièces détachées", 3, 10);
        when(stockRepository.retrieveStatusStock()).thenReturn(Collections.singletonList(stockEnRouge));

        String result = stockService.retrieveStatusStock();

        assertNotNull(result);
        assertTrue(result.contains("Pièces détachées"));
        assertTrue(result.contains("3"));
        assertTrue(result.contains("10"));
        verify(stockRepository).retrieveStatusStock();
    }

    @Test
    void retrieveStatusStockReturnsEmptyStringWhenNoStocksEnRouge() {
        when(stockRepository.retrieveStatusStock()).thenReturn(Collections.emptyList());

        String result = stockService.retrieveStatusStock();

        assertEquals("", result);
        verify(stockRepository).retrieveStatusStock();
    }

    // moved from ProduitServiceEdgeCasesMockitoTest (#61: the produit service it also tested was replaced by CQRS)
    @Test
    void addStockReturnsNullWhenRepositoryReturnsNull() {
        Stock stock = new Stock();
        stock.setLibelleStock("Depot");

        assertNull(stockService.addStock(stock));
        verify(stockRepository).save(stock);
    }
}
