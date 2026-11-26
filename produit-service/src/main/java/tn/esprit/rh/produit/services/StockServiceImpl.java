package tn.esprit.rh.produit.services;

import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tn.esprit.rh.produit.entities.Stock;
import tn.esprit.rh.produit.repositories.StockRepository;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

@Service
@Log4j2
public class StockServiceImpl implements IStockService {

	@Autowired
	StockRepository stockRepository;


	@Override
	public List<Stock> retrieveAllStocks() {
		log.info("Fetching all stocks");
		List<Stock> stocks = (List<Stock>) stockRepository.findAll();
		for (Stock stock : stocks) {
			log.debug("Stock id={}, libelle={}, qte={}, qteMin={}",
					stock.getIdStock(), stock.getLibelleStock(), stock.getQte(), stock.getQteMin());
		}
		log.info("Retrieved {} stock(s)", stocks.size());
		return stocks;
	}

	@Override
	public Stock addStock(Stock s) {
		log.info("Adding stock: libelle={}", s.getLibelleStock());
		log.debug("Stock to save: qte={}, qteMin={}", s.getQte(), s.getQteMin());
		Stock saved = stockRepository.save(s);
		log.info("Stock added with id={}", saved == null ? null : saved.getIdStock());
		return saved;
	}

	@Override
	public void deleteStock(Long stockId) {
		log.info("Deleting stock id={}", stockId);
		stockRepository.deleteById(stockId);
		log.info("Stock id={} deleted", stockId);
	}

	@Override
	public Stock updateStock(Stock s) {
		log.info("Updating stock id={}", s.getIdStock());
		log.debug("New values: libelle={}, qte={}, qteMin={}", s.getLibelleStock(), s.getQte(), s.getQteMin());
		Stock saved = stockRepository.save(s);
		log.info("Stock id={} updated", s.getIdStock());
		return saved;
	}

	@Override
	public Stock retrieveStock(Long stockId) {
		long start = System.currentTimeMillis();
		log.info("Fetching stock id={}", stockId);
		Stock stock = stockRepository.findById(stockId).orElse(null);
		if (stock == null) {
			log.warn("No stock found with id={}", stockId);
		} else {
			log.debug("Found stock: libelle={}, qte={}", stock.getLibelleStock(), stock.getQte());
		}
		long elapsedTime = System.currentTimeMillis() - start;
		log.debug("retrieveStock execution time: {} ms", elapsedTime);

		return stock;
	}

	@Override
	public String retrieveStatusStock() {
		log.info("Checking stocks below their minimum quantity");
		SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS");
		Date now = new Date();
		String msgDate = sdf.format(now);
		String finalMessage = "";
		String newLine = System.getProperty("line.separator");
		List<Stock> stocksEnRouge = (List<Stock>) stockRepository.retrieveStatusStock();
		for (int i = 0; i < stocksEnRouge.size(); i++) {
			finalMessage = newLine + finalMessage + msgDate + newLine + ": le stock "
					+ stocksEnRouge.get(i).getLibelleStock() + " a une quantité de " + stocksEnRouge.get(i).getQte()
					+ " inférieur à la quantité minimale a ne pas dépasser de " + stocksEnRouge.get(i).getQteMin()
					+ newLine;

		}
		if (stocksEnRouge.isEmpty()) {
			log.info("All stocks are above their minimum quantity");
		} else {
			log.warn("{} stock(s) below minimum quantity:{}", stocksEnRouge.size(), finalMessage);
		}
		return finalMessage;
	}

}
