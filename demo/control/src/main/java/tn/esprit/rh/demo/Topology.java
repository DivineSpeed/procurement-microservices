package tn.esprit.rh.demo;

import java.util.List;

/** The containers the console knows: it can start or stop no other one. */
public final class Topology {

	public static final String MYSQL = "achat-mysql";
	public static final String EUREKA = "eureka-server";
	public static final String PRODUIT = "produit-service";
	public static final String PRODUIT_2 = "produit-service-2";
	public static final String FACTURE = "facture-service";
	/** Scenario 4's bad deployment: created and removed by the console */
	public static final String BAD_FACTURE = "facture-service-mauvaise-url";
	public static final String NETWORK = "devops";

	/** Must be ready before the others start (docker start ignores Compose's depends_on) */
	public static final List<String> PLATFORM = List.of(MYSQL, "axonserver", "keycloak", "config-server", EUREKA);
	public static final List<String> APPLICATION = List.of("gateway-service", PRODUIT, PRODUIT_2,
			"fournisseur-service", "operateur-service", FACTURE, "frontend");
	public static final List<String> MONITORING = List.of("zipkin", "prometheus", "grafana");

	/** The business services, as named in Eureka */
	public static final List<String> SERVICES = List.of(PRODUIT, "fournisseur-service", "operateur-service", FACTURE);

	private Topology() {
	}
}
