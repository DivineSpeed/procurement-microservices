package tn.esprit.rh.produit.dto.mapper;

import tn.esprit.rh.produit.dto.StockDTO;
import tn.esprit.rh.produit.entities.Stock;

public class StockMapper {

    private StockMapper() {}

    public static StockDTO toDTO(Stock stock) {
        if (stock == null) return null;
        StockDTO dto = new StockDTO();
        dto.setIdStock(stock.getIdStock());
        dto.setLibelleStock(stock.getLibelleStock());
        dto.setQte(stock.getQte());
        dto.setQteMin(stock.getQteMin());
        return dto;
    }

    public static Stock toEntity(StockDTO dto) {
        if (dto == null) return null;
        Stock stock = new Stock();
        stock.setIdStock(dto.getIdStock());
        updateEntity(stock, dto);
        return stock;
    }

    /** Copies the scalar fields onto an existing entity; the id and the produits relation are left untouched. */
    public static void updateEntity(Stock target, StockDTO dto) {
        target.setLibelleStock(dto.getLibelleStock());
        target.setQte(dto.getQte());
        target.setQteMin(dto.getQteMin());
    }
}
