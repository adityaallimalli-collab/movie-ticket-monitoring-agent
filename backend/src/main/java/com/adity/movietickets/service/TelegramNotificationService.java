package com.adity.movietickets.service;

import com.adity.movietickets.entity.MovieTracking;
import com.adity.movietickets.entity.NotificationLog;
import com.adity.movietickets.enums.NotificationChannel;
import com.adity.movietickets.enums.NotificationStatus;
import com.adity.movietickets.repository.NotificationLogRepository;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Service
public class TelegramNotificationService {

    private static final Logger log = LoggerFactory.getLogger(TelegramNotificationService.class);
    private static final String TELEGRAM_API_URL = "https://api.telegram.org/bot%s/sendMessage";

    private final NotificationLogRepository notificationLogRepository;
    private final RestClient restClient;
    private final String botToken;
    private final String chatId;

    public TelegramNotificationService(
            NotificationLogRepository notificationLogRepository,
            RestClient.Builder restClientBuilder,
            @Value("${app.telegram.bot-token:}") String botToken,
            @Value("${app.telegram.chat-id:}") String chatId
    ) {
        this.notificationLogRepository = notificationLogRepository;
        this.restClient = restClientBuilder.build();
        this.botToken = botToken;
        this.chatId = chatId;
    }

    @Transactional
    public void sendNotification(MovieTracking tracking, String messageText) {
        String userChatId = chatId;
        if (tracking.getUser() != null && tracking.getUser().getTelegramChatId() != null && !tracking.getUser().getTelegramChatId().isBlank()) {
            userChatId = tracking.getUser().getTelegramChatId();
        }

        if (botToken == null || botToken.isBlank() || userChatId == null || userChatId.isBlank()) {
            log.error("Telegram bot token or chat ID is not configured. Notification not sent.");
            saveLog(tracking, messageText, NotificationStatus.FAILED);
            return;
        }

        String url = String.format(TELEGRAM_API_URL, botToken);
        Map<String, Object> payload = Map.of(
                "chat_id", userChatId,
                "text", messageText,
                "parse_mode", "HTML"
        );

        try {
            log.info("Sending Telegram notification for movie: {}", tracking.getMovieName());
            restClient.post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();

            saveLog(tracking, messageText, NotificationStatus.SENT);
            log.info("Telegram notification sent successfully for movie: {}", tracking.getMovieName());
        } catch (RestClientException e) {
            log.error("Failed to send Telegram notification: {}", e.getMessage(), e);
            saveLog(tracking, messageText, NotificationStatus.FAILED);
        }
    }

    private void saveLog(MovieTracking tracking, String messageText, NotificationStatus status) {
        NotificationLog notificationLog = new NotificationLog();
        notificationLog.setTracking(tracking);
        notificationLog.setMessage(messageText);
        notificationLog.setChannel(NotificationChannel.TELEGRAM);
        notificationLog.setStatus(status);
        notificationLogRepository.save(notificationLog);
    }
}
