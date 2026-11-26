package tn.esprit.rh.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * API Gateway: single entry point (http://localhost:8090). Routes are configuration
 * (config-repo/gateway-service.yml): a request matching a route's predicates is forwarded to
 * lb://<service>, i.e. to one of that service's instances registered in Eureka.
 * No @EnableDiscoveryClient needed: the Eureka client starter registers the service automatically.
 */
@SpringBootApplication
public class GatewayServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(GatewayServiceApplication.class, args);
	}
}
