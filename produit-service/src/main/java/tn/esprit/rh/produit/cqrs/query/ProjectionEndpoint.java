package tn.esprit.rh.produit.cqrs.query;

import lombok.extern.log4j.Log4j2;
import org.axonframework.config.EventProcessingConfiguration;
import org.axonframework.eventhandling.EventTrackerStatus;
import org.axonframework.eventhandling.TrackingEventProcessor;
import org.axonframework.eventhandling.tokenstore.TokenStore;
import org.axonframework.common.transaction.TransactionManager;
import org.springframework.boot.actuate.endpoint.annotation.Endpoint;
import org.springframework.boot.actuate.endpoint.annotation.ReadOperation;
import org.springframework.boot.actuate.endpoint.annotation.WriteOperation;
import org.springframework.boot.actuate.endpoint.web.WebEndpointResponse;
import org.springframework.core.env.Environment;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * /actuator/cqrs (#62): the projection's event processor on THIS instance (port 8091 or 8191; actuators are not routed
 * by the Gateway).
 * GET : which segments this instance processes, their position in the event stream, caught up / replaying.
 * POST {"action":"release","segment":1} : gives the segment up for a short time (2 x the claim interval) so the
 *       other instance claims it (moves a segment by hand when Axon Server does not balance them).
 * POST {"action":"replay"} : rebuilds the read model from the events: processor stopped, tokens reset to the start of
 *       the stream (ProduitProjection's @ResetHandler empties the produit table), processor started again; it then
 *       re-applies every event. Refused (409) unless this instance holds EVERY segment: run it with one instance
 *       (the other would claim a segment between the stop and the reset, and the reset would fail).
 */
@Component
@Endpoint(id = "cqrs")
@Log4j2
public class ProjectionEndpoint {

	private final EventProcessingConfiguration processing;
	private final TokenStore tokenStore;
	private final TransactionManager transactionManager;
	private final Environment environment;

	public ProjectionEndpoint(EventProcessingConfiguration processing, TokenStore tokenStore,
							  TransactionManager transactionManager, Environment environment) {
		this.processing = processing;
		this.tokenStore = tokenStore;
		this.transactionManager = transactionManager;
		this.environment = environment;
	}

	@ReadOperation
	public Map<String, Object> status() {
		TrackingEventProcessor processor = processor();
		Map<String, Object> status = new LinkedHashMap<>();
		status.put("instance", environment.getProperty("spring.application.name") + ":"
				+ environment.getProperty("local.server.port"));
		status.put("processor", ProduitProjection.PROCESSING_GROUP);
		status.put("running", processor.isRunning());
		status.put("replaying", processor.isReplaying());
		status.put("threads", processor.activeProcessorThreads() + "/" + processor.maxCapacity());
		status.put("segments", allSegments());
		List<Map<String, Object>> claimed = new ArrayList<>();
		processor.processingStatus().values().stream()
				.sorted((a, b) -> Integer.compare(a.getSegment().getSegmentId(), b.getSegment().getSegmentId()))
				.forEach(s -> claimed.add(describe(s)));
		status.put("claimedHere", claimed);
		return status;
	}

	@WriteOperation
	public WebEndpointResponse<Map<String, Object>> act(String action, @Nullable Integer segment) {
		return switch (action) {
			case "release" -> release(segment);
			case "replay" -> replay();
			default -> answer(400, "unknown action '" + action + "' (release | replay)");
		};
	}

	private WebEndpointResponse<Map<String, Object>> release(Integer segment) {
		if (segment == null) {
			return answer(400, "release needs a segment");
		}
		TrackingEventProcessor processor = processor();
		if (!processor.processingStatus().containsKey(segment)) {
			return answer(409, "segment " + segment + " is not processed by this instance");
		}
		processor.releaseSegment(segment);
		log.warn("PROJECTION segment {} released by this instance: the other instance can claim it", segment);
		return answer(200, "segment " + segment + " released");
	}

	private WebEndpointResponse<Map<String, Object>> replay() {
		TrackingEventProcessor processor = processor();
		int[] segments = allSegments();
		if (!processor.supportsReset()) {
			return answer(409, "the projection does not support a reset");
		}
		if (processor.processingStatus().size() < segments.length) {
			return answer(409, "this instance processes " + processor.processingStatus().size() + " of "
					+ segments.length + " segments: stop the other instance first, wait for the claim timeout");
		}
		log.warn("PROJECTION replay requested: stop, reset tokens, start");
		processor.shutDown();
		try {
			processor.resetTokens();
		} catch (RuntimeException e) {
			log.error("PROJECTION replay failed, processor restarted without reset: {}", e.getMessage());
			processor.start();
			return answer(409, "reset failed: " + e.getMessage());
		}
		processor.start();
		return answer(200, "replay started: the read model is rebuilt from the events");
	}

	private TrackingEventProcessor processor() {
		return processing.eventProcessor(ProduitProjection.PROCESSING_GROUP, TrackingEventProcessor.class)
				.orElseThrow(() -> new IllegalStateException(
						"no tracking processor " + ProduitProjection.PROCESSING_GROUP));
	}

	private int[] allSegments() {
		int[] segments = transactionManager.fetchInTransaction(
				() -> tokenStore.fetchSegments(ProduitProjection.PROCESSING_GROUP));
		Arrays.sort(segments);
		return segments;
	}

	private static Map<String, Object> describe(EventTrackerStatus s) {
		Map<String, Object> segment = new LinkedHashMap<>();
		segment.put("segment", s.getSegment().getSegmentId());
		segment.put("caughtUp", s.isCaughtUp());
		// Axon's meaning (StreamingEventProcessor.isReplaying, javap): replaying = on a replay token AND not caught up.
		// replayToken alone stays true after a replay until the first event AFTER the reset point (isStrictlyAfter in
		// ReplayToken.advancedTo): caught up and done, just no new event yet.
		segment.put("replaying", s.isReplaying() && !s.isCaughtUp());
		segment.put("replayToken", s.isReplaying());
		segment.put("position", s.getCurrentPosition().isPresent() ? s.getCurrentPosition().getAsLong() : null);
		if (s.isErrorState()) {
			segment.put("error", String.valueOf(s.getError()));
		}
		return segment;
	}

	private static WebEndpointResponse<Map<String, Object>> answer(int status, String message) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("result", message);
		return new WebEndpointResponse<>(body, status);
	}
}
