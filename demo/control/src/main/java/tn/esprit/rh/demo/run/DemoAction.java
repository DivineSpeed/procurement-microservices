package tn.esprit.rh.demo.run;

/** One button of the console: a Spring bean. The console can only name one of them. */
public interface DemoAction {

	String id();

	/** Shown in the console, in French */
	String title();

	void run(RunContext context) throws Exception;

	/** Puts the normal state back. Always called, also after a failure. */
	default void restore(RunContext context) throws Exception {
	}
}
