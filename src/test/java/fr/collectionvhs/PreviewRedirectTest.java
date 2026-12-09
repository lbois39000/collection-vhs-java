package fr.collectionvhs;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "spring.datasource.url=jdbc:h2:mem:preview-redirect-test;MODE=MySQL")
class PreviewRedirectTest {
    private static final Pattern CSRF = Pattern.compile("name=\"_csrf\"\\s+value=\"([^\"]+)\"");

    @LocalServerPort
    private int port;

    @Autowired
    private Accounts accounts;

    @Test
    void loginRedirectsStayOnThePreviewOriginAndReturnToTheRequestedPage() throws Exception {
        accounts.register("Compte de test", "preview@example.test", "PreviewTest2026!");
        try (var client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build()) {
            var protectedPage = get(client, "/Page2");
            assertThat(protectedPage.statusCode()).isEqualTo(302);
            assertThat(protectedPage.headers().firstValue("location")).contains("/Account/Login");

            assertThat(get(client, "/favicon.ico").statusCode()).isEqualTo(404);
            get(client, "/missing-resource");

            var login = get(client, "/Account/Login");
            assertThat(login.statusCode()).isEqualTo(200);
            var token = CSRF.matcher(login.body());
            assertThat(token.find()).isTrue();

            var form = "email=preview%40example.test&password=PreviewTest2026%21&_csrf=" + token.group(1);
            var signedIn = client.send(HttpRequest.newBuilder(uri("/Account/Login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build(), HttpResponse.BodyHandlers.ofString());
            assertThat(signedIn.statusCode()).isEqualTo(302);
            String location = signedIn.headers().firstValue("location").orElseThrow();
            assertThat(location).startsWith("/Page2");
            assertThat(get(client, location).statusCode()).isEqualTo(200);
        }
    }

    private HttpResponse<String> get(HttpClient client, String path) throws Exception {
        return client.send(HttpRequest.newBuilder(uri(path)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }
}
