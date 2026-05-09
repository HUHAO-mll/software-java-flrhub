package com.flrhub.service;

import com.flrhub.config.MailProperties;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

@Service
public class MailgunEmailService implements EmailService {
    private static final Logger LOGGER = LoggerFactory.getLogger(MailgunEmailService.class);

    private final MailProperties mailProperties;
    private final RestClient restClient;

    public MailgunEmailService(MailProperties mailProperties, RestClient.Builder restClientBuilder) {
        this.mailProperties = mailProperties;
        this.restClient = restClientBuilder.build();
    }

    @Override
    public void sendB2bRegistrationEmail(String to, String firstName) {
        if (!mailProperties.isEnabled()) {
            LOGGER.info("Mail disabled; skipped B2B registration email to {}", to);
            return;
        }

        validateMailgunConfig();

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("from", "%s <%s>".formatted(mailProperties.getFromName(), mailProperties.getFromAddress()));
        body.add("to", to);
        body.add("subject", "Welcome to FLRHUB B2B");
        body.add("text", "Hi %s,\n\nYour FLRHUB B2B account has been created. You can now sign in and access your dashboard.\n\nFLRHUB".formatted(firstName));
        body.add("html", """
            <p>Hi %s,</p>
            <p>Your FLRHUB B2B account has been created. You can now sign in and access your dashboard.</p>
            <p>FLRHUB</p>
            """.formatted(firstName));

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
}
