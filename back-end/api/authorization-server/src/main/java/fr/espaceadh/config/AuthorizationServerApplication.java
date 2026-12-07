package fr.espaceadh.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;


@SpringBootApplication(scanBasePackages = {"fr.espaceadh.config", "fr.espaceadh.dao"})
public class AuthorizationServerApplication extends SpringBootServletInitializer {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuthorizationServerApplication.class);  
    
    
    
    public static void main(String[] args) {

        
        SpringApplication.run(AuthorizationServerApplication.class, args);
    }

}