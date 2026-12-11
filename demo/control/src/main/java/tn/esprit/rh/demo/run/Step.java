package tn.esprit.rh.demo.run;

import java.util.List;

/**
 * One line of a run, as the console shows it.
 *
 * @param group    the part of the run it belongs to (a run of several actions); null otherwise
 * @param phase    the part of the story; null for an action without phases
 * @param detail   one sentence under the label
 * @param lines    what happened inside, one line each (the tries of a call...)
 * @param tech     the raw technical text, folded in the console
 * @param expected what should happen; null for a plain action
 * @param observed what did happen
 */
public record Step(String group, Phase phase, String label, Status status, String detail, List<Line> lines,
				   String tech, String expected, String observed, long ms) {

	public enum Status {
		RUNNING, PASS, FAIL
	}

	public enum Phase {
		AVANT, PANNE, REACTION, RETOUR
	}

	public record Line(String text, boolean ok) {
	}
}
