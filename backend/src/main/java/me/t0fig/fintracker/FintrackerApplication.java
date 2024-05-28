package me.t0fig.fintracker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class FintrackerApplication {

  public static void main(String[] args) {
    SpringApplication.run(FintrackerApplication.class, args);
  }
}
