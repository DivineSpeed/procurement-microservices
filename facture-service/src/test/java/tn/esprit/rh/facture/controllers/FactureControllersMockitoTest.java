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
import org.springframework.http.ResponseEntity;
import tn.esprit.rh.facture.entities.Facture;
import tn.esprit.rh.facture.entities.StatutFacture;
import tn.esprit.rh.facture.exceptions.BadRequestException;
import tn.esprit.rh.facture.exceptions.DependencyUnavailableException;
import tn.esprit.rh.facture.exceptions.NotFoundException;
import tn.esprit.rh.facture.services.FacturesDuFournisseur;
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

        ResponseEntity<FactureDTO> result = factureController.addFacture(dto);

        ArgumentCaptor<Facture> sent = ArgumentCaptor.forClass(Facture.class);
        verify(factureService).addFacture(sent.capture());
        assertEquals(3L, sent.getValue().getFournisseurId());
        assertEquals(1L, sent.getValue().getDetailsFacture().iterator().next().getProduitId());
        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(1, result.getBody().getDetailsFacture().size());
    }

    @Test
    void pendingInvoiceIsAnswered202Accepted() {
        when(factureService.addFacture(any(Facture.class))).thenAnswer(inv -> {
            Facture f = inv.getArgument(0);
            f.setStatut(StatutFacture.EN_ATTENTE);
            return f;
        });

        ResponseEntity<FactureDTO> result = factureController.addFacture(new FactureDTO());

        assertEquals(HttpStatus.ACCEPTED, result.getStatusCode());
        assertEquals(StatutFacture.EN_ATTENTE, result.getBody().getStatut());
    }

    @Test
    void degradedReadSaysTheFournisseurIsNotVerified() {
        when(factureService.getFacturesByFournisseur(1L))
                .thenReturn(new FacturesDuFournisseur(Collections.singletonList(new Facture()), false));

        ResponseEntity<java.util.List<FactureDTO>> result = factureController.getFactureByFournisseur(1L);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(1, result.getBody().size());
        assertEquals("false", result.getHeaders().getFirst(FactureRestController.HEADER_FOURNISSEUR_VERIFIE));
    }

    @Test
    void serviceExceptionsMapTo404And400And503() {
        assertEquals(HttpStatus.NOT_FOUND, NotFoundException.class.getAnnotation(ResponseStatus.class).value());
        assertEquals(HttpStatus.BAD_REQUEST, BadRequestException.class.getAnnotation(ResponseStatus.class).value());
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
                DependencyUnavailableException.class.getAnnotation(ResponseStatus.class).value());
    }
}
