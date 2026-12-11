package tn.esprit.rh.demo.docker;

import org.springframework.stereotype.Component;
import tn.esprit.rh.demo.Topology;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * The host's Docker, through the docker CLI and the mounted socket. Arguments go as a list (no shell on our side) and
 * every caller passes constants: nothing typed in the browser reaches a command line.
 */
@Component
public class DockerCli {

	public record Result(int exit, String out, String err) {
		public boolean ok() {
			return exit == 0;
		}
	}

	/** state: running, exited...; health: healthy, unhealthy, starting, or "" without a health check */
	public record Container(String name, String state, String health) {
		public boolean running() {
			return "running".equals(state);
		}

		/**
		 * Ready to be used: running and healthy. Every container has a health check except some monitoring ones: for the
		 * others, no health means "just started" (docker ps shows none in the first instants of a start).
		 */
		public boolean ready() {
			return running() && ("healthy".equals(health) || health.isEmpty() && Topology.MONITORING.contains(name));
		}
	}

	public List<Container> containers() {
		return parsePs(must(run(Duration.ofSeconds(10), "ps", "-a", "--format", "{{.Names}}\t{{.State}}\t{{.Status}}")));
	}

	public void start(String container) {
		must(run(Duration.ofSeconds(60), "start", container));
	}

	/** Graceful stop: up to the container's own grace period (60 s for MySQL) */
	public void stop(String container) {
		must(run(Duration.ofSeconds(90), "stop", container));
	}

	/** As a crash (SIGKILL): it does not leave Eureka, and Docker does not restart it */
	public void kill(String container) {
		must(run(Duration.ofSeconds(30), "kill", container));
	}

	/** Deletes a container, running or not; nothing to do if there is none */
	public void remove(String container) {
		run(Duration.ofSeconds(30), "rm", "-f", container);
	}

	/** How many times Docker restarted it by itself; docker start sets it back to 0 */
	public int restarts(String container) {
		return Integer.parseInt(must(run(Duration.ofSeconds(10), "inspect", "-f", "{{.RestartCount}}", container)).strip());
	}

	/** When the container last started: it changes with every restart */
	public String startedAt(String container) {
		return must(run(Duration.ofSeconds(10), "inspect", "-f", "{{.State.StartedAt}}", container)).strip();
	}

	/**
	 * A second container from the same image, network and environment as an existing one, with one variable changed.
	 * The values (a DB password) go through the CLI's own environment, never on its command line.
	 */
	public void copy(String original, String name, String network, String variable, String value) {
		String image = must(run(Duration.ofSeconds(10), "inspect", "-f", "{{.Config.Image}}", original)).strip();
		Map<String, String> environment = new LinkedHashMap<>();
		must(run(Duration.ofSeconds(10), "inspect", "-f", "{{range .Config.Env}}{{println .}}{{end}}", original)).lines()
				.filter(line -> line.contains("=") && !line.startsWith("PATH="))
				.forEach(line -> environment.put(line.substring(0, line.indexOf('=')), line.substring(line.indexOf('=') + 1)));
		environment.put(variable, value);
		List<String> args = new ArrayList<>(List.of("run", "-d", "--name", name, "--network", network, "--memory", "512m"));
		environment.keySet().forEach(key -> args.addAll(List.of("-e", key)));
		args.add(image);
		must(run(Duration.ofSeconds(60), environment, args));
	}

	/** Runs a shell script inside a running container */
	public Result sh(String container, String script) {
		return run(Duration.ofSeconds(20), "exec", container, "sh", "-c", script);
	}

	/** Never throws: a failure (docker missing, no answer in time) is a Result with exit -1 */
	public Result run(Duration timeout, String... args) {
		return run(timeout, Map.of(), List.of(args));
	}

	private Result run(Duration timeout, Map<String, String> environment, List<String> args) {
		List<String> command = new ArrayList<>();
		command.add("docker");
		command.addAll(args);
		try {
			ProcessBuilder builder = new ProcessBuilder(command);
			builder.environment().putAll(environment);
			Process process = builder.start();
			process.getOutputStream().close();
			// both outputs read while the command runs: a full pipe would block it
			CompletableFuture<String> out = read(process.getInputStream());
			CompletableFuture<String> err = read(process.getErrorStream());
			if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
				process.destroyForcibly();
				return new Result(-1, "", "docker " + args.getFirst() + ": no answer after " + timeout.toSeconds() + " s");
			}
			return new Result(process.exitValue(), out.join(), err.join());
		} catch (IOException e) {
			return new Result(-1, "", e.getMessage());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return new Result(-1, "", "interrupted");
		}
	}

	private static String must(Result result) {
		if (!result.ok()) {
			throw new IllegalStateException("docker: " + result.err().strip());
		}
		return result.out();
	}

	private static CompletableFuture<String> read(InputStream stream) {
		CompletableFuture<String> text = new CompletableFuture<>();
		Thread.ofVirtual().start(() -> {
			try (stream) {
				text.complete(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
			} catch (IOException e) {
				text.complete("");
			}
		});
		return text;
	}

	static List<Container> parsePs(String output) {
		List<Container> containers = new ArrayList<>();
		for (String line : output.split("\n")) {
			String[] parts = line.strip().split("\t");
			if (parts.length < 2) {
				continue;
			}
			String status = parts.length > 2 ? parts[2] : "";
			String health = status.contains("(unhealthy)") ? "unhealthy"
					: status.contains("(healthy)") ? "healthy"
					: status.contains("(health: starting)") ? "starting" : "";
			containers.add(new Container(parts[0], parts[1], health));
		}
		return containers;
	}
}
