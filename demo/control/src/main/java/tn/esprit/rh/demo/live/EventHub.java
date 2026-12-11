package tn.esprit.rh.demo.live;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The live stream (Server-Sent Events) of every open console page. Events: "state" (live state) and "run" (the whole
 * run in progress, at each change). A page that connects gets the last event of each kind at once: a reload or a lost
 * connection never loses the run on screen.
 */
@Component
public class EventHub {

	private final Set<SseEmitter> pages = ConcurrentHashMap.newKeySet();
	private final Map<String, Object> last = new LinkedHashMap<>();

	public synchronized SseEmitter connect() {
		SseEmitter page = new SseEmitter(0L);
		page.onCompletion(() -> pages.remove(page));
		page.onError(e -> pages.remove(page));
		pages.add(page);
		last.forEach((event, data) -> send(page, event, data));
		return page;
	}

	public synchronized void publish(String event, Object data) {
		last.put(event, data);
		pages.forEach(page -> send(page, event, data));
	}

	public boolean hasPages() {
		return !pages.isEmpty();
	}

	private void send(SseEmitter page, String event, Object data) {
		try {
			page.send(SseEmitter.event().name(event).data(data, MediaType.APPLICATION_JSON));
		} catch (IOException | IllegalStateException e) {
			pages.remove(page); // closed
		}
	}
}
