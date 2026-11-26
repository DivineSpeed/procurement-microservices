package tn.esprit.rh.facture.controllers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.rh.facture.dto.DetailFactureDTO;
import tn.esprit.rh.facture.dto.FactureDTO;
import tn.esprit.rh.facture.entities.Facture;
import tn.esprit.rh.facture.exceptions.BadRequestException;
import tn.esprit.rh.facture.exceptions.NotFoundException;
import tn.esprit.rh.facture.services.IFactureService;
import tn.esprit.rh.facture.services.IReglementService;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Controller logic of the facture-service endpoints and the HTTP status of its exceptions. */
@ExtendWith(MockitoExtension.class)
class FactureControllersMockitoTest {

    @Mock
    private IFactureService factureService;
    @Mock
    private IReglementService reglementService;

    @InjectMocks
    private FactureRestController factureController;
    @InjectMocks
    private ReglementRestController reglementController;

    @Test
    void retrieveFactureReturns404WhenItDoesNotExist() {
        when(factureService.retrieveFacture(99L)).thenReturn(null);

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> factureController.retrieveFacture(99L));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatusCode());
    }

    @Test
    void retrieveReglementReturns404WhenItDoesNotExist() {
        when(reglementService.retrieveReglement(99L)).thenReturn(null);

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> reglementController.retrieveReglement(99L));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatusCode());
    }

    @Test
    void addFacturePassesReferencesAndLinesToTheService() {
        when(factureService.addFacture(any(Facture.class))).thenAnswer(inv -> inv.getArgument(0));
        DetailFactureDTO ligne = new DetailFactureDTO();
        ligne.setProduitId(1L);
        ligne.setQteCommandee(2);
        FactureDTO dto = new FactureDTO();
        dto.setFournisseurId(3L);
        dto.setDetailsFacture(Collections.singletonList(ligne));

        FactureDTO result = factureController.addFacture(dto);

        ArgumentCaptor<Facture> sent = ArgumentCaptor.forClass(Facture.class);
        verify(factureService).addFacture(sent.capture());
        assertEquals(3L, sent.getValue().getFournisseurId());
        assertEquals(1L, sent.getValue().getDetailsFacture().iterator().next().getProduitId());
        assertEquals(1, result.getDetailsFacture().size());
    }

    @Test
    void serviceExceptionsMapTo404And400() {
        assertEquals(HttpStatus.NOT_FOUND, NotFoundException.class.getAnnotation(ResponseStatus.class).value());
        assertEquals(HttpStatus.BAD_REQUEST, BadRequestException.class.getAnnotation(ResponseStatus.class).value());
    }
}
