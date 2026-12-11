package tn.esprit.rh.demo.scenario;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.DemoProperties;
import tn.esprit.rh.demo.docker.DockerCli;
import tn.esprit.rh.demo.http.Http;
import tn.esprit.rh.demo.overview.ConfigValue;
import tn.esprit.rh.demo.run.DemoAction;
import tn.esprit.rh.demo.run.RunContext;
import tn.esprit.rh.demo.run.Step;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The running services take the Config Server's new value (POST /actuator/refresh), without a restart. */
@Component
class ConfigRefresh implements DemoAction {

	private final ConfigValue values;
	private final DockerCli docker;
	private final Http http;
	private final DemoProperties properties;

	ConfigRefresh(ConfigValue values, DockerCli docker, Http http, DemoProperties properties) {
		this.values = values;
		this.docker = docker;
		this.http = http;
		this.properties = properties;
	}

	@Override
	public String id() {
		return "config-recharger";
	}

	@Override
	public String title() {
		return "Recharger la configuration des services";
	}

	@Override
	public void run(RunContext context) {
		Map<String, String> startedAt = new LinkedHashMap<>();
		context.phase(Step.Phase.AVANT);
		ConfigValue.Content before = context.step("La valeur dans le Config Server et dans les services", step -> {
			ConfigValue.Content content = values.read();
			if (content.value() == null) {
				throw new IllegalStateException("Le Config Server ne répond pas");
			}
			step.line("Config Server" + (content.commit() == null ? "" : " (commit " + content.commit() + ")") + " : « "
					+ content.value() + " »", true);
			for (ConfigValue.Instance instance : content.instances()) {
				if (instance.value() != null) {
					startedAt.put(instance.name(), docker.startedAt(instance.name()));
					step.line(instance.name() + " : « " + instance.value() + " »",
							instance.value().equals(content.value()));
				}
			}
			return content;
		});
		context.phase(Step.Phase.DEMO);
		context.task("Les services relisent leur configuration : POST /actuator/refresh", step -> {
			boolean ok = true;
			for (String url : properties.produitUrls()) {
				String name = ConfigValue.name(url);
				if (!startedAt.containsKey(name)) {
					continue;
				}
				Http.Answer answer = http.call("POST", url + "/actuator/refresh", null, Map.of(), Duration.ofSeconds(30));
				List<String> changed = new ArrayList<>();
				for (JsonNode key : answer.json()) {
					// config.client.version: the commit, not a setting
					if (!key.asText().startsWith("config.client")) {
						changed.add(key.asText());
					}
				}
				ok &= answer.ok();
				step.line(name + " : " + (!answer.ok() ? "HTTP " + answer.status()
						: changed.isEmpty() ? "rien n'avait changé" : "propriété rechargée : " + String.join(", ", changed)),
						answer.ok());
			}
			step.check("HTTP 200", ok ? "HTTP 200" : "erreur", ok);
		});
		context.task("Les services utilisent la valeur du Config Server", step -> {
			step.detail("Le bean est annoté @RefreshScope : il est recréé avec la nouvelle valeur.");
			ConfigValue.Content after = values.read();
			boolean same = true;
			for (ConfigValue.Instance instance : after.instances()) {
				if (startedAt.containsKey(instance.name())) {
					boolean good = before.value().equals(instance.value());
					same &= good;
					step.line(instance.name() + " : « " + instance.value() + " »", good);
				}
			}
			step.check("« " + before.value() + " »", same ? "la même valeur partout" : "une valeur différente", same);
		});
		context.task("Aucun service n'a été redémarré", step -> {
			boolean same = startedAt.entrySet().stream()
					.allMatch(entry -> entry.getValue().equals(docker.startedAt(entry.getKey())));
			step.check("0 redémarrage", same ? "0 redémarrage" : "un redémarrage", same);
		});
	}
}
