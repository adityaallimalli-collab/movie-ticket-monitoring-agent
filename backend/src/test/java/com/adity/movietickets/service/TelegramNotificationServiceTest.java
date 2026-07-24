package com.adity.movietickets.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.adity.movietickets.entity.MovieTracking;
import com.adity.movietickets.entity.NotificationLog;
import com.adity.movietickets.enums.NotificationChannel;
import com.adity.movietickets.enums.NotificationStatus;
import com.adity.movietickets.repository.NotificationLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.client.RestClientTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

@RestClientTest(
        value = TelegramNotificationService.class,
        properties = {
                "app.telegram.bot-token=test-token",
                "app.telegram.chat-id=test-chat-id"
        }
)
class TelegramNotificationServiceTest {

    @Autowired
    private TelegramNotificationService service;

    @Autowired
    private MockRestServiceServer server;

    @MockBean
    private NotificationLogRepository notificationLogRepository;

    private MovieTracking tracking;

    @BeforeEach
    void setUp() {
        tracking = new MovieTracking();
        tracking.setMovieName("Coolie");
        tracking.setLocation("Vijayawada");
    }

    @Test
    void sendNotification_Success() {
        String expectedUrl = "https://api.telegram.org/bottest-token/sendMessage";
        String expectedBody = "{\"chat_id\":\"test-chat-id\",\"text\":\"Hello World\",\"parse_mode\":\"HTML\"}";

        server.expect(requestTo(expectedUrl))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(content().json(expectedBody))
                .andRespond(withSuccess("{\"ok\":true}", MediaType.APPLICATION_JSON));

        service.sendNotification(tracking, "Hello World");

        server.verify();

        ArgumentCaptor<NotificationLog> logCaptor = ArgumentCaptor.forClass(NotificationLog.class);
        verify(notificationLogRepository).save(logCaptor.capture());

        NotificationLog savedLog = logCaptor.getValue();
        assertEquals(tracking, savedLog.getTracking());
        assertEquals("Hello World", savedLog.getMessage());
        assertEquals(NotificationChannel.TELEGRAM, savedLog.getChannel());
        assertEquals(NotificationStatus.SENT, savedLog.getStatus());
    }

    @Test
    void sendNotification_Failure_ApiError() {
        String expectedUrl = "https://api.telegram.org/bottest-token/sendMessage";

        server.expect(requestTo(expectedUrl))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withServerError());

        service.sendNotification(tracking, "Hello World");

        server.verify();

        ArgumentCaptor<NotificationLog> logCaptor = ArgumentCaptor.forClass(NotificationLog.class);
        verify(notificationLogRepository).save(logCaptor.capture());

        NotificationLog savedLog = logCaptor.getValue();
        assertEquals(NotificationStatus.FAILED, savedLog.getStatus());
    }

    @Test
    void sendNotification_Failure_MissingConfig() {
        // Manually construct service with blank configs to bypass autowiring properties
        TelegramNotificationService customService = new TelegramNotificationService(
                notificationLogRepository,
                RestClient.builder(),
                "",
                ""
        );

        customService.sendNotification(tracking, "Hello World");

        ArgumentCaptor<NotificationLog> logCaptor = ArgumentCaptor.forClass(NotificationLog.class);
        verify(notificationLogRepository).save(logCaptor.capture());

        NotificationLog savedLog = logCaptor.getValue();
        assertEquals(NotificationStatus.FAILED, savedLog.getStatus());
    }
}
