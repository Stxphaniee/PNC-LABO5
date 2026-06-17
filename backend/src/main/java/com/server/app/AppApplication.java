package com.server.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class AppApplication {

	public static void main(String[] args) {
		System.setProperty("spring.datasource.password", "00197822");
		System.out.println(">>> CONECTANDO A POSTGRESQL CON LA CONTRASEÑA: " + System.getProperty("spring.datasource.password"));
		SpringApplication.run(AppApplication.class, args);
	}

}
