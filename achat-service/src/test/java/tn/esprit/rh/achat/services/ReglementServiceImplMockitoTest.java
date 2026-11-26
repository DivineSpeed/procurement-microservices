package tn.esprit.rh.achat.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.rh.achat.entities.Reglement;
import tn.esprit.rh.achat.repositories.FactureRepository;
import tn.esprit.rh.achat.repositories.ReglementRepository;

import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReglementServiceImplMockitoTest {

    @Mock
    private ReglementRepository reglementRepository;

    @Mock
    private FactureRepository factureRepository;

    @InjectMocks
    private ReglementServiceImpl reglementService;

    // ---------------------------------------------------------------
    // retrieveAllReglements
    // ---------------------------------------------------------------

    @Test
    void retrieveAllReglementsReturnsRepositoryResults() {
        List<Reglement> reglements = Arrays.asList(new Reglement(), new Reglement());
        when(reglementRepository.findAll()).thenReturn(reglements);

        assertEquals(reglements, reglementService.retrieveAllReglements());
        verify(reglementRepository).findAll();
    }

    // ---------------------------------------------------------------
    // addReglement
    // ---------------------------------------------------------------

    @Test
    void addReglementSavesAndReturnsReglement() {
        Reglement reglement = new Reglement();
        reglement.setMontantPaye(500f);
        when(reglementRepository.save(reglement)).thenReturn(reglement);

        Reglement result = reglementService.addReglement(reglement);

        assertSame(reglement, result);
        verify(reglementRepository).save(reglement);
    }

    // ---------------------------------------------------------------
    // retrieveReglement
    // ---------------------------------------------------------------

    @Test
    void retrieveReglementReturnsFoundReglement() {
        Long id = 1L;
        Reglement reglement = new Reglement();
        when(reglementRepository.findById(id)).thenReturn(Optional.of(reglement));

        assertSame(reglement, reglementService.retrieveReglement(id));
        verify(reglementRepository).findById(id);
    }

    @Test
    void retrieveReglementReturnsNullWhenNotFound() {
        Long id = 99L;
        when(reglementRepository.findById(id)).thenReturn(Optional.empty());

        assertNull(reglementService.retrieveReglement(id));
        verify(reglementRepository).findById(id);
    }

    // ---------------------------------------------------------------
    // retrieveReglementByFacture
    // ---------------------------------------------------------------

    @Test
    void retrieveReglementByFactureDelegatesToRepository() {
        Long idFacture = 10L;
        List<Reglement> reglements = Arrays.asList(new Reglement(), new Reglement());
        when(reglementRepository.retrieveReglementByFacture(idFacture)).thenReturn(reglements);

        List<Reglement> result = reglementService.retrieveReglementByFacture(idFacture);

        assertEquals(reglements, result);
        verify(reglementRepository).retrieveReglementByFacture(idFacture);
    }

    @Test
    void retrieveReglementByFactureReturnsEmptyListWhenNoneFound() {
        Long idFacture = 42L;
        when(reglementRepository.retrieveReglementByFacture(idFacture)).thenReturn(Collections.emptyList());

        assertTrue(reglementService.retrieveReglementByFacture(idFacture).isEmpty());
        verify(reglementRepository).retrieveReglementByFacture(idFacture);
    }

    // ---------------------------------------------------------------
    // getChiffreAffaireEntreDeuxDate
    // ---------------------------------------------------------------

    @Test
    void getChiffreAffaireDelegatesToRepositoryAndReturnsSum() {
        Date start = new Date(0);
        Date end   = new Date();
        float expected = 12500f;
        when(reglementRepository.getChiffreAffaireEntreDeuxDate(start, end)).thenReturn(expected);

        assertEquals(expected, reglementService.getChiffreAffaireEntreDeuxDate(start, end));
        verify(reglementRepository).getChiffreAffaireEntreDeuxDate(start, end);
    }
}
