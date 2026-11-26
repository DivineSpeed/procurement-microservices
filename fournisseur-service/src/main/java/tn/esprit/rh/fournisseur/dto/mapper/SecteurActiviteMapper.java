package tn.esprit.rh.fournisseur.dto.mapper;

import tn.esprit.rh.fournisseur.dto.SecteurActiviteDTO;
import tn.esprit.rh.fournisseur.entities.SecteurActivite;

public class SecteurActiviteMapper {

    private SecteurActiviteMapper() {}

    public static SecteurActiviteDTO toDTO(SecteurActivite secteurActivite) {
        if (secteurActivite == null) return null;
        SecteurActiviteDTO dto = new SecteurActiviteDTO();
        dto.setIdSecteurActivite(secteurActivite.getIdSecteurActivite());
        dto.setCodeSecteurActivite(secteurActivite.getCodeSecteurActivite());
        dto.setLibelleSecteurActivite(secteurActivite.getLibelleSecteurActivite());
        return dto;
    }

    public static SecteurActivite toEntity(SecteurActiviteDTO dto) {
        if (dto == null) return null;
        SecteurActivite secteurActivite = new SecteurActivite();
        secteurActivite.setIdSecteurActivite(dto.getIdSecteurActivite());
        updateEntity(secteurActivite, dto);
        return secteurActivite;
    }

    /** Copies the scalar fields onto an existing entity; the id and the fournisseurs relation are left untouched. */
    public static void updateEntity(SecteurActivite target, SecteurActiviteDTO dto) {
        target.setCodeSecteurActivite(dto.getCodeSecteurActivite());
        target.setLibelleSecteurActivite(dto.getLibelleSecteurActivite());
    }
}
