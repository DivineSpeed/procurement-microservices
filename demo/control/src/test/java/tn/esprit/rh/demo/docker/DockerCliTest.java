package tn.esprit.rh.demo.docker;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DockerCliTest {

	@Test
	void readsTheStateAndHealthOfEachContainer() {
		var containers = DockerCli.parsePs("""
				produit-service\trunning\tUp 4 minutes (healthy)
				keycloak\trunning\tUp 5 seconds (health: starting)
				zipkin\trunning\tUp 1 hour
				facture-service\texited\tExited (137) 4 minutes ago
				operateur-service\trunning\tUp Less than a second
				""");
		assertThat(containers).extracting(DockerCli.Container::health).containsExactly("healthy", "starting", "", "", "");
		assertThat(containers).extracting(DockerCli.Container::ready).containsExactly(true, false, true, false, false);
	}

	@Test
	void noContainerAtAll() {
		assertThat(DockerCli.parsePs("")).isEmpty();
	}
}
