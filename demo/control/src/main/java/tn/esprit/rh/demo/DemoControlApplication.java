package tn.esprit.rh.demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Backend of the demo control center (#87): runs fixed demo actions and streams them to the React console. */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class DemoControlApplication {

	public static void main(String[] args) {
		SpringApplication.run(DemoControlApplication.class, args);
	}
}
