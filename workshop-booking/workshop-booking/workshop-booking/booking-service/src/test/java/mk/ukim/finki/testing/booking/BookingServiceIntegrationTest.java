package mk.ukim.finki.testing.booking;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import static org.assertj.core.api.Assertions.assertThat;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import java.util.List;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import({
        BookingService.class,
        ValidationAutoConfiguration.class
})
class BookingServiceIntegrationTest {

    @Autowired
    private WorkshopRepository workshopRepository;

    @Autowired
    private RegistrationRepository registrationRepository;

    @Autowired
    private BookingService bookingService;

    @MockitoBean
    private MembershipGateway membershipGateway;

    @Test
    void shouldRegisterAttendeeSuccessfully() { //kreirame i zacuvuvame rabotilnica
        Workshop workshop = workshopRepository.saveAndFlush(
                new Workshop("TEST-08", "Java Testing", true)
        );

        when(membershipGateway.isEligible("C-01")).thenReturn(true); //podnesuvame mock-ot da vrati true za clenot C-01

        BookingRequest request = new BookingRequest( //kreirame baranje za registracija
                "REG-008",
                "TEST-08",
                "  Ivana Georgieva  ",
                "ivana@example.com",
                "C-01",
                2
        );

        RegistrationView result = bookingService.register(request); //ja povikuvame vistinskata servisna metoda

        //proveruvame dali reg e uspesno kreirana
        assertThat(result).isNotNull();
        assertThat(result.reference()).isEqualTo("REG-008");
        assertThat(result.attendee()).isEqualTo("Ivana Georgieva");
        assertThat(result.email()).isEqualTo("ivana@example.com");
        assertThat(result.workshopCode()).isEqualTo("TEST-08");

        assertThat(registrationRepository.findByReference("REG-008")).isPresent(); //proveruvame dali reg navistina e zacuvana vo bazata
    }

    @Test
    void shouldThrowExceptionWhenWorkshopDoesNotExist() {
        BookingRequest request = new BookingRequest( //kreirame baranje za rabotilnica koja ne postoi
                "REG-009",
                "UNKNOWN-01",
                "Ivana Georgieva",
                "ivana@example.com",
                "C-01",
                2
        );

        assertThatThrownBy(() -> bookingService.register(request)) //proveruvame dali servisot frla isklucok
                .isInstanceOf(BookingFailure.class)
                .hasMessageContaining("WORKSHOP_NOT_FOUND");

        assertThat(registrationRepository.findByReference("REG-009"))  //proveruvame deka ne e zacuvana registracija
                .isEmpty();
    }

    @Test
    void shouldThrowExceptionWhenWorkshopIsClosed() {
        Workshop workshop = workshopRepository.saveAndFlush( //kreirame i zacuvuvame zatvorena rabotilnica
                new Workshop("TEST-10", "Java Testing", false)
        );

        BookingRequest request = new BookingRequest( //kreirame baranje za zatvorena rabotilnica
                "REG-010",
                "TEST-10",
                "Ivana Georgieva",
                "ivana@example.com",
                "C-01",
                2
        );

        assertThatThrownBy(() -> bookingService.register(request)) //proveruvame dali servisot frla isklucok
                .isInstanceOf(BookingFailure.class)
                .hasMessageContaining("WORKSHOP_CLOSED");

        assertThat(registrationRepository.findByReference("REG-010")) //proveruvame deka ne e zacuvana registracija
                .isEmpty();
    }

    @Test
    void shouldThrowExceptionWhenMemberIsNotEligible() {
        Workshop workshop = workshopRepository.saveAndFlush( //kreirame i zacuvuvame otvorena rabotilnica
                new Workshop("TEST-11", "Java Testing", true)
        );

        when(membershipGateway.isEligible("C-02")).thenReturn(false); //mock-ot vrakja false za clenot C-02

        BookingRequest request = new BookingRequest( //kreirame baranje za registracija
                "REG-011",
                "TEST-11",
                "Ivana Georgieva",
                "ivana@example.com",
                "C-02",
                2
        );

        assertThatThrownBy(() -> bookingService.register(request)) //proveruvame dali servisot frla isklucok
                .isInstanceOf(BookingFailure.class)
                .hasMessageContaining("MEMBER_INELIGIBLE");

        assertThat(registrationRepository.findByReference("REG-011")) //proveruvame deka ne e zacuvana registracija
                .isEmpty();
    }

