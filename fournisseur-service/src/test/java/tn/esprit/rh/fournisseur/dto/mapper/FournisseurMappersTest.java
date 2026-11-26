package tn.esprit.rh.fournisseur.dto.mapper;

import org.junit.jupiter.api.Test;
import tn.esprit.rh.fournisseur.dto.FournisseurDTO;
import tn.esprit.rh.fournisseur.dto.SecteurActiviteDTO;
import tn.esprit.rh.fournisseur.entities.CategorieFournisseur;
import tn.esprit.rh.fournisseur.entities.DetailFournisseur;
import tn.esprit.rh.fournisseur.entities.Fournisseur;
import tn.esprit.rh.fournisseur.entities.SecteurActivite;

import java.util.Collections;
import java.util.Date;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

/** Pure unit tests (no Spring) of the fournisseur-service mappers (from the monolith's DtoMappersTest). */
class FournisseurMappersTest {

    @Test
    void mappersReturnNullForNullInput() {
        assertNull(FournisseurMapper.toDTO(null));
        assertNull(FournisseurMapper.toEntity(null));
        assertNull(SecteurActiviteMapper.toDTO(null));
        assertNull(SecteurActiviteMapper.toEntity(null));
    }

    @Test
    void secteurActiviteRoundTripKeepsScalarFields() {
        SecteurActiviteDTO s = SecteurActiviteMapper.toDTO(SecteurActiviteMapper.toEntity(new SecteurActiviteDTO(4L, "S1", "Industrie")));
        assertEquals(4L, s.getIdSecteurActivite());
        assertEquals("Industrie", s.getLibelleSecteurActivite());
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

        FournisseurMapper.updateEntity(existing, new FournisseurDTO(7L, "F1", "Fournisseur 1", CategorieFournisseur.CONVENTIONNE,
                "new@mail.tn", "Tunis", "M123"));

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

        FournisseurMapper.applyDetail(fournisseur, new FournisseurDTO(null, "F2", "F", CategorieFournisseur.ORDINAIRE, "a@b.tn", null, null));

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
        assertTrue(FournisseurMapper.hasDetail(new FournisseurDTO(null, null, null, null, null, "Tunis", null)));
        assertTrue(FournisseurMapper.hasDetail(new FournisseurDTO(null, null, null, null, null, null, "M1")));
        assertNull(FournisseurMapper.toDTO(new Fournisseur()).getEmail(), "no detail: detail fields stay null");
    }
}
