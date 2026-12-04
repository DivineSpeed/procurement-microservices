package tn.esprit.rh.facture.util;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Turns on @Scheduled methods (FactureRevalidationJob). Same switch as the job: facture.revalidation.enabled=false
 * keeps the scheduler off (tests that count the requests sent to a simulated produit-service).
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "facture.revalidation.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
