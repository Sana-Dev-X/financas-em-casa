package dev.sanadev.financas;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class FinancasEmCasaApiApplication {

	public static void main(String[] args) {
		SpringApplication.run(FinancasEmCasaApiApplication.class, args);
	}

}
