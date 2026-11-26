package tn.esprit.rh.facture.dto.mapper;

import org.junit.jupiter.api.Test;
import tn.esprit.rh.facture.dto.DetailFactureDTO;
import tn.esprit.rh.facture.dto.FactureDTO;
import tn.esprit.rh.facture.dto.ReglementDTO;
import tn.esprit.rh.facture.entities.DetailFacture;
import tn.esprit.rh.facture.entities.Facture;
import tn.esprit.rh.facture.entities.Reglement;

import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Facture / Reglement mappers (from the monolith's DtoMappersTest) + the new references by id and the lines. */
class FactureMappersTest {

    private static DetailFactureDTO ligneDto(Long produitId, Integer qte, Integer remise) {
        DetailFactureDTO l = new DetailFactureDTO();
        l.setProduitId(produitId);
        l.setQteCommandee(qte);
        l.setPourcentageRemise(remise);
        l.setPrixTotalDetail(999f);   // sent by a client: must not be trusted
        l.setMontantRemise(999f);
        return l;
    }

    @Test
    void factureToEntityKeepsAmountsAndReferencesButNotDates() {
        FactureDTO dto = new FactureDTO();
        dto.setIdFacture(1L);
        dto.setMontantRemise(10f);
        dto.setMontantFacture(100f);
        dto.setDateCreationFacture(new Date());
        dto.setArchivee(true);
        dto.setFournisseurId(3L);
        dto.setOperateurId(4L);

        Facture entity = FactureMapper.toEntity(dto);

        assertEquals(1L, entity.getIdFacture());
        assertEquals(10f, entity.getMontantRemise(), 0.001f);
        assertEquals(100f, entity.getMontantFacture(), 0.001f);
        assertEquals(3L, entity.getFournisseurId());
        assertEquals(4L, entity.getOperateurId());
        assertNull(entity.getDateCreationFacture(), "dates are set by the server");
        assertNull(entity.getArchivee(), "archivee is set by the server");
        assertTrue(entity.getDetailsFacture().isEmpty());
    }

    @Test
    void factureLinesKeepOnlyTheRequestFieldsAndPointToTheirFacture() {
        FactureDTO dto = new FactureDTO();
        dto.setDetailsFacture(Arrays.asList(ligneDto(1L, 2, 10), ligneDto(2L, 1, null)));

        Facture entity = FactureMapper.toEntity(dto);

        assertEquals(2, entity.getDetailsFacture().size());
        for (DetailFacture d : entity.getDetailsFacture()) {
            assertSame(entity, d.getFacture());
            assertEquals(0f, d.getPrixTotalDetail(), 0.001f, "line amounts are computed by the server");
            assertEquals(0f, d.getMontantRemise(), 0.001f);
        }
    }

    @Test
    void factureToDtoExposesReferencesAndLinesSortedById() {
        Facture f = new Facture();
        f.setIdFacture(5L);
        f.setFournisseurId(3L);
        f.setOperateurId(4L);
        f.setArchivee(false);
        DetailFacture a = new DetailFacture();
        a.setIdDetailFacture(2L);
        a.setProduitId(20L);
        a.setPrixTotalDetail(27f);
        DetailFacture b = new DetailFacture();
        b.setIdDetailFacture(1L);
        b.setProduitId(10L);
        f.setDetailsFacture(new HashSet<>(Arrays.asList(a, b)));

        FactureDTO dto = FactureMapper.toDTO(f);

        assertEquals(3L, dto.getFournisseurId());
        assertEquals(4L, dto.getOperateurId());
        List<DetailFactureDTO> lignes = dto.getDetailsFacture();
        assertEquals(1L, lignes.get(0).getIdDetailFacture());
        assertEquals(10L, lignes.get(0).getProduitId());
        assertEquals(2L, lignes.get(1).getIdDetailFacture());
        assertEquals(27f, lignes.get(1).getPrixTotalDetail(), 0.001f);
    }

    @Test
    void mappersReturnNullForNull() {
        assertNull(FactureMapper.toDTO(null));
        assertNull(FactureMapper.toEntity(null));
        assertNull(ReglementMapper.toDTO(null));
        assertNull(ReglementMapper.toEntity(null));
    }

    @Test
    void reglementMapsFactureById() {
        ReglementDTO dto = new ReglementDTO();
        dto.setIdReglement(1L);
        dto.setMontantPaye(50f);
        dto.setMontantRestant(25f);
        dto.setPayee(false);
        dto.setDateReglement(new Date());
        dto.setFactureId(9L);

        Reglement entity = ReglementMapper.toEntity(dto);
        assertEquals(9L, entity.getFacture().getIdFacture());

        ReglementDTO back = ReglementMapper.toDTO(entity);
        assertEquals(9L, back.getFactureId());
        assertEquals(50f, back.getMontantPaye(), 0.001f);

        ReglementDTO withoutFacture = new ReglementDTO();
        withoutFacture.setIdReglement(2L);
        assertNull(ReglementMapper.toEntity(withoutFacture).getFacture());
        assertNull(ReglementMapper.toDTO(ReglementMapper.toEntity(withoutFacture)).getFactureId());
    }
}
