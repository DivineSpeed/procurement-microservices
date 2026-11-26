package tn.esprit.rh.operateur.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.rh.operateur.entities.Operateur;
import tn.esprit.rh.operateur.repositories.OperateurRepository;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OperateurServiceImplMockitoTest {

    @Mock
    private OperateurRepository operateurRepository;

    @InjectMocks
    private OperateurServiceImpl operateurService;

    @Test
    void retrieveAllOperateursReturnsRepositoryResults() {
        List<Operateur> operateurs = Arrays.asList(new Operateur(), new Operateur());
        when(operateurRepository.findAll()).thenReturn(operateurs);

        assertEquals(operateurs, operateurService.retrieveAllOperateurs());
        verify(operateurRepository).findAll();
    }

    @Test
    void addOperateurSavesAndReturnsOperateur() {
        Operateur operateur = new Operateur();
        when(operateurRepository.save(operateur)).thenReturn(operateur);

        assertSame(operateur, operateurService.addOperateur(operateur));
        verify(operateurRepository).save(operateur);
    }

    @Test
    void deleteOperateurDeletesById() {
        Long id = 1L;

        operateurService.deleteOperateur(id);

        verify(operateurRepository).deleteById(id);
    }

    @Test
    void updateOperateurSavesAndReturnsOperateur() {
        Operateur operateur = new Operateur();
        when(operateurRepository.save(operateur)).thenReturn(operateur);

        assertSame(operateur, operateurService.updateOperateur(operateur));
        verify(operateurRepository).save(operateur);
    }

    @Test
    void retrieveOperateurReturnsFoundOperateur() {
        Long id = 1L;
        Operateur operateur = new Operateur();
        when(operateurRepository.findById(id)).thenReturn(Optional.of(operateur));

        assertSame(operateur, operateurService.retrieveOperateur(id));
        verify(operateurRepository).findById(id);
    }

    @Test
    void retrieveOperateurReturnsNullWhenOperateurDoesNotExist() {
        Long id = 1L;
        when(operateurRepository.findById(id)).thenReturn(Optional.empty());

        assertNull(operateurService.retrieveOperateur(id));
        verify(operateurRepository).findById(id);
    }
}