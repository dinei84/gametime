package com.gametime;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Ponto de entrada da aplicação GameTime.
 *
 * <p>Monolito modular: os módulos de negócio ficam sob {@code com.gametime.modules}
 * e compartilham a infraestrutura definida em {@code com.gametime.config} e
 * {@code com.gametime.shared}.</p>
 */
@SpringBootApplication
public class GameTimeApplication {

    public static void main(String[] args) {
        SpringApplication.run(GameTimeApplication.class, args);
    }
}
