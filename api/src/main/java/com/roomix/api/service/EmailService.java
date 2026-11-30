package com.roomix.api.service;

import com.roomix.api.exception.EmailServiceUnavailableException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class EmailService {

    @Value("${BREVO_API_KEY:}")
    private String brevoApiKey;

    @Value("${BREVO_SENDER_EMAIL:}")
    private String brevoSenderEmail;

    private boolean usesBrevo() {
        return brevoApiKey != null && !brevoApiKey.isBlank();
    }

    private void sendWithBrevo(String toEmail, String subject, String text) {
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(15000);
        try {
            org.springframework.web.client.RestClient.builder().requestFactory(factory).build()
                    .post().uri("https://api.brevo.com/v3/smtp/email")
                    .header("api-key", brevoApiKey.trim())
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .body(java.util.Map.of(
                            "sender", java.util.Map.of("email", resolveFromAddress(), "name", "RoomiGo Abancay"),
                            "to", java.util.List.of(java.util.Map.of("email", toEmail)),
                            "subject", subject, "textContent", text))
                    .retrieve().toBodilessEntity();
            log.info("[EMAIL SERVICE] Brevo acepto el correo transaccional");
        } catch (org.springframework.web.client.RestClientResponseException ex) {
            log.warn("[EMAIL SERVICE] Brevo rechazo el envio (HTTP {})", ex.getStatusCode().value());
            throw new EmailServiceUnavailableException("No se pudo enviar el correo de verificacion.");
        } catch (org.springframework.web.client.RestClientException ex) {
            log.warn("[EMAIL SERVICE] No se pudo conectar con Brevo ({})", ex.getClass().getSimpleName());
            throw new EmailServiceUnavailableException("Servicio de correo temporalmente no disponible.");
        }
    }

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${SPRING_MAIL_USERNAME:}")
    private String fromEmail;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    @Value("${app.mail.smtp-auth-required:false}")
    private boolean smtpAuthRequired;

    @Value("${app.mail.from:no-reply@roomigo.local}")
    private String fromAddress;

    /** ¿Hay credenciales SMTP? Sin ellas los correos no salen (desarrollo local). */
    public boolean isSmtpConfigured() {
        if (usesBrevo()) {
            return true;
        }
        if (mailSender == null) {
            return false;
        }
        if (!smtpAuthRequired) {
            return true;
        }
        return mailPassword != null && !mailPassword.trim().isEmpty()
                && fromEmail != null && !fromEmail.trim().isEmpty();
    }

    /**
     * Envía el código para restablecer la contraseña. Sin SMTP (desarrollo) el código solo se escribe
     * en el log del servidor: nunca se devuelve al navegador.
     */
    public void sendPasswordResetCode(String toEmail, String firstName, String code, int validMinutes) {
        if (usesBrevo()) {
            sendWithBrevo(toEmail, "Restablece tu contraseña de RoomiGo",
                    "Tu código de recuperación es: " + code + ". Vence en " + validMinutes
                            + " minutos. Si no lo solicitaste, ignora este correo.");
            return;
        }
        if (!isSmtpConfigured()) {
            log.info("[EMAIL SERVICE] SMTP sin configurar; no se envió el código de recuperación (vence en {} min)", validMinutes);
            return;
        }
        String name = org.springframework.web.util.HtmlUtils.htmlEscape(
                (firstName != null && !firstName.isBlank()) ? firstName.trim() : "Hola");
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            try {
                MimeMessage message = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
                helper.setFrom(resolveFromAddress(), "RoomiGo Abancay");
                helper.setTo(toEmail);
                helper.setSubject(code + " es tu código para restablecer la contraseña de RoomiGo");
                helper.setText("<!DOCTYPE html><html><head><meta charset='UTF-8'></head>"
                        + "<body style='margin:0;padding:32px 12px;background:#f4f7fb;font-family:Arial,Helvetica,sans-serif;color:#0f172a;'>"
                        + "<table width='100%' cellpadding='0' cellspacing='0'><tr><td align='center'>"
                        + "<table width='480' cellpadding='0' cellspacing='0' style='background:#ffffff;border-radius:16px;border:1px solid #e2e8f0;padding:32px;'>"
                        + "<tr><td><h1 style='margin:0 0 16px;font-size:20px;'>" + name + ", restablece tu contraseña</h1>"
                        + "<p style='margin:0 0 16px;font-size:15px;line-height:1.6;color:#475569;'>Usa este código en RoomiGo para elegir una contraseña nueva:</p>"
                        + "<p style='margin:0 0 16px;padding:16px;text-align:center;font-size:32px;font-weight:bold;letter-spacing:8px;background:#eef4ff;border-radius:12px;color:#1264e8;'>" + code + "</p>"
                        + "<p style='margin:0;font-size:13px;line-height:1.6;color:#64748b;'>Vence en " + validMinutes + " minutos. Si no lo pediste, ignora este correo: tu contraseña no cambia.</p>"
                        + "</td></tr></table></td></tr></table></body></html>", true);
                mailSender.send(message);
                log.info("[EMAIL SERVICE] Código de recuperación enviado a {}", toEmail);
            } catch (Exception ex) {
                log.warn("[EMAIL SERVICE] No se pudo enviar el código de recuperación a {} ({})", toEmail, ex.getClass().getSimpleName());
            }
        });
    }

    public void sendVerificationCode(String toEmail, String firstName, String code) {
        if (usesBrevo()) {
            sendWithBrevo(toEmail, "Verifica tu correo de RoomiGo",
                    "Hola " + (firstName == null ? "" : firstName)
                            + ",\n\nTu código de verificación es: " + code
                            + "\nVence en 10 minutos. Si no creaste una cuenta, ignora este correo.");
            return;
        }
        if (!isSmtpConfigured()) {
            log.warn("[EMAIL SERVICE] SMTP sin configurar: no se puede enviar el c?digo de verificaci?n a {}", toEmail);
            throw new EmailServiceUnavailableException("El servicio de correo no esta configurado. Completa SPRING_MAIL_USERNAME y SPRING_MAIL_PASSWORD.");
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(resolveFromAddress(), "RoomiGo Abancay");
            helper.setTo(toEmail);
            helper.setSubject("Verifica tu correo de RoomiGo");
            helper.setText("Hola " + (firstName == null ? "" : firstName) + ",\n\nTu c?digo de verificaci?n es: " + code
                    + "\nVence en 10 minutos. Si no creaste una cuenta, ignora este correo.");
            mailSender.send(message);
        } catch (Exception ex) {
            log.warn("[EMAIL SERVICE] No se pudo enviar el c?digo de verificaci?n a {} ({}: {})",
                    toEmail, ex.getClass().getSimpleName(), ex.getMessage());
            throw new EmailServiceUnavailableException("No se pudo enviar el correo de verificacion. Intentalo mas tarde.", ex);
        }
    }

    private String resolveFromAddress() {
        if (usesBrevo() && brevoSenderEmail != null && !brevoSenderEmail.isBlank()) {
            return brevoSenderEmail.trim();
        }
        return fromAddress != null && !fromAddress.isBlank()
                ? fromAddress.trim()
                : (fromEmail == null || fromEmail.isBlank() ? "no-reply@roomigo.local" : fromEmail.trim());
    }

    private String buildHtmlEmailTemplate(String displayName, String code, String providerName) {
        return "<!DOCTYPE html>"
                + "<html>"
                + "<head><meta charset='UTF-8'></head>"
                + "<body style='margin:0;padding:0;background-color:#0f172a;font-family:Arial,Helvetica,sans-serif;color:#f8fafc;'>"
                + "  <table width='100%' cellpadding='0' cellspacing='0' style='background-color:#0f172a;padding:40px 10px;'>"
                + "    <tr>"
                + "      <td align='center'>"
                + "        <table width='540' cellpadding='0' cellspacing='0' style='background-color:#1e293b;border-radius:16px;border:1px solid #334155;overflow:hidden;box-shadow:0 10px 30px rgba(0,0,0,0.5);'>"
                + "          <tr>"
                + "            <td style='background:linear-gradient(135deg,#2563eb,#4f46e5);padding:30px 40px;text-align:center;'>"
                + "              <h1 style='margin:0;font-size:24px;color:#ffffff;letter-spacing:1px;'>CODE ARCADIA</h1>"
                + "              <p style='margin:6px 0 0 0;font-size:13px;color:#cbd5e1;text-transform:uppercase;letter-spacing:1.5px;'>Roomix Abancay • Plataforma Inmobiliaria</p>"
                + "            </td>"
                + "          </tr>"
                + "          <tr>"
                + "            <td style='padding:35px 40px;'>"
                + "              <h2 style='margin:0 0 15px 0;font-size:20px;color:#ffffff;'>¡Hola, " + displayName + "!</h2>"
                + "              <p style='margin:0 0 20px 0;font-size:15px;line-height:1.6;color:#94a3b8;'>"
                + "                Has solicitado autenticar tu cuenta mediante <strong>" + providerName + "</strong> en la plataforma Roomix de Abancay, Apurímac."
                + "              </p>"
                + "              <p style='margin:0 0 10px 0;font-size:14px;color:#cbd5e1;'>Ingresa este código de seguridad de 6 dígitos para completar tu acceso:</p>"
                + "              <div style='background-color:#0f172a;border:2px dashed #4f46e5;border-radius:12px;padding:18px;margin:20px 0;text-align:center;'>"
                + "                <span style='font-size:36px;font-weight:bold;letter-spacing:10px;color:#38bdf8;font-family:Courier New,monospace;'>" + code + "</span>"
                + "              </div>"
                + "              <p style='margin:0 0 10px 0;font-size:13px;color:#e2e8f0;background-color:#334155;padding:10px 14px;border-radius:8px;'>"
                + "                ⏱ <strong>Validez:</strong> Este código expira en <strong>10 minutos</strong>. Nunca compartas este código con terceros."
                + "              </p>"
                + "              <p style='margin:20px 0 0 0;font-size:12px;line-height:1.5;color:#64748b;'>"
                + "                Si no intentaste iniciar sesión en Roomix Abancay, por favor desestima este mensaje."
                + "              </p>"
                + "            </td>"
                + "          </tr>"
                + "          <tr>"
                + "            <td style='background-color:#090d16;padding:20px 40px;text-align:center;border-top:1px solid #1e293b;font-size:12px;color:#475569;'>"
                + "              © 2026 Code Arcadia - Roomix Abancay. Todos los derechos reservados."
                + "            </td>"
                + "          </tr>"
                + "        </table>"
                + "      </td>"
                + "    </tr>"
                + "  </table>"
                + "</body>"
                + "</html>";
    }
}
