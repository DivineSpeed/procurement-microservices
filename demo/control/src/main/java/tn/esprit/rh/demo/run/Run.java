package tn.esprit.rh.demo.run;

import java.time.Instant;
import java.util.List;

/** A snapshot of one run of an action, sent whole to the console at each change. */
public record Run(long id, String action, String title, Step.Status status, Instant startedAt, long ms,
				  List<Step> steps) {
}
