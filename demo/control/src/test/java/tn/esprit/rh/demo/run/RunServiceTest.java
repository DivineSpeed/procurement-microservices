package tn.esprit.rh.demo.run;

import org.junit.jupiter.api.Test;
import tn.esprit.rh.demo.live.EventHub;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class RunServiceTest {

	private final LinkedBlockingQueue<Run> published = new LinkedBlockingQueue<>();
	private final EventHub hub = new EventHub() {
		@Override
		public synchronized void publish(String event, Object data) {
			published.add((Run) data);
		}
	};

	private abstract static class TestAction implements DemoAction {
		@Override
		public String id() {
			return "test";
		}

		@Override
		public String title() {
			return "Test";
		}
	}

	private RunService service(DemoAction action) {
		return new RunService(List.of(action), hub);
	}

	private Run finishedRun() throws InterruptedException {
		while (true) {
			Run run = published.poll(5, TimeUnit.SECONDS);
			assertThat(run).as("a finished run, published within 5 s").isNotNull();
			if (run.status() != Step.Status.RUNNING) {
				return run;
			}
		}
	}

	@Test
	void publishesEachStepThenPasses() throws Exception {
		RunService service = service(new TestAction() {
			@Override
			public void run(RunContext context) {
				context.step("un", step -> {
					step.check("202", "202", true);
					return null;
				});
			}
		});

		assertThat(service.start("test")).isEqualTo(RunService.Started.YES);
		Run run = finishedRun();
		assertThat(run.status()).isEqualTo(Step.Status.PASS);
		assertThat(run.steps()).singleElement().satisfies(step -> {
			assertThat(step.status()).isEqualTo(Step.Status.PASS);
			assertThat(step.observed()).isEqualTo("202");
		});
	}

	@Test
	void aFailedStepStopsTheActionButTheNormalStateIsStillRestored() throws Exception {
		AtomicBoolean restored = new AtomicBoolean();
		RunService service = service(new TestAction() {
			@Override
			public void run(RunContext context) {
				context.step("casse", step -> {
					throw new IllegalStateException("panne");
				});
				context.step("jamais", step -> null);
			}

			@Override
			public void restore(RunContext context) {
				context.step("restaure", step -> {
					restored.set(true);
					return null;
				});
			}
		});

		service.start("test");
		Run run = finishedRun();
		assertThat(run.status()).isEqualTo(Step.Status.FAIL);
		assertThat(run.steps()).extracting(Step::label).containsExactly("casse", "restaure");
		assertThat(run.steps().getFirst().detail()).isEqualTo("panne");
		assertThat(restored).isTrue();
	}

	@Test
	void aFailedCheckFailsTheRunButTheNextStepsGoOn() throws Exception {
		RunService service = service(new TestAction() {
			@Override
			public void run(RunContext context) {
				context.step("vérifie", step -> {
					step.check("202", "503", false);
					return null;
				});
				context.step("suite", step -> null);
			}
		});

		service.start("test");
		Run run = finishedRun();
		assertThat(run.status()).isEqualTo(Step.Status.FAIL);
		assertThat(run.steps()).extracting(Step::status).containsExactly(Step.Status.FAIL, Step.Status.PASS);
	}

	@Test
	void runsEveryPartEvenAfterAFailedOne() throws Exception {
		DemoAction broken = new TestAction() {
			@Override
			public void run(RunContext context) {
				context.step("casse", step -> {
					throw new IllegalStateException("panne");
				});
			}
		};
		DemoAction good = new TestAction() {
			@Override
			public String title() {
				return "Bon";
			}

			@Override
			public void run(RunContext context) {
				context.step("marche", step -> null);
			}
		};
		RunService service = service(new TestAction() {
			@Override
			public void run(RunContext context) {
				// only its parts
			}

			@Override
			public List<DemoAction> parts() {
				return List.of(broken, good);
			}
		});

		service.start("test");
		Run run = finishedRun();
		assertThat(run.status()).isEqualTo(Step.Status.FAIL);
		assertThat(run.steps()).extracting(Step::group).containsExactly("Test", "Bon");
		assertThat(run.steps()).extracting(Step::status).containsExactly(Step.Status.FAIL, Step.Status.PASS);
	}

	@Test
	void oneRunAtATime() throws Exception {
		CountDownLatch release = new CountDownLatch(1);
		RunService service = service(new TestAction() {
			@Override
			public void run(RunContext context) throws Exception {
				release.await();
			}
		});

		assertThat(service.start("test")).isEqualTo(RunService.Started.YES);
		assertThat(service.start("test")).isEqualTo(RunService.Started.BUSY);
		assertThat(service.start("inconnue")).isEqualTo(RunService.Started.UNKNOWN_ACTION);
		release.countDown();
		finishedRun();
		assertThat(service.start("test")).isEqualTo(RunService.Started.YES);
	}
}
