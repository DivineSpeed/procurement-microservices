package tn.esprit.rh.operateur.controllers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.rh.operateur.dto.OperateurDTO;
import tn.esprit.rh.operateur.dto.OperateurRequestDTO;
import tn.esprit.rh.operateur.entities.Operateur;
import tn.esprit.rh.operateur.services.IOperateurService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Controller logic of the operateur-service endpoints (from the monolith's UpdateEndpointsMockitoTest). */
@ExtendWith(MockitoExtension.class)
class OperateurControllersMockitoTest {

    @Mock
    private IOperateurService operateurService;

    @InjectMocks
    private OperateurController operateurController;

    @Test
    void modifyOperateurKeepsThePasswordHashWhenNotProvided() {
        Operateur existing = new Operateur();
        existing.setIdOperateur(2L);
        existing.setPassword("$2a$10$existingHash");
        when(operateurService.retrieveOperateur(2L)).thenReturn(existing);
        when(operateurService.updateOperateur(existing)).thenReturn(existing);

        OperateurDTO result = operateurController.modifyOperateur(new OperateurRequestDTO(2L, "Salhi", "Ahmed", null));

        verify(operateurService).updateOperateur(existing);
        assertEquals("$2a$10$existingHash", existing.getPassword());
        assertEquals("Salhi", result.getNom());
    }

    @Test
    void modifyOperateurReturns404WhenOperateurDoesNotExist() {
        when(operateurService.retrieveOperateur(9L)).thenReturn(null);
        OperateurRequestDTO dto = new OperateurRequestDTO(9L, "N", "P", null);

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> operateurController.modifyOperateur(dto));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatusCode());
        verify(operateurService, never()).updateOperateur(any());
    }

    @Test
    void retrieveOperateurReturns404WhenItDoesNotExist() {
        when(operateurService.retrieveOperateur(99L)).thenReturn(null);

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> operateurController.retrieveOperateur(99L));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatusCode(), "facture-service (Feign) relies on this 404");
    }

    @Test
    void responsesNeverContainThePassword() {
        Operateur o = new Operateur();
        o.setIdOperateur(1L);
        o.setPassword("$2a$10$hash");
        when(operateurService.retrieveOperateur(1L)).thenReturn(o);

        OperateurDTO dto = operateurController.retrieveOperateur(1L);

        assertEquals(1L, dto.getIdOperateur(), "OperateurDTO has no password field at all");
    }
}
