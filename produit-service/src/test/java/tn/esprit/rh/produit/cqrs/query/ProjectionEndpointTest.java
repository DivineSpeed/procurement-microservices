package tn.esprit.rh.produit.cqrs.query;

import org.axonframework.common.transaction.NoTransactionManager;
import org.axonframework.config.EventProcessingConfiguration;
import org.axonframework.eventhandling.EventTrackerStatus;
import org.axonframework.eventhandling.Segment;
import org.axonframework.eventhandling.TrackingEventProcessor;
import org.axonframework.eventhandling.tokenstore.TokenStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.actuate.endpoint.web.WebEndpointResponse;
import org.springframework.mock.env.MockEnvironment;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** /actuator/cqrs: status of this instance's segments, release of a segment, replay only with every segment. */
@ExtendWith(MockitoExtension.class)
class ProjectionEndpointTest {

	private static final String PROCESSOR = ProduitProjection.PROCESSING_GROUP;

	@Mock
	private EventProcessingConfiguration processing;
	@Mock
	private TokenStore tokenStore;
	@Mock
	private TrackingEventProcessor processor;

	private ProjectionEndpoint endpoint;

	@BeforeEach
	void setUp() {
		MockEnvironment environment = new MockEnvironment()
				.withProperty("spring.application.name", "produit-service")
				.withProperty("local.server.port", "8091");
		endpoint = new ProjectionEndpoint(processing, tokenStore, NoTransactionManager.INSTANCE, environment);
		// lenient: an unknown action never looks the processor up
		lenient().when(processing.eventProcessor(PROCESSOR, TrackingEventProcessor.class)).thenReturn(Optional.of(processor));
	}

	private static EventTrackerStatus segment(int id, long position) {
		EventTrackerStatus status = mock(EventTrackerStatus.class);
		lenient().when(status.getSegment()).thenReturn(Segment.computeSegment(id, 0, 1));
		lenient().when(status.isCaughtUp()).thenReturn(true);
		lenient().when(status.getCurrentPosition()).thenReturn(OptionalLong.of(position));
		return status;
	}

	private void holds(int... ids) {
		Map<Integer, EventTrackerStatus> claimed = new java.util.HashMap<>();
		for (int id : ids) {
			claimed.put(id, segment(id, 11));
		}
		when(processor.processingStatus()).thenReturn(claimed);
	}

	@Test
	@SuppressWarnings("unchecked")
	void statusShowsTheSegmentsThisInstanceProcesses() {
		when(tokenStore.fetchSegments(PROCESSOR)).thenReturn(new int[]{1, 0});
		holds(1);

		Map<String, Object> status = endpoint.status();

		assertEquals("produit-service:8091", status.get("instance"));
		assertArrayEquals(new int[]{0, 1}, (int[]) status.get("segments"));
		List<Map<String, Object>> claimed = (List<Map<String, Object>>) status.get("claimedHere");
		assertEquals(1, claimed.size());
		assertEquals(1, claimed.get(0).get("segment"));
		assertEquals(11L, claimed.get(0).get("position"));
		assertEquals(true, claimed.get(0).get("caughtUp"));
	}

	@Test
	@SuppressWarnings("unchecked")
	void aCaughtUpSegmentStillOnItsReplayTokenIsNotReplaying() {
		// seen live after a replay: replay token kept until the first new event, but nothing left to replay
		when(tokenStore.fetchSegments(PROCESSOR)).thenReturn(new int[]{0});
		EventTrackerStatus status = segment(0, 18);
		when(status.isReplaying()).thenReturn(true);
		when(processor.processingStatus()).thenReturn(Map.of(0, status));

		Map<String, Object> segment = ((List<Map<String, Object>>) endpoint.status().get("claimedHere")).get(0);

		assertEquals(false, segment.get("replaying"));
		assertEquals(true, segment.get("replayToken"));
	}

	@Test
	void releaseGivesUpAHeldSegment() {
		holds(0, 1);

		assertEquals(200, endpoint.act("release", 1).getStatus());

		verify(processor).releaseSegment(1);
	}

	@Test
	void releaseOfASegmentNotHeldHereIsRefused() {
		holds(0);

		assertEquals(409, endpoint.act("release", 1).getStatus());
		assertEquals(400, endpoint.act("release", null).getStatus());

		verify(processor, never()).releaseSegment(anyInt());
	}

	@Test
	void replayWithEverySegmentStopsResetsAndStarts() {
		when(tokenStore.fetchSegments(PROCESSOR)).thenReturn(new int[]{0, 1});
		when(processor.supportsReset()).thenReturn(true);
		holds(0, 1);

		WebEndpointResponse<Map<String, Object>> answer = endpoint.act("replay", null);

		assertEquals(200, answer.getStatus());
		InOrder order = inOrder(processor);
		order.verify(processor).shutDown();
		order.verify(processor).resetTokens();
		order.verify(processor).start();
	}

	@Test
	void replayIsRefusedWhileAnotherInstanceHoldsASegment() {
		when(tokenStore.fetchSegments(PROCESSOR)).thenReturn(new int[]{0, 1});
		when(processor.supportsReset()).thenReturn(true);
		holds(0);

		WebEndpointResponse<Map<String, Object>> answer = endpoint.act("replay", null);

		assertEquals(409, answer.getStatus());
		assertTrue(String.valueOf(answer.getBody().get("result")).contains("1 of 2"));
		verify(processor, never()).shutDown();
	}

	@Test
	void aFailedResetRestartsTheProcessor() {
		when(tokenStore.fetchSegments(PROCESSOR)).thenReturn(new int[]{0, 1});
		when(processor.supportsReset()).thenReturn(true);
		holds(0, 1);
		doThrow(new IllegalStateException("segment 1 claimed by another node")).when(processor).resetTokens();

		assertEquals(409, endpoint.act("replay", null).getStatus());

		verify(processor).start();
	}

	@Test
	void unknownActionIsA400() {
		assertEquals(400, endpoint.act("explode", null).getStatus());
	}
}
