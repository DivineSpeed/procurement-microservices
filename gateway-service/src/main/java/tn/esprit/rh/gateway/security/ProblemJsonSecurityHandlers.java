package tn.esprit.rh.gateway.security;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.security.web.server.authorization.ServerAccessDeniedHandler;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * #13: the Gateway's answers when security refuses a request, in the same RFC 7807 shape as the services' errors
 * (application/problem+json), plus the {@code WWW-Authenticate} header that RFC 6750 requires for bearer tokens:
 * <ul>
 *   <li>401: no token, or a token that is not valid (signature, issuer, audience, expired):
 *       {@code WWW-Authenticate: Bearer} / {@code Bearer error="invalid_token", error_description="..."};</li>
 *   <li>403: a valid token without the role the route needs:
 *       {@code WWW-Authenticate: Bearer error="insufficient_scope", ...}.</li>
 * </ul>
 * Spring Security's own Bearer handlers set the status and the header but end the response without a body; these
 * write both. Each refusal is logged on one line (method, path, reason; never the token).
 */
public final class ProblemJsonSecurityHandlers implements ServerAuthenticationEntryPoint, ServerAccessDeniedHandler {

	private static final Logger LOG = LoggerFactory.getLogger(ProblemJsonSecurityHandlers.class);

	private final ObjectMapper objectMapper;

	public ProblemJsonSecurityHandlers(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper;
	}

	/** 401 */
	@Override
	public Mono<Void> commence(ServerWebExchange exchange, AuthenticationException ex) {
		String header = "Bearer";
		String detail = "Authentication required: send an access token issued by Keycloak (Authorization: Bearer <token>)";
		if (ex instanceof OAuth2AuthenticationException oauth) {
			OAuth2Error error = oauth.getError();
			String description = error.getDescription() != null ? error.getDescription() : error.getErrorCode();
			header = "Bearer error=\"" + error.getErrorCode() + "\", error_description=\"" + quoteSafe(description) + "\"";
			detail = "Invalid access token: " + description;
		}
		LOG.info("SECURITY 401 {} {}: {}", exchange.getRequest().getMethod(), exchange.getRequest().getPath(), detail);
		return write(exchange, HttpStatus.UNAUTHORIZED, header, detail);
	}

	/** 403 */
	@Override
	public Mono<Void> handle(ServerWebExchange exchange, AccessDeniedException denied) {
		return exchange.getPrincipal()
				.map(principal -> principal.getName())
				.defaultIfEmpty("?")
				.flatMap(user -> {
					String detail = "Access denied: " + exchange.getRequest().getMethod() + " "
							+ exchange.getRequest().getPath() + " needs another role than the token's (user " + user + ")";
					LOG.info("SECURITY 403 {} {}: user {}", exchange.getRequest().getMethod(),
							exchange.getRequest().getPath(), user);
					String header = "Bearer error=\"insufficient_scope\", error_description=\"" + quoteSafe(
							"The token's roles do not allow this request") + "\"";
					return write(exchange, HttpStatus.FORBIDDEN, header, detail);
				});
	}

	private Mono<Void> write(ServerWebExchange exchange, HttpStatus status, String wwwAuthenticate, String detail) {
		ServerHttpResponse response = exchange.getResponse();
		response.setStatusCode(status);
		response.getHeaders().set(HttpHeaders.WWW_AUTHENTICATE, wwwAuthenticate);
		response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
		Map<String, Object> problem = new LinkedHashMap<>();
		problem.put("type", "about:blank");
		problem.put("title", status.getReasonPhrase());
		problem.put("status", status.value());
		problem.put("detail", detail);
		problem.put("instance", exchange.getRequest().getPath().value());
		byte[] body;
		try {
			body = objectMapper.writeValueAsBytes(problem);
		} catch (JsonProcessingException e) {
			body = ("{\"status\":" + status.value() + "}").getBytes(StandardCharsets.UTF_8);
		}
		DataBuffer buffer = response.bufferFactory().wrap(body);
		return response.writeWith(Mono.just(buffer));
	}

	/** A header parameter is a quoted string: no double quote or backslash inside (RFC 6750 section 3). */
	static String quoteSafe(String value) {
		return value.replace('"', '\'').replace('\\', '/');
	}
}
