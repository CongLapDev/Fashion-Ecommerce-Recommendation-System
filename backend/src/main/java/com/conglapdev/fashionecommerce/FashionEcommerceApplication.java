package com.conglapdev.fashionecommerce;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class FashionEcommerceApplication {

    public static void main(String[] args) {
        SpringApplication.run(FashionEcommerceApplication.class, args);
    }

}
