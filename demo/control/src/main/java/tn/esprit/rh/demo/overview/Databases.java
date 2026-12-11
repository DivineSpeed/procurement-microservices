package tn.esprit.rh.demo.overview;

import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.Topology;
import tn.esprit.rh.demo.docker.DockerCli;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * "One independent database per microservice", proved: each service's own MySQL user reads its tables and is refused
 * on the three other databases. The SQL runs inside the MySQL container, whose environment holds the passwords.
 */
@Component
public class Databases {

	/** refused: MySQL denied access (error 1044); notRefused: it did not (a problem) */
	public record Database(String name, String user, Map<String, Integer> rows, List<String> refused,
						   List<String> notRefused, boolean isolated) {
	}

	private static final Map<String, List<String>> TABLES = new LinkedHashMap<>();

	static {
		TABLES.put("produit", List.of("produit", "stock", "categorie_produit"));
		TABLES.put("fournisseur", List.of("fournisseur", "secteur_activite"));
		TABLES.put("operateur", List.of("operateur"));
		TABLES.put("facture", List.of("facture", "detail_facture", "reglement"));
	}

	private final DockerCli docker;

	public Databases(DockerCli docker) {
		this.docker = docker;
	}

	public List<Database> read() {
		DockerCli.Result result = docker.sh(Topology.MYSQL, script());
		if (!result.ok()) {
			throw new IllegalStateException("MySQL ne répond pas : " + result.err().strip());
		}
		return parse(result.out());
	}

	/** Prints ROW|user|table|count, and USE|user|other database|MySQL error number (0 = not refused) */
	static String script() {
		StringBuilder sh = new StringBuilder();
		TABLES.forEach((user, tables) -> {
			String mysql = "MYSQL_PWD=\"$" + user.toUpperCase(Locale.ROOT) + "_DB_PASSWORD\" mysql -u " + user + " -N -B ";
			List<String> counts = tables.stream()
					.map(table -> "SELECT CONCAT('ROW|" + user + "|" + table + "|', COUNT(*)) FROM " + table).toList();
			sh.append(mysql).append(user).append("_db -e \"").append(String.join(" UNION ALL ", counts))
					.append("\" || exit 1\n");
			TABLES.keySet().stream().filter(other -> !other.equals(user)).forEach(other ->
					sh.append("e=$(").append(mysql).append("-e 'USE ").append(other)
							.append("_db' 2>&1 | sed -n 's/^ERROR \\([0-9]*\\).*/\\1/p'); echo \"USE|").append(user)
							.append('|').append(other).append("_db|${e:-0}\"\n"));
		});
		return sh.toString();
	}

	static List<Database> parse(String output) {
		List<Database> databases = new ArrayList<>();
		for (String user : TABLES.keySet()) {
			Map<String, Integer> rows = new LinkedHashMap<>();
			List<String> refused = new ArrayList<>();
			List<String> notRefused = new ArrayList<>();
			for (String line : output.split("\n")) {
				String[] part = line.strip().split("\\|");
				if (part.length != 4 || !part[1].equals(user)) {
					continue;
				}
				if (part[0].equals("ROW")) {
					rows.put(part[2], Integer.valueOf(part[3]));
				} else if (part[3].equals("1044")) {
					refused.add(part[2]);
				} else {
					notRefused.add(part[2]);
				}
			}
			boolean isolated = notRefused.isEmpty() && refused.size() == TABLES.size() - 1;
			databases.add(new Database(user + "_db", user, rows, refused, notRefused, isolated));
		}
		return databases;
	}
}
