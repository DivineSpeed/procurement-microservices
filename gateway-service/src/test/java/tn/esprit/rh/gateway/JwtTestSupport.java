package tn.esprit.rh.gateway;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import org.springframework.test.context.DynamicPropertyRegistry;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * #13: a stand-in for Keycloak in the Gateway's tests. One RSA key pair; its public part is served as a JWK Set by the
 * JDK's own HTTP server (like Keycloak's .../protocol/openid-connect/certs), and tokens are signed with its private
 * part in Keycloak's shape (iss, aud, exp, preferred_username, realm_access.roles). The Gateway checks them with its
 * REAL decoder and validators (config-repo/gateway-service.yml: issuer, audience achat-api); only the JWKS URL points
 * here ({@link #register}).
 */
final class JwtTestSupport {

	/** The issuer of config-repo/gateway-service.yml (default of KEYCLOAK_ISSUER_URI) */
	static final String ISSUER = "http://localhost:8180/realms/achat";
	static final String AUDIENCE = "achat-api";
	static final String KEY_ID = "achat-test-key";

	static final RSAKey KEY = newKey(KEY_ID);
	/** Same key id, another key pair: a token signed with it has an invalid signature */
	static final RSAKey FOREIGN_KEY = newKey(KEY_ID);

	private static final HttpServer JWKS = startJwksServer();

	private JwtTestSupport() {
	}

	private static RSAKey newKey(String keyId) {
		try {
			return new RSAKeyGenerator(2048).keyID(keyId).generate();
		} catch (JOSEException e) {
			throw new IllegalStateException(e);
		}
	}

	private static HttpServer startJwksServer() {
		try {
			HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
			byte[] jwks = new JWKSet(KEY.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
			server.createContext("/certs", exchange -> {
				exchange.getResponseHeaders().set("Content-Type", "application/json");
				exchange.sendResponseHeaders(200, jwks.length);
				try (OutputStream body = exchange.getResponseBody()) {
					body.write(jwks);
				}
			});
			server.start();
			Runtime.getRuntime().addShutdownHook(new Thread(() -> server.stop(0)));
			return server;
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	static String jwkSetUri() {
		return "http://localhost:" + JWKS.getAddress().getPort() + "/certs";
	}

	/** For a test class's {@code @DynamicPropertySource}: the Gateway reads the signing keys from this JWKS server */
	static void register(DynamicPropertyRegistry registry) {
		registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri", JwtTestSupport::jwkSetUri);
	}

	static String userToken() {
		return token(KEY, ISSUER, AUDIENCE, 300, "achat-user", "user");
	}

	static String adminToken() {
		return token(KEY, ISSUER, AUDIENCE, 300, "achat-admin", "admin");
	}

	static String bearer(String token) {
		return "Bearer " + token;
	}

	/** A Keycloak-shaped access token. expiresInSeconds < 0 gives an expired token. */
	static String token(RSAKey signingKey, String issuer, String audience, long expiresInSeconds, String username,
						String... realmRoles) {
		Instant now = Instant.now();
		JWTClaimsSet claims = new JWTClaimsSet.Builder()
				.issuer(issuer)
				.subject(UUID.randomUUID().toString())
				.audience(List.of(audience, "account"))
				.issueTime(Date.from(now.minusSeconds(Math.max(0, -expiresInSeconds) + 5)))
				.expirationTime(Date.from(now.plusSeconds(expiresInSeconds)))
				.jwtID(UUID.randomUUID().toString())
				.claim("azp", "achat-front")
				.claim("typ", "Bearer")
				.claim("preferred_username", username)
				.claim("realm_access", Map.of("roles", List.of(realmRoles)))
				.build();
		try {
			SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(signingKey.getKeyID()).build(), claims);
			jwt.sign(new RSASSASigner(signingKey));
			return jwt.serialize();
		} catch (JOSEException e) {
			throw new IllegalStateException(e);
		}
	}
}
