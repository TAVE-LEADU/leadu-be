package com.leadu.leadu_backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@EnableAsync
@SpringBootApplication
public class LeaduBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(LeaduBackendApplication.class, args);
	}

}
