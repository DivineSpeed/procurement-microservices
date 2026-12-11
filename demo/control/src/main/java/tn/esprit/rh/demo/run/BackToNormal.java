package tn.esprit.rh.demo.run;

import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.Topology;
import tn.esprit.rh.demo.docker.DockerCli;
import tn.esprit.rh.demo.http.GatewayClient;
import tn.esprit.rh.demo.live.EurekaRegistry;
import tn.esprit.rh.demo.scenario.ChaosMonkey;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** The "Retour à la normale" button: whatever the state, back to a working system. Safe to run at any time. */
@Component
public class BackToNormal implements DemoAction {

	private static final List<String> ONE_READ_PER_SERVICE = List.of("produit/retrieve-all-produits",
			"fournisseur/retrieve-all-fournisseurs", "operateur/retrieve-all-operateurs",
			"facture/retrieve-all-factures");

	private final DockerCli docker;
	private final GatewayClient gateway;
	private final EurekaRegistry eureka;
	private final ChaosMonkey chaos;

	public BackToNormal(DockerCli docker, GatewayClient gateway, EurekaRegistry eureka, ChaosMonkey chaos) {
		this.docker = docker;
		this.gateway = gateway;
		this.eureka = eureka;
		this.chaos = chaos;
	}

	@Override
	public String id() {
		return "retour-normal";
	}

	@Override
	public String title() {
		return "Retour à la normale";
	}

	@Override
	public void run(RunContext context) {
		// Keycloak's dev mode can take 4 minutes to start
		context.step("Démarrer MySQL, Axon Server, Keycloak, Config Server et Eureka",
				step -> startAll(context, step, Topology.PLATFORM, Duration.ofMinutes(8)));
		context.step("Démarrer la Gateway, les microservices et le front",
				step -> startAll(context, step, Topology.APPLICATION, Duration.ofMinutes(3)));
		context.step("Retirer les pannes injectées", step -> {
			docker.remove(Topology.BAD_FACTURE);
			step.detail(faultsOff());
			return null;
		});
		context.step("Vérifier que la Gateway atteint les 4 microservices", step -> {
			context.waitFor(step, Duration.ofSeconds(90), this::missingInEureka);
			context.waitFor(step, Duration.ofSeconds(60), this::missingBehindGateway);
			step.detail(null);
			step.check("4 réponses HTTP 200", "4 réponses HTTP 200", true);
			return null;
		});
	}

	private Void startAll(RunContext context, RunContext.StepHandle step, List<String> names, Duration timeout)
			throws Exception {
		List<String> started = new ArrayList<>();
		for (DockerCli.Container container : existing(names)) {
			if (!container.running()) {
				step.detail("docker start " + container.name());
				docker.start(container.name());
				started.add(container.name());
			}
		}
		context.waitFor(step, timeout, () -> {
			List<String> waiting = existing(names).stream().filter(c -> !c.ready()).map(DockerCli.Container::name)
					.toList();
			return waiting.isEmpty() ? null : "en attente : " + String.join(", ", waiting);
		});
		step.detail(started.isEmpty() ? "tout était déjà démarré" : "démarré : " + String.join(", ", started));
		return null;
	}

	/** produit-service's 2nd instance may never have been created */
	private List<DockerCli.Container> existing(List<String> names) {
		List<DockerCli.Container> all = docker.containers();
		return names.stream().flatMap(name -> all.stream().filter(c -> c.name().equals(name))).toList();
	}

	private String faultsOff() {
		int count = chaos.set(ChaosMonkey.Fault.NONE);
		return count == 0 ? "Chaos Monkey n'est pas chargé"
				: "Chaos Monkey désactivé sur " + count + " instance(s) de produit-service";
	}

	private String missingInEureka() {
		List<EurekaRegistry.Service> services = eureka.services();
		if (services == null) {
			return "Eureka ne répond pas";
		}
		List<String> missing = Topology.SERVICES.stream()
				.filter(name -> services.stream().noneMatch(s -> s.name().equals(name) && s.up())).toList();
		return missing.isEmpty() ? null : "pas encore dans Eureka : " + String.join(", ", missing);
	}

	private String missingBehindGateway() {
		List<String> missing = new ArrayList<>();
		for (String path : ONE_READ_PER_SERVICE) {
			int status = gateway.get(GatewayClient.Role.USER, "/SpringMVC/" + path).status();
			if (status != 200) {
				missing.add(path.substring(0, path.indexOf('/')) + " (HTTP " + status + ")");
			}
		}
		return missing.isEmpty() ? null : "réponse attendue de : " + String.join(", ", missing);
	}
}
