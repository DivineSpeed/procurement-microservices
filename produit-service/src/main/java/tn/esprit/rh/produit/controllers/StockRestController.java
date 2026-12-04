package tn.esprit.rh.produit.controllers;


import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import tn.esprit.rh.produit.dto.StockDTO;
import tn.esprit.rh.produit.dto.mapper.StockMapper;
import tn.esprit.rh.produit.entities.Stock;
import tn.esprit.rh.produit.services.IStockService;

import java.util.List;
import java.util.stream.Collectors;

@RestController
// same Rate Limiter as the produit endpoints: one limit for the whole service (#36)
@RateLimiter(name = TooManyRequestsHandler.INSTANCE)
@Tag(name = "Gestion des stocks")
@RequestMapping("/stock")
public class StockRestController {

	@Autowired
	IStockService stockService;

	// http://localhost:8091/stock/retrieve-all-stocks
	@GetMapping("/retrieve-all-stocks")
	public List<StockDTO> getStocks() {
		return stockService.retrieveAllStocks()
				.stream()
				.map(StockMapper::toDTO)
				.collect(Collectors.toList());
	}

	// http://localhost:8091/stock/retrieve-stock/8
	@GetMapping("/retrieve-stock/{stock-id}")
	public StockDTO retrieveStock(@PathVariable("stock-id") Long stockId) {
		return StockMapper.toDTO(stockService.retrieveStock(stockId));
	}

	// http://localhost:8091/stock/add-stock
	@PostMapping("/add-stock")
	public StockDTO addStock(@RequestBody StockDTO dto) {
		Stock saved = stockService.addStock(StockMapper.toEntity(dto));
		return StockMapper.toDTO(saved);
	}

	// http://localhost:8091/stock/remove-stock/{stock-id}
	@DeleteMapping("/remove-stock/{stock-id}")
	public void removeStock(@PathVariable("stock-id") Long stockId) {
		stockService.deleteStock(stockId);
	}

	// Loads the existing stock and copies only its scalar fields (the produits stay linked)
	// http://localhost:8091/stock/modify-stock
	@PutMapping("/modify-stock")
	public StockDTO modifyStock(@RequestBody StockDTO dto) {
		Long id = RestPreconditions.requireId(dto.getIdStock(), "idStock");
		Stock existing = RestPreconditions.requireFound(stockService.retrieveStock(id), "Stock", id);
		StockMapper.updateEntity(existing, dto);
		return StockMapper.toDTO(stockService.updateStock(existing));
	}

	/*
	 * Spring Scheduler : Comparer QteMin tolérée (à ne pa dépasser) avec
	 * Quantité du stock et afficher sur console la liste des produits inférieur
	 * au stock La fct schédulé doit obligatoirement etre sans paramètres et
	 * sans retour (void)
	 */
	// http://localhost:8091/stock/retrieveStatusStock
	// @Scheduled(fixedRate = 60000)
	// @Scheduled(fixedDelay = 60000)
	//@Scheduled(cron = "*/60 * * * * *")
	//@GetMapping("/retrieveStatusStock")
//	@ResponseBody
//	public void retrieveStatusStock() {
//		stockService.retrieveStatusStock();
//	}

}
