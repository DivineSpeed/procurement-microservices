package tn.esprit.rh.facture.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.rh.facture.entities.StatutFacture;
import tn.esprit.rh.facture.exceptions.DependencyUnavailableException;

import java.util.Arrays;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/** The background job of the invoice fallback (#35): what it re-validates, and when it stops. */
@ExtendWith(MockitoExtension.class)
class FactureRevalidationJobTest {

    @Mock
    private IFactureService factureService;

    @InjectMocks
    private FactureRevalidationJob job;

    @Test
    void nothingPendingMeansNothingToDo() {
        when(factureService.idsFacturesEnAttente()).thenReturn(Collections.emptyList());

        job.revaliderFacturesEnAttente();

        verify(factureService, never()).revaliderFacture(anyLong());
    }

    @Test
    void everyPendingInvoiceIsReValidatedInOrder() {
        when(factureService.idsFacturesEnAttente()).thenReturn(Arrays.asList(4L, 7L, 9L));
        when(factureService.revaliderFacture(4L)).thenReturn(StatutFacture.VALIDEE);
        when(factureService.revaliderFacture(7L)).thenReturn(StatutFacture.REJETEE);
        when(factureService.revaliderFacture(9L)).thenReturn(StatutFacture.VALIDEE);

        job.revaliderFacturesEnAttente();

        var order = inOrder(factureService);
        order.verify(factureService).revaliderFacture(4L);
        order.verify(factureService).revaliderFacture(7L);
        order.verify(factureService).revaliderFacture(9L);
    }

    @Test
    void theRunStopsAtTheFirstDependencyStillUnavailable() {
        when(factureService.idsFacturesEnAttente()).thenReturn(Arrays.asList(4L, 7L, 9L));
        when(factureService.revaliderFacture(4L)).thenReturn(StatutFacture.VALIDEE);
        when(factureService.revaliderFacture(7L)).thenThrow(new DependencyUnavailableException("produit-service", null));

        job.revaliderFacturesEnAttente();

        verify(factureService, never()).revaliderFacture(9L);   // no hammering of a service that is still down
    }
}
