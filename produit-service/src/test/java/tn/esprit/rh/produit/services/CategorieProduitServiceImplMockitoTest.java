package tn.esprit.rh.produit.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.rh.produit.entities.CategorieProduit;
import tn.esprit.rh.produit.repositories.CategorieProduitRepository;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategorieProduitServiceImplMockitoTest {

    @Mock
    private CategorieProduitRepository categorieProduitRepository;

    @InjectMocks
    private CategorieProduitServiceImpl categorieProduitService;

    @Test
    void retrieveAllCategorieProduitsReturnsRepositoryResults() {
        List<CategorieProduit> categories = Arrays.asList(new CategorieProduit(), new CategorieProduit());
        when(categorieProduitRepository.findAll()).thenReturn(categories);

        assertEquals(categories, categorieProduitService.retrieveAllCategorieProduits());
        verify(categorieProduitRepository).findAll();
    }

    @Test
    void addCategorieProduitSavesAndReturnsCategorie() {
        CategorieProduit categorie = new CategorieProduit();
        when(categorieProduitRepository.save(categorie)).thenReturn(categorie);

        assertSame(categorie, categorieProduitService.addCategorieProduit(categorie));
        verify(categorieProduitRepository).save(categorie);
    }

    @Test
    void deleteCategorieProduitDeletesById() {
        Long id = 1L;

        categorieProduitService.deleteCategorieProduit(id);

        verify(categorieProduitRepository).deleteById(id);
    }

    @Test
    void updateCategorieProduitSavesAndReturnsCategorie() {
        CategorieProduit categorie = new CategorieProduit();
        when(categorieProduitRepository.save(categorie)).thenReturn(categorie);

        assertSame(categorie, categorieProduitService.updateCategorieProduit(categorie));
        verify(categorieProduitRepository).save(categorie);
    }

    @Test
    void retrieveCategorieProduitReturnsFoundCategorie() {
        Long id = 1L;
        CategorieProduit categorie = new CategorieProduit();
        when(categorieProduitRepository.findById(id)).thenReturn(Optional.of(categorie));

        assertSame(categorie, categorieProduitService.retrieveCategorieProduit(id));
        verify(categorieProduitRepository).findById(id);
    }

    @Test
    void retrieveCategorieProduitReturnsNullWhenCategorieDoesNotExist() {
        Long id = 1L;
        when(categorieProduitRepository.findById(id)).thenReturn(Optional.empty());

        assertNull(categorieProduitService.retrieveCategorieProduit(id));
        verify(categorieProduitRepository).findById(id);
    }
}