package tn.esprit.rh.produit.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.FileSystemResource;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The Rate Limiter values shipped in config-repo/produit-service.yml (what the Config Server serves): 5 requests per
 * 1 s, no waiting, applied to the produitApi instance. RateLimiterBurstTest stretches the period, so this test
 * guards the real values.
 */
class RateLimiterConfigFileTest {

	@Test
	void configRepoFileLimitsTheApiToFiveRequestsPerSecondWithoutWaiting() {
		YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
		yaml.setResources(new FileSystemResource("../config-repo/produit-service.yml"));
		Properties p = yaml.getObject();

		String cfg = "resilience4j.ratelimiter.configs.default.";
		assertEquals("5", p.getProperty(cfg + "limit-for-period"));
		assertEquals("1s", p.getProperty(cfg + "limit-refresh-period"));
		assertEquals("0", p.getProperty(cfg + "timeout-duration"));
		assertEquals("default", p.getProperty("resilience4j.ratelimiter.instances."
				+ TooManyRequestsHandler.INSTANCE + ".base-config"));
		assertTrue(p.getProperty("management.endpoints.web.exposure.include").contains("ratelimiters"));
	}
}
