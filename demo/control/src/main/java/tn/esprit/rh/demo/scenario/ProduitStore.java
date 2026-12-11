package tn.esprit.rh.demo.scenario;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.DemoProperties;
import tn.esprit.rh.demo.Topology;
import tn.esprit.rh.demo.docker.DockerCli;
import tn.esprit.rh.demo.http.Http;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The two sides of produit-service's CQRS: the events in Axon Server, the read model in MySQL. */
@Component
class ProduitStore {

	private static final String BACKUP = "demo_sauvegarde";

	private final DockerCli docker;
	private final Http http;
	private final ObjectMapper mapper;
	private final String axon;

	ProduitStore(DockerCli docker, Http http, ObjectMapper mapper, DemoProperties properties) {
		this.docker = docker;
		this.http = http;
		this.mapper = mapper;
		this.axon = properties.axonUrl();
	}

	/** The events of one produit, oldest first: "ProduitCreatedEvent, prix 100,00 DT" */
	List<String> events(long produitId) {
		Http.Answer answer = http.get(axon + "/v1/events?context=default&aggregateId=" + produitId, Duration.ofSeconds(15));
		if (!answer.ok()) {
			throw new IllegalStateException("Axon Server ne répond pas (HTTP " + answer.status() + ")");
		}
		return parseEvents(answer.body());
	}

	/** One event per "data:{...}" line; its payload is JSON text inside the JSON */
	List<String> parseEvents(String stream) {
		List<String> events = new ArrayList<>();
		for (String line : stream.split("\n")) {
			if (!line.startsWith("data:{")) {
				continue;
			}
			try {
				JsonNode payload = mapper.readTree(line.substring(5)).path("payload");
				String type = payload.path("type").asText();
				JsonNode data = mapper.readTree(payload.path("data").asText("{}"));
				events.add(type.substring(type.lastIndexOf('.') + 1) + (data.has("prix")
						? String.format(Locale.FRANCE, ", prix %.2f DT", data.path("prix").asDouble()) : ""));
			} catch (JsonProcessingException e) {
				events.add("événement illisible");
			}
		}
		return events;
	}

	/** The produit's row: "P-CQRS | Écran | 100"; empty if there is none */
	String row(long produitId) {
		return sql("SELECT CONCAT_WS(' | ', id_produit, code_produit, prix) FROM produit WHERE id_produit = " + produitId);
	}

	/** Every row, to compare before and after */
	List<String> rows() {
		return sql("SELECT id_produit, code_produit, libelle_produit, prix FROM produit ORDER BY id_produit").lines().toList();
	}

	void backup() {
		sql("DROP TABLE IF EXISTS " + BACKUP + "; CREATE TABLE " + BACKUP + " AS SELECT * FROM produit");
	}

	void corrupt() {
		sql("UPDATE produit SET prix = 0, libelle_produit = '???'");
	}

	/** Safety net, if the replay did not rebuild the rows */
	void restoreBackup() {
		sql("INSERT INTO produit SELECT * FROM " + BACKUP + " ON DUPLICATE KEY UPDATE"
				+ " produit.libelle_produit = VALUES(libelle_produit), produit.prix = VALUES(prix)");
	}

	void dropBackup() {
		sql("DROP TABLE IF EXISTS " + BACKUP);
	}

	/** As produit-service's own MySQL user. Constants and numbers only: no $ and no double quote inside. */
	private String sql(String statement) {
		DockerCli.Result result = docker.sh(Topology.MYSQL,
				"MYSQL_PWD=\"$PRODUIT_DB_PASSWORD\" mysql -u produit -N -B produit_db -e \"" + statement + "\"");
		if (!result.ok()) {
			throw new IllegalStateException("MySQL : " + result.err().strip());
		}
		return result.out().strip();
	}
}
