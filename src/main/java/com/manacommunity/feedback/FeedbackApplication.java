package com.manacommunity.feedback;

import org.springframework.context.annotation.Import;
import com.manacommunity.common.util.SecurityErrorWriter;
import com.manacommunity.common.exception.GlobalExceptionHandler;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = {
        "com.manacommunity.feedback",
        "com.manacommunity.common.security"
})
@Import({GlobalExceptionHandler.class, SecurityErrorWriter.class})
@EntityScan(basePackages = {
        "com.manacommunity.feedback.model",
        "com.manacommunity.common.model",
        "com.manacommunity.common.user.model"
})
@EnableJpaRepositories(basePackages = {
        "com.manacommunity.feedback.repository",
        "com.manacommunity.common.repository",
        "com.manacommunity.common.user.repository"
})
public class FeedbackApplication {

    public static void main(String[] args) {
        SpringApplication.run(FeedbackApplication.class, args);
    }
}
