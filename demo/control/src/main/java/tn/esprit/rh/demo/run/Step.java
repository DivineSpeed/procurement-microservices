package tn.esprit.rh.demo.run;

/**
 * One line of a run, as the console shows it.
 *
 * @param expected what should happen; null for a plain action
 * @param observed what did happen
 */
public record Step(String label, Status status, String detail, String expected, String observed, long ms) {

	public enum Status {
		RUNNING, PASS, FAIL
	}
}
