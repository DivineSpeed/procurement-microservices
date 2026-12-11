package tn.esprit.rh.demo.run;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tn.esprit.rh.demo.live.EventHub;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Runs one action at a time, in the background; its progress goes to the console through the live stream. */
@Service
public class RunService {

	public enum Started {
		YES, BUSY, UNKNOWN_ACTION
	}

	private static final Logger log = LoggerFactory.getLogger(RunService.class);

	private final Map<String, DemoAction> actions;
	private final EventHub hub;
	private final AtomicBoolean busy = new AtomicBoolean();
	private final AtomicLong ids = new AtomicLong();

	public RunService(List<DemoAction> actions, EventHub hub) {
		this.actions = actions.stream().collect(Collectors.toMap(DemoAction::id, Function.identity()));
		this.hub = hub;
	}

	public Started start(String actionId) {
		DemoAction action = actions.get(actionId);
		if (action == null) {
			return Started.UNKNOWN_ACTION;
		}
		if (!busy.compareAndSet(false, true)) {
			return Started.BUSY;
		}
		RunContext context = new RunContext(ids.incrementAndGet(), action, run -> hub.publish("run", run));
		Thread.ofVirtual().name("run-" + actionId).start(() -> execute(action, context));
		return Started.YES;
	}

	private void execute(DemoAction action, RunContext context) {
		log.info("RUN {}: started", action.id());
		try {
			runAndRestore(action, context);
			for (DemoAction part : action.parts()) {
				context.group(part.title());
				runAndRestore(part, context);
			}
		} finally {
			busy.set(false);
			context.finish();
			log.info("RUN {}: {}", action.id(), context.snapshot().status());
		}
	}

	private static void runAndRestore(DemoAction action, RunContext context) {
		attempt(action, () -> action.run(context), context);
		attempt(action, () -> action.restore(context), context);
	}

	@FunctionalInterface
	private interface Part {
		void run() throws Exception;
	}

	private static void attempt(DemoAction action, Part part, RunContext context) {
		try {
			part.run();
		} catch (RunContext.StepFailed e) {
			log.warn("RUN {}: step failed: {}", action.id(), e.getCause().toString());
		} catch (Exception e) {
			log.error("RUN {}: error outside a step", action.id(), e);
			try {
				context.step("Erreur inattendue", step -> {
					throw e;
				});
			} catch (RunContext.StepFailed alreadyShown) {
				// the step shows the message
			}
		}
	}
}
