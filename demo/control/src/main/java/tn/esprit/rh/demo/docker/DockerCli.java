package tn.esprit.rh.demo.docker;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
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

		/** Ready to be used: running, and healthy if it has a health check */
		public boolean ready() {
			return running() && (health.isEmpty() || "healthy".equals(health));
		}
	}

	public List<Container> containers() {
		return parsePs(must(run(Duration.ofSeconds(10), "ps", "-a", "--format", "{{.Names}}\t{{.State}}\t{{.Status}}")));
	}

	public void start(String container) {
		must(run(Duration.ofSeconds(60), "start", container));
	}

	/** Runs a shell script inside a running container */
	public Result sh(String container, String script) {
		return run(Duration.ofSeconds(20), "exec", container, "sh", "-c", script);
	}

	/** Never throws: a failure (docker missing, no answer in time) is a Result with exit -1 */
	public Result run(Duration timeout, String... args) {
		List<String> command = new ArrayList<>();
		command.add("docker");
		command.addAll(List.of(args));
		try {
			Process process = new ProcessBuilder(command).start();
			process.getOutputStream().close();
			// both outputs read while the command runs: a full pipe would block it
			CompletableFuture<String> out = read(process.getInputStream());
			CompletableFuture<String> err = read(process.getErrorStream());
			if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
				process.destroyForcibly();
				return new Result(-1, "", "docker " + args[0] + ": no answer after " + timeout.toSeconds() + " s");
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
