package com.danlouis.ttrpgmanager;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Provides the Spring Boot entry point for RPGM Workbench.
 *
 * @author Daniel Louis
 */
@SpringBootApplication
public class TtrpgManagerApplication {

	/**
	 * Starts the Spring Boot application.
	 *
	 * @param args command-line arguments supplied at startup
	 */
	public static void main(String[] args) {
		SpringApplication.run(TtrpgManagerApplication.class, args);
	}

}