    @Test
    void shouldNormalizeAttendeeAndEmailWhenRegistering() {
        workshopRepository.saveAndFlush( //kreirame i zacuvuvame otvorena rabotilnica
                new Workshop("TEST-12", "Java Testing", true)
        );

        when(membershipGateway.isEligible("C-01")).thenReturn(true); //mock-ot vrakja true za clenot C-01

        BookingRequest request = new BookingRequest( //kreirame baranje so prazni mesta i golemi bukvi vo email
                "REG-012",
                "TEST-12",
                "  Ivana Georgieva  ",
                "IVANA@EXAMPLE.COM",
                "C-01",
                2
        );

        bookingService.register(request); //ja povikuvame servisnata metoda

        Registration savedRegistration = registrationRepository.findByReference("REG-012").orElseThrow(); //ja zemame zacuvanata registracija od bazata

        assertThat(savedRegistration.getAttendee()).isEqualTo("Ivana Georgieva"); //proveruvame dali praznite mesta se otstraneti
        assertThat(savedRegistration.getEmail()).isEqualTo("ivana@example.com"); //proveruvame dali email-ot e pretvoren vo mali bukvi
    }

    @Test
    void shouldRegisterMultipleAttendeesSuccessfully() {
        workshopRepository.saveAndFlush( //kreirame i zacuvuvame otvorena rabotilnica
                new Workshop("TEST-14", "Java Testing", true)
        );

        when(membershipGateway.isEligible("C-01")).thenReturn(true); //mock-ot vrakja true za clenot C-01

        List<BookingRequest> requests = List.of( //kreirame lista so dve baranja za registracija
                new BookingRequest("REG-014", "TEST-14", "Ivana Georgieva", "ivana@example.com", "C-01", 2),
                new BookingRequest("REG-015", "TEST-14", "Ana Petrova", "ana@example.com", "C-01", 1)
        );

        List<RegistrationView> result = bookingService.registerBatch(requests); //ja povikuvame metodata za grupna registracija

        assertThat(result).hasSize(2); //proveruvame dali se vrateni dve registracii
        assertThat(result.get(0).reference()).isEqualTo("REG-014"); //proveruvame ja prvata registracija
        assertThat(result.get(1).reference()).isEqualTo("REG-015"); //proveruvame ja vtorata registracija

        assertThat(registrationRepository.findAll()).hasSize(2); //proveruvame dali dvete registracii se zacuvani vo bazata
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void shouldRollbackAllRegistrationsWhenOneFails() {
        workshopRepository.saveAndFlush( //kreirame i zacuvuvame otvorena rabotilnica
                new Workshop("TEST-15", "Java Testing", true)
        );

        workshopRepository.saveAndFlush( //kreirame i zacuvuvame zatvorena rabotilnica
                new Workshop("TEST-16", "Spring Testing", false)
        );

        when(membershipGateway.isEligible("C-01")).thenReturn(true); //mock-ot vrakja true za clenot C-01

        List<BookingRequest> requests = List.of( //kreirame dve baranja, pri sto vtoroto treba da ne uspee
                new BookingRequest("REG-016", "TEST-15", "Ivana Georgieva", "ivana@example.com", "C-01", 2),
                new BookingRequest("REG-017", "TEST-16", "Ana Petrova", "ana@example.com", "C-01", 1)
        );

        assertThatThrownBy(() -> bookingService.registerBatch(requests)) //proveruvame dali grupnata registracija frla isklucok
                .isInstanceOf(BookingFailure.class)
                .hasMessageContaining("WORKSHOP_CLOSED");

        assertThat(registrationRepository.findByReference("REG-016")) //proveruvame deka prvata registracija e ponistena
                .isEmpty();

        assertThat(registrationRepository.findByReference("REG-017")) //proveruvame deka vtorata registracija ne e zacuvana
                .isEmpty();
    }
}