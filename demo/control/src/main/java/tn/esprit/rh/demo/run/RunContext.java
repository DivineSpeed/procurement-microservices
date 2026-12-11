package tn.esprit.rh.demo.run;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** What an action uses to report its steps. Each change is published to the console. */
public class RunContext {

	/** A step failed and already shows why: the action stops there (its restore() still runs). */
	static class StepFailed extends RuntimeException {
		private static final long serialVersionUID = 1L;

		StepFailed(Throwable cause) {
			super(cause);
		}
	}

	@FunctionalInterface
	public interface Body<T> {
		T run(StepHandle step) throws Exception;
	}

	/** A step that returns nothing */
	@FunctionalInterface
	public interface Task {
		void run(StepHandle step) throws Exception;
	}

	@FunctionalInterface
	public interface Condition {
		/** null once the condition is met, else what is still missing (shown live) */
		String missing() throws Exception;
	}

	/** The step being run */
	public final class StepHandle {
		private final String inGroup = group;
		private final Step.Phase inPhase = phase;
		private final String label;
		private final long start = System.nanoTime();
		private final List<Step.Line> lines = new ArrayList<>();
		private Step.Status status = Step.Status.RUNNING;
		private String detail;
		private List<Step.Bar> bars = List.of();
		private Step.Trace trace;
		private String tech;
		private String expected;
		private String observed;
		private long ms;

		private StepHandle(String label) {
			this.label = label;
		}

		/** One sentence under the label; can change while the step runs */
		public void detail(String detail) {
			change(() -> this.detail = detail);
		}

		/** One thing that happened inside the step */
		public void line(String text, boolean ok) {
			change(() -> lines.add(new Step.Line(text, ok)));
		}

		/** A quantity per thing, drawn as bars; replaces the previous ones */
		public void bars(List<Step.Bar> bars) {
			change(() -> this.bars = bars);
		}

		public void trace(Step.Trace trace) {
			change(() -> this.trace = trace);
		}

		/** The raw technical text, folded in the console */
		public void tech(String tech) {
			change(() -> this.tech = tech);
		}

		/** Expected (null: only a result to show) against observed. Not ok: the step is a failure, but the action goes on. */
		public void check(String expected, String observed, boolean ok) {
			change(() -> {
				this.expected = expected;
				this.observed = observed;
				if (!ok) {
					status = Step.Status.FAIL;
				}
			});
		}

		private void end(String error) {
			change(() -> {
				ms = elapsed(start);
				if (error != null) {
					detail = error;
					status = Step.Status.FAIL;
				} else if (status == Step.Status.RUNNING) {
					status = Step.Status.PASS;
				}
			});
		}

		private Step snapshot() {
			return new Step(inGroup, inPhase, label, status, detail, List.copyOf(lines), bars, trace, tech, expected, observed, ms);
		}
	}

	private final long id;
	private final DemoAction action;
	private final Consumer<Run> publisher;
	private final Instant startedAt = Instant.now();
	private final long startNanos = System.nanoTime();
	/** Also the lock of everything that changes */
	private final List<StepHandle> steps = new ArrayList<>();
	private Step.Status status = Step.Status.RUNNING;
	private String group;
	private Step.Phase phase;

	RunContext(long id, DemoAction action, Consumer<Run> publisher) {
		this.id = id;
		this.action = action;
		this.publisher = publisher;
	}

	/** The next steps belong to this part of the run */
	void group(String group) {
		this.group = group;
		this.phase = null;
	}

	/** The next steps belong to this part of the story */
	public void phase(Step.Phase phase) {
		this.phase = phase;
	}

	public void task(String label, Task task) {
		step(label, step -> {
			task.run(step);
			return null;
		});
	}

	public <T> T step(String label, Body<T> body) {
		StepHandle handle = new StepHandle(label);
		change(() -> steps.add(handle));
		try {
			T result = body.run(handle);
			handle.end(null);
			return result;
		} catch (Exception e) {
			if (e instanceof InterruptedException) {
				Thread.currentThread().interrupt();
			}
			handle.end(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
			throw new StepFailed(e);
		}
	}

	/** Waits inside a step, showing what is still missing; fails after the timeout. */
	public void waitFor(StepHandle step, Duration timeout, Condition condition) throws Exception {
		long end = System.nanoTime() + timeout.toNanos();
		String missing;
		while ((missing = condition.missing()) != null) {
			if (System.nanoTime() > end) {
				throw new IllegalStateException(missing + " (toujours le cas après " + timeout.toSeconds() + " s)");
			}
			step.detail(missing);
			Thread.sleep(1000);
		}
		step.detail(null);
	}

	/** Ends the run: FAIL if any step failed. */
	void finish() {
		change(() -> status = steps.stream().anyMatch(s -> s.status == Step.Status.FAIL) ? Step.Status.FAIL
				: Step.Status.PASS);
	}

	Run snapshot() {
		synchronized (steps) {
			return new Run(id, action.id(), action.title(), status, startedAt, elapsed(startNanos),
					steps.stream().map(StepHandle::snapshot).toList());
		}
	}

	private void change(Runnable change) {
		synchronized (steps) {
			change.run();
		}
		publisher.accept(snapshot());
	}

	private static long elapsed(long start) {
		return (System.nanoTime() - start) / 1_000_000;
	}
}
