package tn.esprit.rh.achat.controllers;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Demo of centralised, live configuration: the value comes from config-repo/achat-service.yml.
 * Change it in config-repo, then POST /SpringMVC/actuator/refresh: @RefreshScope rebuilds this bean,
 * and GET /SpringMVC/config/message returns the new value without restarting the service.
 */
@RestController
@RefreshScope
@RequestMapping("/config")
@Tag(name = "Configuration (Config Server)")
public class ConfigDemoController {

	@Value("${achat.message:local default (Config Server not used)}")
	private String message;

	@GetMapping("/message")
	public Map<String, String> message() {
		return Map.of("message", message);
	}
}
