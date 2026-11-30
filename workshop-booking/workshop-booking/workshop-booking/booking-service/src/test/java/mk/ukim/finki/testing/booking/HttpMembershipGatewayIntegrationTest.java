package mk.ukim.finki.testing.booking;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HttpMembershipGatewayIntegrationTest {

    @Test
    void shouldReturnTrueWhenMemberIsEligible() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0); // kreirame lokalen http server na slobodna porta

        server.createContext("/members/C-01", exchange -> { // definirame odgovor za clenot C-01
            String response = """
                    {"memberId":"C-01","eligible":true}
                    """; // simulirame json odgovor deka clenot e eligible

            byte[] responseBytes = response.getBytes(StandardCharsets.UTF_8); // go pretvorame odgovorot vo niza bajti
            exchange.getResponseHeaders().set("Content-Type", "application/json"); // postavuvame json tip na odgovor
            exchange.sendResponseHeaders(200, responseBytes.length); // vrakjame http status 200
            exchange.getResponseBody().write(responseBytes); // go isprakjame odgovorot
            exchange.close(); // ja zatvorame http komunikacijata
        });

        server.start(); // go startuvame test serverot

        try {
            String baseUrl = "http://localhost:" + server.getAddress().getPort(); // ja zemame adresata na test serverot

            HttpMembershipGateway gateway = new HttpMembershipGateway(
                    baseUrl, 1000, 1500
            ); // kreirame vistinski gateway so adresata na test serverot

            assertThat(gateway.isEligible("C-01")).isTrue(); // proveruvame deka clenot e eligible
        } finally {
            server.stop(0); // go gasime test serverot
        }
    }

    @Test
    void shouldReturnFalseWhenMemberIsNotEligible() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0); // kreirame lokalen http server na slobodna porta

        server.createContext("/members/C-02", exchange -> { // definirame odgovor za clenot C-02
            String response = """
                    {"memberId":"C-02","eligible":false}
                    """; // simulirame json odgovor deka clenot ne e eligible

            byte[] responseBytes = response.getBytes(StandardCharsets.UTF_8); // go pretvorame odgovorot vo niza bajti
            exchange.getResponseHeaders().set("Content-Type", "application/json"); // postavuvame json tip na odgovor
            exchange.sendResponseHeaders(200, responseBytes.length); // vrakjame http status 200
            exchange.getResponseBody().write(responseBytes); // go isprakjame odgovorot
            exchange.close(); // ja zatvorame http komunikacijata
        });

        server.start(); // go startuvame test serverot

        try {
            String baseUrl = "http://localhost:" + server.getAddress().getPort(); // ja zemame adresata na test serverot

            HttpMembershipGateway gateway = new HttpMembershipGateway(
                    baseUrl, 1000, 1500
            ); // kreirame vistinski gateway so adresata na test serverot

            assertThat(gateway.isEligible("C-02")).isFalse(); // proveruvame deka clenot ne e eligible
        } finally {
            server.stop(0); // go gasime test serverot
        }
    }

    @Test
    void shouldThrowExceptionWhenMemberDoesNotExist() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0); // kreirame lokalen http server na slobodna porta

        server.createContext("/members/UNKNOWN", exchange -> { // definirame odgovor za nepostoecki clen
            String response = """
                    {"code":"MEMBER_NOT_FOUND"}
                    """; // simulirame json odgovor deka clenot ne postoi

            byte[] responseBytes = response.getBytes(StandardCharsets.UTF_8); // go pretvorame odgovorot vo niza bajti
            exchange.getResponseHeaders().set("Content-Type", "application/json"); // postavuvame json tip na odgovor
            exchange.sendResponseHeaders(404, responseBytes.length); // vrakjame http status 404
            exchange.getResponseBody().write(responseBytes); // go isprakjame odgovorot
            exchange.close(); // ja zatvorame http komunikacijata
        });

        server.start(); // go startuvame test serverot

        try {
            String baseUrl = "http://localhost:" + server.getAddress().getPort(); // ja zemame adresata na test serverot

            HttpMembershipGateway gateway = new HttpMembershipGateway(
                    baseUrl, 1000, 1500
            ); // kreirame vistinski gateway so adresata na test serverot

            assertThatThrownBy(() -> gateway.isEligible("UNKNOWN"))
                    .isInstanceOf(BookingFailure.class)
                    .hasMessageContaining("MEMBER_NOT_FOUND"); // proveruvame deka se frla greska za nepostoecki clen
        } finally {
            server.stop(0); // go gasime test serverot
        }
    }

    @Test
    void shouldThrowExceptionWhenRegistryIsUnavailable() {
        HttpMembershipGateway gateway = new HttpMembershipGateway(
                "http://localhost:1", 500, 500
        ); // kreirame gateway so adresa na koja nema dostapen server

        assertThatThrownBy(() -> gateway.isEligible("C-01"))
                .isInstanceOf(BookingFailure.class)
                .hasMessageContaining("REGISTRY_UNAVAILABLE"); // proveruvame deka se frla greska koga registry ne e dostapen
    }

    @Test
    void shouldThrowExceptionWhenRegistryReturnsInvalidResponse() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0); // kreirame lokalen http server na slobodna porta

        server.createContext("/members/C-03", exchange -> { // definirame odgovor za clenot C-03
            String response = """
                    {"memberId":"WRONG-ID","eligible":true}
                    """; // simulirame nevaliden odgovor so pogresen memberId

            byte[] responseBytes = response.getBytes(StandardCharsets.UTF_8); // go pretvorame odgovorot vo niza bajti
            exchange.getResponseHeaders().set("Content-Type", "application/json"); // postavuvame json tip na odgovor
            exchange.sendResponseHeaders(200, responseBytes.length); // vrakjame http status 200
            exchange.getResponseBody().write(responseBytes); // go isprakjame odgovorot
            exchange.close(); // ja zatvorame http komunikacijata
        });

        server.start(); // go startuvame test serverot

        try {
            String baseUrl = "http://localhost:" + server.getAddress().getPort(); // ja zemame adresata na test serverot

            HttpMembershipGateway gateway = new HttpMembershipGateway(
                    baseUrl, 1000, 1500
            ); // kreirame vistinski gateway so adresata na test serverot

            assertThatThrownBy(() -> gateway.isEligible("C-03"))
                    .isInstanceOf(BookingFailure.class)
                    .hasMessageContaining("REGISTRY_CONTRACT_ERROR"); // proveruvame deka se frla greska za nevaliden odgovor
        } finally {
            server.stop(0); // go gasime test serverot
        }
    }
}
