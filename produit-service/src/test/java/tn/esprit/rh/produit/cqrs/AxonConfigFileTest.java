package tn.esprit.rh.produit.cqrs;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.FileSystemResource;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The Axon settings shipped in config-repo/produit-service.yml (what the Config Server serves), Phase 7:
 * Axon Server address overridable for Docker, Jackson for every serializer, update check (usage reporting) off and
 * its auto-configuration excluded.
 * The tests themselves run without Axon Server (src/test/resources/application.properties), so this guards the
 * values the running service really gets.
 */
class AxonConfigFileTest {

	@Test
	void configRepoFileConnectsToAxonServerWithJacksonAndNoUsageReporting() {
		YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
		yaml.setResources(new FileSystemResource("../config-repo/produit-service.yml"));
		Properties p = yaml.getObject();

		assertEquals("${AXON_SERVERS:localhost:8124}", p.getProperty("axon.axonserver.servers"));
		// all three: one left on "default" would make Axon build an XStream serializer
		assertEquals("jackson", p.getProperty("axon.serializer.general"));
		assertEquals("jackson", p.getProperty("axon.serializer.events"));
		assertEquals("jackson", p.getProperty("axon.serializer.messages"));
		assertEquals("true", p.getProperty("axon.update-check.disabled"));
		// no update checker bean at all (its constructor writes ~/.axoniq/.machine-id even when disabled)
		assertEquals("org.axonframework.springboot.autoconfig.UpdateCheckerAutoConfiguration",
				p.getProperty("spring.autoconfigure.exclude"));
	}
}
