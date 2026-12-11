package tn.esprit.rh.demo.live;

import tn.esprit.rh.demo.docker.DockerCli;

import java.time.Instant;
import java.util.List;

/**
 * The status strip. null = could not be read (the service is down): shown as unknown, never as zero.
 *
 * @param services        the Eureka registry
 * @param circuit         facture-service's circuit breaker towards produit-service: CLOSED, OPEN, HALF_OPEN
 * @param pendingInvoices invoices EN_ATTENTE
 * @param chaos           active Chaos Monkey fault: "latence", "exception", "" (none); null = not loaded
 */
public record LiveState(Instant at, List<DockerCli.Container> containers, List<EurekaRegistry.Service> services,
						String circuit, Integer pendingInvoices, String chaos) {
}
