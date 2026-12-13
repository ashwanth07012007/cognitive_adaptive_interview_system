package com.cognitiveinterviewer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CognitiveInterviewerApplication {

    public static void main(String[] args) {
        SpringApplication.run(CognitiveInterviewerApplication.class, args);
    }

}
