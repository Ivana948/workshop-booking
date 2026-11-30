package mk.ukim.finki.testing.booking;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@ActiveProfiles("postgres")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BookingRepositoryIntegrationTest {

    @Autowired
    private WorkshopRepository workshopRepository;

    @Autowired
    private RegistrationRepository registrationRepository;

    @Test
    void shouldSaveAndFindWorkshop() { //kreirame nova rabotilnica so kod TEST-01 naslov i status deka e otvorena
        Workshop workshop = new Workshop(
                "TEST-01",
                "Java Integration Testing",
                true
        );

        Workshop saved = workshopRepository.saveAndFlush(workshop); //ja zacuvuvame rab vo bazata i so flush vednas gi izvrsuvame sql promenite

        assertThat(saved.getId()).isNotNull(); //proveruvame dali na zacuvanata rab i e dodaden id od bazata
        assertThat(workshopRepository.findByCode("TEST-01")) //proveruvame dali rab moze da se pronajde preku nejziniot kod
                .isPresent();
    }


    @Test
    void shouldReturnEmptyWhenWorkshopDoesNotExist() { //proveruvame dali prebaruvanjeto na nepostoecka rab vrakja prazen Optional
        assertThat(workshopRepository.findByCode("UNKNOWN-01"))
                .isEmpty();
    }


    @Test
    void shouldSaveAndFindRegistration() { //kreirame i zacuvuvame rab za koja kje napravime registracija
        Workshop workshop = workshopRepository.saveAndFlush(
                new Workshop("TEST-02", "Spring Boot Workshop", true)
        );

        Registration registration = new Registration( //kreirame registracija povrzana so zacuvanata rab
                "REG-001",
                "Ivana Georgieva",
                "ivana@example.com",
                "C-01",
                2,
                workshop
        );

        Registration saved = registrationRepository.saveAndFlush(registration); //ja zacuvuvame reg vo bazata

        assertThat(saved.getId()).isNotNull(); //proveruvame dali bazata dodelila id na reg

        assertThat(registrationRepository.findByReference("REG-001")) //proveruvame dali reg moze da se pronajde preku nejziniot reference
                .isPresent();

        assertThat(saved.getWorkshop().getCode()).isEqualTo("TEST-02"); //proveruvame dali reg e povrzana so tocnata rab
    }


    @Test
    void shouldNotAllowDuplicateWorkshopCode() { //kreirame i zacuvuvame rab so kod TEST-03
        workshopRepository.saveAndFlush(
                new Workshop("TEST-03", "First Workshop", true)
        );

        Workshop duplicate = new Workshop( //kreirame druga rab so istiot kod
                "TEST-03",
                "Second Workshop",
                true
        );

        assertThatThrownBy(() -> //proveruvame deka bazata ne dozvoluva dve rab so ist kod
                workshopRepository.saveAndFlush(duplicate)
        ).isInstanceOf(RuntimeException.class);
    }

    @Test
    void shouldNotAllowDuplicateRegistrationReference() { //proveruvame deka bazata ne dozvoluva dve reg so ist referenten broj
        Workshop workshop = workshopRepository.saveAndFlush(
                new Workshop("TEST-04", "Testing Workshop", true)
        );

        registrationRepository.saveAndFlush(
                new Registration(
                        "REG-002",
                        "First Attendee",
                        "first@example.com",
                        "C-01",
                        1,
                        workshop
                )
        );

        Registration duplicate = new Registration(
                "REG-002",
                "Second Attendee",
                "second@example.com",
                "C-02",
                2,
                workshop
        );

        assertThatThrownBy(() ->
                registrationRepository.saveAndFlush(duplicate)
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldNotAllowSameEmailForSameWorkshop() { //proveruvame deka ne moze da ima dve reg so ista email adresa za ista rab
        Workshop workshop = workshopRepository.saveAndFlush(
                new Workshop("TEST-05", "Java Workshop", true)
        );

        registrationRepository.saveAndFlush(
                new Registration(
                        "REG-003",
                        "First Attendee",
                        "same@example.com",
                        "C-01",
                        1,
                        workshop
                )
        );

        Registration duplicate = new Registration(
                "REG-004",
                "Second Attendee",
                "same@example.com",
                "C-02",
                2,
                workshop
        );

        assertThatThrownBy(() ->
                registrationRepository.saveAndFlush(duplicate)
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldAllowSameEmailForDifferentWorkshops() { //proveruvame deka ista email adresa moze da se koristi za reg na dve razlicni rab
        Workshop workshop1 = workshopRepository.saveAndFlush(
                new Workshop("TEST-06", "Java Workshop", true)
        );

        Workshop workshop2 = workshopRepository.saveAndFlush(
                new Workshop("TEST-07", "Spring Workshop", true)
        );

        Registration registration1 = registrationRepository.saveAndFlush(
                new Registration(
                        "REG-005",
                        "First Attendee",
                        "same@example.com",
                        "C-01",
                        1,
                        workshop1
                )
        );

        Registration registration2 = registrationRepository.saveAndFlush(
                new Registration(
                        "REG-006",
                        "Second Attendee",
                        "same@example.com",
                        "C-02",
                        2,
                        workshop2
                )
        );

        assertThat(registration1.getId()).isNotNull();
        assertThat(registration2.getId()).isNotNull();
        assertThat(registrationRepository.findByReference("REG-005")).isPresent();
        assertThat(registrationRepository.findByReference("REG-006")).isPresent();
    }
}
