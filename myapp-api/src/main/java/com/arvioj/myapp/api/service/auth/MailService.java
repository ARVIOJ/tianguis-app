package com.arvioj.myapp.api.service.auth;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.ses.SesClient;
import software.amazon.awssdk.services.ses.model.*;

/**
 * Envio de correo con el SDK real de AWS SES. El endpoint apunta a floci
 * (ver SesConfig) en vez de a AWS real -- el codigo es identico al que se
 * usaria en produccion, solo cambia donde apunta el cliente.
 */
@Service
@RequiredArgsConstructor
public class MailService {

    private final SesClient sesClient;

    @Value("${app.mail.from}")
    private String from;

    public void sendOtpEmail(String to, String code) {
        SendEmailRequest request = SendEmailRequest.builder()
                .source(from)
                .destination(Destination.builder().toAddresses(to).build())
                .message(Message.builder()
                        .subject(Content.builder().data("Tu código de acceso a Vestidor").build())
                        .body(Body.builder()
                                .text(Content.builder()
                                        .data("Tu código de un solo uso para entrar a Vestidor es: " + code
                                                + "\nExpira en 5 minutos.")
                                        .build())
                                .build())
                        .build())
                .build();

        sesClient.sendEmail(request);
    }
}
