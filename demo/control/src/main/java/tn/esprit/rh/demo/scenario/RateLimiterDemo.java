package tn.esprit.rh.demo.scenario;

import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.DemoProperties;
import tn.esprit.rh.demo.http.Http;
import tn.esprit.rh.demo.run.DemoAction;
import tn.esprit.rh.demo.run.RunContext;
import tn.esprit.rh.demo.run.Step;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

/** 10 requests at once on one produit-service instance, which accepts 5 per second. */
@Component
class RateLimiterDemo implements DemoAction {

	private static final int REQUESTS = 10;

	private final Http http;
	private final String url;

	RateLimiterDemo(Http http, DemoProperties properties) {
		this.http = http;
		// straight to one instance: the limit is per instance, and the Gateway would share the requests between two
		this.url = properties.produitUrls().getFirst() + "/produit/retrieve-all-produits";
	}

	@Override
	public String id() {
		return "resilience-limite";
	}

	@Override
	public String title() {
		return "Rate Limiter : 5 requêtes par seconde";
	}

	@Override
	public void run(RunContext context) {
		context.phase(Step.Phase.AVANT);
		context.task("Une instance de produit-service est prête, aucune requête en cours", step -> {
			int status = get().status();
			if (status != 200 && status != 429) {
				throw new IllegalStateException("produit-service ne répond pas (HTTP " + status
						+ "). Cliquez d'abord sur Retour à la normale.");
			}
			Thread.sleep(1200);
		});
		context.phase(Step.Phase.REACTION);
		context.task("10 requêtes arrivent en même temps", step -> {
			List<Http.Answer> answers = burst();
			if (count(answers, 200) != 5) {
				// the burst fell on the change of second: once more
				Thread.sleep(1200);
				answers = burst();
			}
			long accepted = count(answers, 200);
			long refused = count(answers, 429);
			step.line(accepted + " requêtes acceptées (HTTP 200)", true);
			step.line(refused + " requêtes refusées (HTTP 429 Too Many Requests)", false);
			answers.stream().filter(a -> a.status() == 429).findFirst().ifPresent(a ->
					step.detail("Réponse aux refus : réessayez dans " + a.headers().getOrDefault("Retry-After", "?") + " s"));
			step.check("5 acceptées, 5 refusées", accepted + " acceptées, " + refused + " refusées",
					accepted == 5 && refused == 5);
		});
		context.phase(Step.Phase.RETOUR);
		context.task("Une seconde plus tard, les requêtes passent de nouveau", step -> {
			Thread.sleep(1200);
			int status = get().status();
			step.check("HTTP 200", "HTTP " + status, status == 200);
		});
	}

	private Http.Answer get() {
		return http.get(url, Duration.ofSeconds(10));
	}

	private List<Http.Answer> burst() {
		List<CompletableFuture<Http.Answer>> calls = IntStream.range(0, REQUESTS)
				.mapToObj(i -> CompletableFuture.supplyAsync(this::get, task -> Thread.ofVirtual().start(task))).toList();
		return calls.stream().map(CompletableFuture::join).toList();
	}

	private static long count(List<Http.Answer> answers, int status) {
		return answers.stream().filter(a -> a.status() == status).count();
	}
}
