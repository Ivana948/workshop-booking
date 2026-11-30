package mk.ukim.finki.testing.booking;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@SpringBootTest
@AutoConfigureMockMvc
class BookingControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc; // za prakjanje http baranja

    @Autowired
    private ObjectMapper objectMapper; // za pretvoranje na objekt vo json

    @Autowired
    private WorkshopRepository workshopRepository; // za rabota so rabotilnicite vo bazata

    @Autowired
    private RegistrationRepository registrationRepository; // za proverka na zacuvanite registracii

    @MockitoBean
    private MembershipGateway membershipGateway; // mock za proverka na clenstvoto

    @Test
    void shouldRegisterAttendeeThroughHttp() throws Exception {
        workshopRepository.saveAndFlush(
                new Workshop("HTTP-01", "Java Testing", true) // kreirame i zacuvuvame otvorena rabotilnica
        );

        when(membershipGateway.isEligible("M-01")).thenReturn(true); // simulirame deka clenot e dozvolen

        BookingRequest request = new BookingRequest( // kreirame baranje za registracija
                "REG-HTTP-01",
                "HTTP-01",
                "  Ivana Georgieva  ",
                "IVANA@EXAMPLE.COM",
                "M-01",
                2
        );

        mockMvc.perform(post("/registrations") // isprakjame post baranje do endpointot
                        .contentType(MediaType.APPLICATION_JSON) // naveduvame deka isprakjame json
                        .content(objectMapper.writeValueAsString(request))) // go pretvorame baranjeto vo json
                .andExpect(status().isCreated()) // proveruvame deka statusot e 201
                .andExpect(jsonPath("$.reference").value("REG-HTTP-01")) // ja proveruvame referencata
                .andExpect(jsonPath("$.attendee").value("Ivana Georgieva")) // proveruvame deka imeto e sredeno
                .andExpect(jsonPath("$.email").value("ivana@example.com")); // proveruvame deka emailot e so mali bukvi

        assertThat(registrationRepository.findByReference("REG-HTTP-01")).isPresent(); // proveruvame deka registracijata e zacuvana vo bazata
    }

    @Test
    void shouldReturnNotFoundWhenWorkshopDoesNotExist() throws Exception {
        BookingRequest request = new BookingRequest( // kreirame baranje za nepostoecka rabotilnica
                "REG-HTTP-02",
                "UNKNOWN-01",
                "Test Attendee",
                "test@example.com",
                "M-02",
                1
        );

        mockMvc.perform(post("/registrations") // isprakjame post baranje
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound()); // ocekuvame status 404
    }


    @Test
    void shouldReturnConflictWhenWorkshopIsClosed() throws Exception {
        workshopRepository.saveAndFlush(
                new Workshop("HTTP-03", "Closed Workshop", false) // kreirame zatvorena rabotilnica
        );

        BookingRequest request = new BookingRequest( // kreirame baranje za registracija
                "REG-HTTP-03",
                "HTTP-03",
                "Test Attendee",
                "test@example.com",
                "M-03",
                1
        );

        mockMvc.perform(post("/registrations") // isprakjame post baranje
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict()); // ocekuvame status 409
    }


    @Test
    void shouldReturnBadRequestWhenTicketsAreInvalid() throws Exception {
        BookingRequest request = new BookingRequest( // kreirame baranje so nevaliden broj na bileti
                "REG-HTTP-04",
                "HTTP-04",
                "Test Attendee",
                "test@example.com",
                "M-04",
                0
        );

        mockMvc.perform(post("/registrations") // isprakjame post baranje
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest()); // ocekuvame status 400
    }


    @Test
    void shouldRegisterMultipleAttendeesThroughHttp() throws Exception {
        workshopRepository.saveAndFlush(
                new Workshop("HTTP-05", "Java Workshop", true) // kreirame prva otvorena rabotilnica
        );

        workshopRepository.saveAndFlush(
                new Workshop("HTTP-06", "Spring Workshop", true) // kreirame vtora otvorena rabotilnica
        );

        when(membershipGateway.isEligible("M-05")).thenReturn(true);
        when(membershipGateway.isEligible("M-06")).thenReturn(true); // simulirame dozvoleni clenovi

        List<BookingRequest> requests = List.of( // kreirame lista so dve baranja
                new BookingRequest("REG-HTTP-05", "HTTP-05", "User One",
                        "user1@example.com", "M-05", 2),
                new BookingRequest("REG-HTTP-06", "HTTP-06", "User Two",
                        "user2@example.com", "M-06", 1)
        );

        mockMvc.perform(post("/registrations/batch") // isprakjame batch post baranje
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requests)))
                .andExpect(status().isCreated()) // ocekuvame status 201
                .andExpect(jsonPath("$.length()").value(2)) // proveruvame deka se vrateni dve registracii
                .andExpect(jsonPath("$[0].reference").value("REG-HTTP-05"))
                .andExpect(jsonPath("$[1].reference").value("REG-HTTP-06"));

        assertThat(registrationRepository.findByReference("REG-HTTP-05")).isPresent();
        assertThat(registrationRepository.findByReference("REG-HTTP-06")).isPresent(); // proveruvame deka dvete se zacuvani
    }


    @Test
    void shouldRollbackBatchWhenOneRequestIsInvalid() throws Exception {
        workshopRepository.saveAndFlush(
                new Workshop("HTTP-07", "Java Workshop", true) // kreirame otvorena rabotilnica
        );

        when(membershipGateway.isEligible("M-07")).thenReturn(true);

        List<BookingRequest> requests = List.of( // prvo baranje e validno, vtoroto nevalidno
                new BookingRequest("REG-HTTP-07", "HTTP-07", "User One",
                        "user1@example.com", "M-07", 2),
                new BookingRequest("REG-HTTP-08", "HTTP-07", "User Two",
                        "user2@example.com", "M-07", 0)
        );

        mockMvc.perform(post("/registrations/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requests)))
                .andExpect(status().isBadRequest()); // ocekuvame status 400

        assertThat(registrationRepository.findByReference("REG-HTTP-07")).isEmpty(); // proveruvame deka prvata registracija e ponistena
    }


    @Test
    void shouldFindRegistrationThroughHttp() throws Exception {
        workshopRepository.saveAndFlush(
                new Workshop("HTTP-09", "Java Workshop", true) // kreirame otvorena rabotilnica
        );

        when(membershipGateway.isEligible("M-09")).thenReturn(true);

        BookingRequest request = new BookingRequest(
                "REG-HTTP-09", "HTTP-09", "Test Attendee",
                "test@example.com", "M-09", 2
        );

        mockMvc.perform(post("/registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated()); // ja kreirame registracijata

        mockMvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                                .get("/registrations/REG-HTTP-09")
                )
                .andExpect(status().isOk()) // ocekuvame status 200
                .andExpect(jsonPath("$.reference").value("REG-HTTP-09"))
                .andExpect(jsonPath("$.attendee").value("Test Attendee")); // gi proveruvame podatocite
    }


    @Test
    void shouldReturnNotFoundWhenRegistrationDoesNotExist() throws Exception {
        mockMvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                                .get("/registrations/UNKNOWN-REG")
                )
                .andExpect(status().isNotFound()); // ocekuvame status 404
    }
}
