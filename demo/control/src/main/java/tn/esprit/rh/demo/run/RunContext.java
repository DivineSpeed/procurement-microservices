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

	@FunctionalInterface
	public interface Condition {
		/** null once the condition is met, else what is still missing (shown live) */
		String missing() throws Exception;
	}

	/** The step being run */
	public final class StepHandle {
		private final int index;
		private final long start = System.nanoTime();

		private StepHandle(int index) {
			this.index = index;
		}

		/** Text under the label; can change while the step runs */
		public void detail(String detail) {
			Step s = get();
			set(new Step(s.label(), s.status(), detail, s.expected(), s.observed(), elapsed(start)));
		}

		/** Expected against observed. Not ok: the step is a failure, but the action goes on. */
		public void check(String expected, String observed, boolean ok) {
			Step s = get();
			set(new Step(s.label(), ok ? s.status() : Step.Status.FAIL, s.detail(), expected, observed, elapsed(start)));
		}

		private void end(Step.Status status, String detail) {
			Step s = get();
			Step.Status end = s.status() == Step.Status.FAIL ? Step.Status.FAIL : status;
			set(new Step(s.label(), end, detail == null ? s.detail() : detail, s.expected(), s.observed(),
					elapsed(start)));
		}

		private Step get() {
			synchronized (steps) {
				return steps.get(index);
			}
		}

		private void set(Step step) {
			synchronized (steps) {
				steps.set(index, step);
			}
			publish();
		}
	}

	private final long id;
	private final DemoAction action;
	private final Consumer<Run> publisher;
	private final Instant startedAt = Instant.now();
	private final long startNanos = System.nanoTime();
	private final List<Step> steps = new ArrayList<>();
	private Step.Status status = Step.Status.RUNNING;

	RunContext(long id, DemoAction action, Consumer<Run> publisher) {
		this.id = id;
		this.action = action;
		this.publisher = publisher;
	}

	public <T> T step(String label, Body<T> body) {
		StepHandle handle;
		synchronized (steps) {
			steps.add(new Step(label, Step.Status.RUNNING, null, null, null, 0));
			handle = new StepHandle(steps.size() - 1);
		}
		publish();
		try {
			T result = body.run(handle);
			handle.end(Step.Status.PASS, null);
			return result;
		} catch (Exception e) {
			if (e instanceof InterruptedException) {
				Thread.currentThread().interrupt();
			}
			handle.end(Step.Status.FAIL, e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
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
	}

	/** Ends the run: FAIL if any step failed. */
	void finish() {
		synchronized (steps) {
			boolean failed = steps.stream().anyMatch(s -> s.status() == Step.Status.FAIL);
			status = failed ? Step.Status.FAIL : Step.Status.PASS;
		}
		publish();
	}

	Run snapshot() {
		synchronized (steps) {
			return new Run(id, action.id(), action.title(), status, startedAt, elapsed(startNanos), List.copyOf(steps));
		}
	}

	private void publish() {
		publisher.accept(snapshot());
	}

	private static long elapsed(long start) {
		return (System.nanoTime() - start) / 1_000_000;
	}
}
