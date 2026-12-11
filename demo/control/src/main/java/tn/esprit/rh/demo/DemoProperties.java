package tn.esprit.rh.demo;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/** The "demo" section of application.yml. */
@ConfigurationProperties("demo")
public record DemoProperties(String gatewayUrl, String eurekaUrl, String configUrl, String zipkinUrl, String axonUrl,
							 String prometheusUrl,
							 String factureUrl, List<String> produitUrls, String tokenUrl, String adminSecret,
							 String userSecret) {
}
