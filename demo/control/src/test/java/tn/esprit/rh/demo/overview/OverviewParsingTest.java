package tn.esprit.rh.demo.overview;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OverviewParsingTest {

	@Test
	void aDatabaseIsIsolatedWhenItsUserIsRefusedOnTheThreeOthers() {
		var databases = Databases.parse("""
				ROW|produit|produit|9
				ROW|produit|stock|3
				USE|produit|fournisseur_db|1044
				USE|produit|operateur_db|1044
				USE|produit|facture_db|1044
				USE|facture|produit_db|0
				USE|facture|fournisseur_db|1044
				USE|facture|operateur_db|1044
				""");
		var produit = databases.getFirst();
		assertThat(produit.rows()).containsEntry("produit", 9).containsEntry("stock", 3);
		assertThat(produit.isolated()).isTrue();
		var facture = databases.getLast();
		assertThat(facture.isolated()).isFalse();
		assertThat(facture.notRefused()).containsExactly("produit_db");
	}

	@Test
	void anotherMySqlErrorDoesNotProveTheIsolation() {
		var databases = Databases.parse("""
				USE|produit|fournisseur_db|2002
				USE|produit|operateur_db|1044
				USE|produit|facture_db|1044
				""");
		assertThat(databases.getFirst().isolated()).isFalse();
	}

	@Test
	void readsTheGatewayRoutes() throws Exception {
		var routes = Overview.parseRoutes(new ObjectMapper().readTree("""
				[{"predicate":"Paths: [/SpringMVC/facture/**, /SpringMVC/reglement/**], match trailing slash: true",
				  "route_id":"facture-service","uri":"lb://facture-service","order":0}]"""));
		assertThat(routes).singleElement().satisfies(route -> {
			assertThat(route.uri()).isEqualTo("lb://facture-service");
			assertThat(route.paths()).containsExactly("/SpringMVC/facture/**", "/SpringMVC/reglement/**");
		});
	}
}
