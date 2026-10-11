package br.edu.ucsal.as.scea;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;



@EnableAsync
@SpringBootApplication

public class SceaApplication {

  public static void main(String[] args) {
    SpringApplication.run(SceaApplication.class, args);
  }

}
