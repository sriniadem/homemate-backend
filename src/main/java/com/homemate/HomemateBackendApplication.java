package com.homemate;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class HomemateBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(HomemateBackendApplication.class, args);
	}

}
