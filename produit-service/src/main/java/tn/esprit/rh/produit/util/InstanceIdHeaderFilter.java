package tn.esprit.rh.produit.util;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Load balancing proof (#45): every answer says which produit-service instance produced it,
 *   X-Instance-Id: produit-service:8191
 * (the end of the instance id Eureka shows). Visible through the Gateway, in Postman or curl: with two instances,
 * consecutive calls alternate between them (round robin).
 * Set BEFORE the rest of the chain, so errors (429, 500, chaos assaults) carry it too.
 */
@Component
public class InstanceIdHeaderFilter extends OncePerRequestFilter {

	public static final String HEADER = "X-Instance-Id";

	private final Environment environment;

	public InstanceIdHeaderFilter(Environment environment) {
		this.environment = environment;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		response.setHeader(HEADER, instanceId());
		chain.doFilter(request, response);
	}

	/**
	 * application name + the port really in use: local.server.port (set once Tomcat is started; the right value even
	 * with server.port=0), else the configured server.port (tests without a real server).
	 */
	String instanceId() {
		String port = environment.getProperty("local.server.port", environment.getProperty("server.port", "?"));
		return environment.getProperty("spring.application.name", "produit-service") + ":" + port;
	}
}
