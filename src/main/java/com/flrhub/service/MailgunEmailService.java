package com.flrhub.service;

import com.flrhub.config.MailProperties;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

@Service
public class MailgunEmailService implements EmailService {
    private static final Logger LOGGER = LoggerFactory.getLogger(MailgunEmailService.class);

    private final MailProperties mailProperties;
    private final RestClient restClient;
    private final TemplateEngine templateEngine;

    public MailgunEmailService(
        MailProperties mailProperties,
        RestClient.Builder restClientBuilder,
        TemplateEngine templateEngine
    ) {
        this.mailProperties = mailProperties;
        this.restClient = restClientBuilder.build();
        this.templateEngine = templateEngine;
    }

    @Override
    public void sendB2bRegistrationEmail(String to, String firstName, String lastName, String type) {
        if (!mailProperties.isEnabled()) {
            LOGGER.info("Mail disabled; skipped B2B registration email to {}", to);
            return;
        }

        validateMailgunConfig();
        String fullName = "%s %s".formatted(firstName, lastName).trim();
        String html = renderTemplate("emails/b2b-registration", context -> {
            context.setVariable("firstName", firstName);
            context.setVariable("lastName", lastName);
            context.setVariable("fullName", fullName);
            context.setVariable("type", type);
        });

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("from", "%s <%s>".formatted(mailProperties.getFromName(), mailProperties.getFromAddress()));
        body.add("to", to);
        body.add("subject", "Congratulations, sign up successfully");
        body.add("text", registrationText(fullName, type));
        body.add("html", html);

        String url = "https://%s/v3/%s/messages".formatted(
            mailProperties.getMailgun().getEndpoint(),
            mailProperties.getMailgun().getDomain()
        );

        restClient.post()
            .uri(url)
            .header("Authorization", "Basic " + basicAuthToken())
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(body)
            .retrieve()
            .toBodilessEntity();
    }

    private String renderTemplate(String template, TemplateContextCustomizer customizer) {
        Context context = new Context();
        customizer.customize(context);
        return templateEngine.process(template, context);
    }

    private String registrationText(String fullName, String type) {
        String benefits = "Installer".equals(type)
            ? """
            As an installer you can:
            - Purchase materials and equipment easily through our Marketplace
            - Tender for jobs via our Job Board
            - Get your estimates done quickly and easily with our hassle-free service
            - Deliver to site with our nationwide shipping options
            - Apply for a trade account
            """
            : """
            As a builder you can:
            - Purchase materials and equipment easily through our Marketplace
            - Hire the best people through our Job Board
            - Save time using our hassle-free estimation service
            - Deliver to site with our nationwide shipping options
            - Apply for a trade account
            """;

        return """
            Hi %s,

            FLRHUB was built to simplify the flooring industry. Our team is currently reviewing your application.

            If your application is approved, you will receive an Account Activated email with access details and a prompt to complete your profile. Please note: approval is not guaranteed.

            %s
            All of this, any time of day with 24/7 access.

            Best regards,
            FLRHUB Team
            """.formatted(fullName, benefits);
    }

    private void validateMailgunConfig() {
        if (isBlank(mailProperties.getMailgun().getDomain()) || isBlank(mailProperties.getMailgun().getSecret())) {
            throw new IllegalStateException("Mailgun domain and secret must be configured when app.mail.enabled=true");
        }
    }

    private String basicAuthToken() {
        String credentials = "api:" + mailProperties.getMailgun().getSecret();
        return Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    @FunctionalInterface
    private interface TemplateContextCustomizer {
        void customize(Context context);
    }
}
