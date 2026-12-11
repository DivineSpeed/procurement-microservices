package tn.esprit.rh.demo.run;

import java.util.List;

/**
 * One line of a run, as the console shows it.
 *
 * @param group    the part of the run it belongs to (a run of several actions); null otherwise
 * @param phase    the part of the story; null for an action without phases
 * @param detail   one sentence under the label
 * @param lines    what happened inside, one line each (the tries of a call...)
 * @param bars     a quantity per thing, drawn as bars (requests per instance)
 * @param trace    a request's trace, drawn as a waterfall
 * @param tech     the raw technical text, folded in the console
 * @param expected what should happen; null when there is nothing to compare with
 * @param observed what did happen
 */
public record Step(String group, Phase phase, String label, Status status, String detail, List<Line> lines,
				   List<Bar> bars, Trace trace, String tech, String expected, String observed, long ms) {

	public enum Status {
		RUNNING, PASS, FAIL
	}

	public enum Phase {
		AVANT, DEMO, PANNE, REACTION, RETOUR
	}

	public record Bar(String label, long value) {
	}

	/** The spans: parents before their children, in time order */
	public record Trace(String id, List<Span> spans) {
	}

	/** error: in plain words, null if it went well */
	public record Span(String service, String label, int depth, long startMs, long ms, String error) {
	}

	public record Line(String text, boolean ok) {
	}
}
