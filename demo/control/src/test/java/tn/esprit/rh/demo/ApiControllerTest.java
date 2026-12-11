package tn.esprit.rh.demo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tn.esprit.rh.demo.live.EventHub;
import tn.esprit.rh.demo.overview.ConfigValue;
import tn.esprit.rh.demo.overview.Monitoring;
import tn.esprit.rh.demo.overview.Overview;
import tn.esprit.rh.demo.overview.ResilienceConfig;
import tn.esprit.rh.demo.run.RunService;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ApiController.class)
class ApiControllerTest {

	@Autowired
	private MockMvc mvc;
	@MockitoBean
	private EventHub hub;
	@MockitoBean
	private RunService runs;
	@MockitoBean
	private Overview overview;
	@MockitoBean
	private ResilienceConfig resilienceConfig;
	@MockitoBean
	private ConfigValue configValue;
	@MockitoBean
	private Monitoring monitoring;

	@Test
	void anActionNeedsTheConsoleHeader() throws Exception {
		mvc.perform(post("/api/runs/retour-normal")).andExpect(status().isForbidden());
		verifyNoInteractions(runs);
	}

	@Test
	void oneAnswerPerCase() throws Exception {
		when(runs.start("libre")).thenReturn(RunService.Started.YES);
		when(runs.start("occupe")).thenReturn(RunService.Started.BUSY);
		when(runs.start("inconnu")).thenReturn(RunService.Started.UNKNOWN_ACTION);
		mvc.perform(post("/api/runs/libre").header("X-Demo-Console", "1")).andExpect(status().isAccepted());
		mvc.perform(post("/api/runs/occupe").header("X-Demo-Console", "1")).andExpect(status().isConflict());
		mvc.perform(post("/api/runs/inconnu").header("X-Demo-Console", "1")).andExpect(status().isNotFound());
	}
}
