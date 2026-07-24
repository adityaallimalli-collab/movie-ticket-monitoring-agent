package com.adity.movietickets.service;

import com.adity.movietickets.dto.MovieTrackingRequest;
import com.adity.movietickets.enums.TicketProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AiTrackingParserServiceTest {

    private AiTrackingParserService parserService;

    @BeforeEach
    void setUp() {
        parserService = new AiTrackingParserService("");
    }

    @Test
    void parsePrompt_WithFullNaturalLanguage_ExtractsAllFields() {
        String prompt = "Track Coolie in Vijayawada, evening show at PVP Square, check every 5 minutes";
        MovieTrackingRequest request = parserService.parsePrompt(prompt);

        assertNotNull(request);
        assertEquals("Coolie", request.movieName());
        assertEquals("Vijayawada", request.location());
        assertEquals("Pvp Square", request.preferredTheatre());
        assertEquals("Evening", request.preferredShowTime());
        assertEquals(300, request.checkIntervalSeconds());
        assertEquals(TicketProvider.BOOKMYSHOW, request.ticketProvider());
    }

    @Test
    void parsePrompt_WithLeninPrompt_ExtractsLeninAndVijayawada() {
        String prompt = "Monitor Lenin for Vijayawada, evening shows at PVP Square, check every 30 seconds.";
        MovieTrackingRequest request = parserService.parsePrompt(prompt);

        assertNotNull(request);
        assertEquals("Lenin", request.movieName());
        assertEquals("Vijayawada", request.location());
        assertEquals("Pvp Square", request.preferredTheatre());
        assertEquals("Evening", request.preferredShowTime());
        assertEquals(30, request.checkIntervalSeconds());
        assertEquals(TicketProvider.BOOKMYSHOW, request.ticketProvider());
    }

    @Test
    void parsePrompt_WithOdessyPrompt_ExtractsOdessyAndTanuku() {
        String prompt = "Monitor Odessy in Tanuku for the morning show";
        MovieTrackingRequest request = parserService.parsePrompt(prompt);

        assertNotNull(request);
        assertEquals("Odessy", request.movieName());
        assertEquals("Tanuku", request.location());
        assertEquals("Morning", request.preferredShowTime());
        assertEquals(TicketProvider.BOOKMYSHOW, request.ticketProvider());
    }

    @Test
    void parsePrompt_WithFindActionVerb_ExtractsOdessyAndHyderabad() {
        String prompt = "find Odessy in hyderabad";
        MovieTrackingRequest request = parserService.parsePrompt(prompt);

        assertNotNull(request);
        assertEquals("Odessy", request.movieName());
        assertEquals("Hyderabad", request.location());
        assertEquals(TicketProvider.BOOKMYSHOW, request.ticketProvider());
    }

    @Test
    void parsePrompt_WithPleaseSearchActionVerb_ExtractsMovieAndLocation() {
        String prompt = "please search for Pushpa 2 in vizag";
        MovieTrackingRequest request = parserService.parsePrompt(prompt);

        assertNotNull(request);
        assertEquals("Pushpa 2", request.movieName());
        assertEquals("Vizag", request.location());
    }

    @Test
    void parsePrompt_WithCustomIntervalAndDistrict_ExtractsCorrectly() {
        String prompt = "District tickets for Pushpa 2 for Vizag in Inox G3 check every 2 mins";
        MovieTrackingRequest request = parserService.parsePrompt(prompt);

        assertNotNull(request);
        assertEquals("Pushpa 2", request.movieName());
        assertEquals("Vizag", request.location());
        assertEquals("Inox G3", request.preferredTheatre());
        assertEquals(120, request.checkIntervalSeconds());
        assertEquals(TicketProvider.DISTRICT, request.ticketProvider());
    }

    @Test
    void parsePrompt_WithSpecificTimeAndSeatPreference() {
        String prompt = "BookMyShow tickets for Gladiator 2 in Hyderabad, 6:30 PM, balcony seats";
        MovieTrackingRequest request = parserService.parsePrompt(prompt);

        assertNotNull(request);
        assertEquals("Gladiator 2", request.movieName());
        assertEquals("Hyderabad", request.location());
        assertEquals("6:30 PM", request.preferredShowTime());
        assertEquals("Balcony", request.preferredSeats());
    }

    @Test
    void parsePrompt_WithEmptyPrompt_ThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> parserService.parsePrompt("   "));
    }
}
