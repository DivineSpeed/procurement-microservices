package tn.esprit.rh.demo.run;

import java.util.List;

/** One button of the console: a Spring bean. The console can only name one of them. */
public interface DemoAction {

	String id();

	/** Shown in the console, in French */
	String title();

	void run(RunContext context) throws Exception;

	/** Not empty: this action only runs these ones, one after the other (a failure does not stop the next ones). */
	default List<DemoAction> parts() {
		return List.of();
	}

	/** Puts the normal state back. Always called, also after a failure. */
	default void restore(RunContext context) throws Exception {
	}
}
