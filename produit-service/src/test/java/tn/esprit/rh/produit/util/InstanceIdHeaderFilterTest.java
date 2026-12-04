package tn.esprit.rh.produit.util;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** #45: the X-Instance-Id header names the instance by the port really in use. */
class InstanceIdHeaderFilterTest {

	private static MockHttpServletResponse filter(MockEnvironment env) throws Exception {
		MockHttpServletResponse response = new MockHttpServletResponse();
		MockFilterChain chain = new MockFilterChain();
		new InstanceIdHeaderFilter(env).doFilter(new MockHttpServletRequest("GET", "/produit/retrieve-all-produits"), response, chain);
		assertNotNull(chain.getRequest(), "the request must go on down the chain");
		return response;
	}

	@Test
	void runningInstanceIsNamedByItsActualPort() throws Exception {
		MockEnvironment env = new MockEnvironment()
				.withProperty("spring.application.name", "produit-service")
				.withProperty("server.port", "8091")
				.withProperty("local.server.port", "8191");   // what Tomcat really bound (2nd instance)

		assertEquals("produit-service:8191", filter(env).getHeader(InstanceIdHeaderFilter.HEADER));
	}

	@Test
	void withoutARunningServerTheConfiguredPortIsUsed() throws Exception {
		MockEnvironment env = new MockEnvironment()
				.withProperty("spring.application.name", "produit-service")
				.withProperty("server.port", "8091");

		assertEquals("produit-service:8091", filter(env).getHeader(InstanceIdHeaderFilter.HEADER));
	}
}
