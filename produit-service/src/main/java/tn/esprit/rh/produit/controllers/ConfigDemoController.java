package tn.esprit.rh.produit.controllers;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Demo of centralised, live configuration (moved from the monolith in #25): the value comes from
 * config-repo/produit-service.yml. Change it in config-repo, then POST http://localhost:8091/actuator/refresh
 * (actuators are not routed by the Gateway): @RefreshScope rebuilds this bean, and
 * GET http://localhost:8090/SpringMVC/config/message returns the new value without restarting the service.
 */
@RestController
@RefreshScope
@RequestMapping("/config")
@Tag(name = "Configuration (Config Server)")
public class ConfigDemoController {

	@Value("${produit.message:local default (Config Server not used)}")
	private String message;

	@GetMapping("/message")
	public Map<String, String> message() {
		return Map.of("message", message);
	}
}
