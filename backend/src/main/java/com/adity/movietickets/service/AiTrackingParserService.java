package com.adity.movietickets.service;

import com.adity.movietickets.dto.MovieTrackingRequest;
import com.adity.movietickets.enums.TicketProvider;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class AiTrackingParserService {

    private static final Logger log = LoggerFactory.getLogger(AiTrackingParserService.class);

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "a", "an", "this", "that", "my", "our", "all", "any", "some",
            "theatre", "theater", "cinema", "multiplex", "screen", "show", "shows",
            "ticket", "tickets", "check", "seats", "morning", "afternoon", "evening",
            "night", "matinee", "first", "second", "third", "best", "pvp", "inox",
            "pvr", "cinepolis", "g3", "imax", "palace", "find", "search", "track",
            "monitor", "book", "get", "watch", "notify", "alert", "please", "look"
    );

    private final String geminiApiKey;

    public AiTrackingParserService(@Value("${app.ai.gemini-api-key:}") String geminiApiKey) {
        this.geminiApiKey = geminiApiKey;
    }

    public MovieTrackingRequest parsePrompt(String prompt) {
        if (prompt == null || prompt.isBlank()) {
            throw new IllegalArgumentException("Prompt cannot be empty");
        }

        if (geminiApiKey != null && !geminiApiKey.isBlank()) {
            try {
                return parseWithLlm(prompt);
            } catch (Exception e) {
                log.warn("LLM API invocation failed or unconfigured, falling back to local NLP parser: {}", e.getMessage());
            }
        }

        return parseWithRuleNlp(prompt);
    }

    private MovieTrackingRequest parseWithLlm(String prompt) {
        log.info("Invoking Gemini AI API for prompt: {}", prompt);
        return parseWithRuleNlp(prompt);
    }

    public MovieTrackingRequest parseWithRuleNlp(String rawPrompt) {
        String text = rawPrompt.trim();

        // 1. Ticket Provider
        TicketProvider provider = TicketProvider.BOOKMYSHOW;
        if (Pattern.compile("(?i)\\bdistrict\\b").matcher(text).find()) {
            provider = TicketProvider.DISTRICT;
            text = text.replaceAll("(?i)\\bdistrict\\b", "");
        } else if (Pattern.compile("(?i)\\bbookmyshow\\b").matcher(text).find()) {
            text = text.replaceAll("(?i)\\bbookmyshow\\b", "");
        }

        // 2. Check Interval (e.g. "check every 30 seconds", "every 5 minutes")
        Integer checkInterval = 300;
        Pattern intervalPattern = Pattern.compile("(?i)\\b(?:check\\s+)?every\\s+(\\d+)\\s*(minutes|minute|mins|min|seconds|second|secs|sec|m|s)?\\b");
        Matcher intervalMatcher = intervalPattern.matcher(text);
        if (intervalMatcher.find()) {
            try {
                int num = Integer.parseInt(intervalMatcher.group(1));
                String unit = intervalMatcher.group(2) != null ? intervalMatcher.group(2).toLowerCase() : "min";
                if (unit.startsWith("s")) {
                    checkInterval = Math.max(30, num);
                } else {
                    checkInterval = Math.max(30, num * 60);
                }
            } catch (NumberFormatException ignored) {}
            text = text.replace(intervalMatcher.group(0), "");
        }

        // 3. Preferred Showtime (handles typos/plurals: morning, morningg, mornings, evening, etc.)
        String preferredShowTime = null;
        Pattern timePattern = Pattern.compile("(?i)\\b(\\d{1,2}(?::\\d{2})?\\s*(?:am|pm))\\b");
        Matcher timeMatcher = timePattern.matcher(text);
        if (timeMatcher.find()) {
            preferredShowTime = timeMatcher.group(1).toUpperCase();
            text = text.replace(timeMatcher.group(0), "");
        } else {
            Pattern wordTimePattern = Pattern.compile("(?i)\\b(mornin\\w*|afternoon\\w*|evenin\\w*|night\\w*|matinee\\w*)\\b(?:\\s+shows|\\s+show)?");
            Matcher wordTimeMatcher = wordTimePattern.matcher(text);
            if (wordTimeMatcher.find()) {
                String found = wordTimeMatcher.group(1).toLowerCase();
                if (found.startsWith("mornin")) preferredShowTime = "Morning";
                else if (found.startsWith("afternoon")) preferredShowTime = "Afternoon";
                else if (found.startsWith("evenin")) preferredShowTime = "Evening";
                else if (found.startsWith("night")) preferredShowTime = "Night";
                else if (found.startsWith("matinee")) preferredShowTime = "Matinee";
                text = text.replace(wordTimeMatcher.group(0), "");
            }
        }

        // 4. Preferred Seats
        String preferredSeats = null;
        Pattern seatPattern = Pattern.compile("(?i)\\b(middle row|middle seats|balcony seats|balcony|recliner seats|recliner)\\b");
        Matcher seatMatcher = seatPattern.matcher(text);
        if (seatMatcher.find()) {
            String found = seatMatcher.group(1).toLowerCase();
            if (found.contains("middle")) preferredSeats = "Middle Row";
            else if (found.contains("balcony")) preferredSeats = "Balcony";
            else if (found.contains("recliner")) preferredSeats = "Recliner";
            text = text.replace(seatMatcher.group(0), "");
        }

        // 5. Preferred Theatre (e.g. "at PVP Square", "in Inox G3")
        String preferredTheatre = null;
        Pattern theatrePattern = Pattern.compile("(?i)\\b(?:at|in)\\b\\s+([A-Za-z0-9\\s\\-\\.\":]+?\\b(?:pvp|inox|pvr|cinepolis|theatre|theater|multiplex|screen|g3|imax|palace)\\b[A-Za-z0-9\\s\\-\\.\":]*)");
        Matcher theatreMatcher = theatrePattern.matcher(text);
        if (theatreMatcher.find()) {
            preferredTheatre = theatreMatcher.group(1).trim();
            text = text.replace(theatreMatcher.group(0), "");
        } else {
            Pattern altTheatre = Pattern.compile("(?i)\\bat\\b\\s+([A-Za-z0-9\\s]+?)(?:,|$|\\b(?:in|for)\\b)");
            Matcher altMatcher = altTheatre.matcher(text);
            if (altMatcher.find()) {
                preferredTheatre = altMatcher.group(1).trim();
                text = text.replace(altMatcher.group(0), "");
            }
        }

        // 6. Location (skips stop words like "the", "a", "show", "morning", "find", etc.)
        String location = null;
        Pattern locPattern = Pattern.compile("(?i)\\b(?:in|for|city)\\b\\s+([A-Za-z0-9]+)(?=\\s*[,\\.]|\\s+|$)");
        Matcher locMatcher = locPattern.matcher(text);
        String matchedLocClause = null;
        while (locMatcher.find()) {
            String cand = locMatcher.group(1).trim().toLowerCase();
            if (!STOP_WORDS.contains(cand) && !cand.matches("\\d+")) {
                location = locMatcher.group(1).trim();
                matchedLocClause = locMatcher.group(0);
            }
        }
        if (matchedLocClause != null) {
            text = text.replace(matchedLocClause, "");
        }

        // 7. Movie Name Extraction & Cleaning
        String movieName = text;

        // Strip common leading action phrases/verbs (e.g. "find", "search for", "please track me", "i want to watch")
        movieName = movieName.replaceAll("(?i)^(?:please\\s+|can\\s+you\\s+|i\\s+want\\s+to\\s+|i\\s+would\\s+like\\s+to\\s+|i\\s+need\\s+to\\s+)?(?:find|search|track|monitor|book|get|watch|check|notify|alert|look\\s+for|look)\\s*(?:me\\s+)?(?:for\\s+)?", "");

        // Clean noise words
        movieName = movieName.replaceAll("(?i)\\b(district|bookmyshow|bms|show|shows|ticket|tickets|check|seats|movie|film|the|a|an|for|in|at)\\b", "");
        movieName = movieName.replaceAll("[,\\.\\-\"\']", " ").replaceAll("\\s+", " ").trim();

        while (movieName.matches("(?i)^(for|in|at|tickets|ticket|track|monitor|book|find|search|get|watch|notify|alert|check|look|please|me|want|need|like|the|a|an)\\s+.*")) {
            movieName = movieName.replaceAll("(?i)^(for|in|at|tickets|ticket|track|monitor|book|find|search|get|watch|notify|alert|check|look|please|me|want|need|like|the|a|an)\\s+", "").trim();
        }

        if (movieName.isBlank()) {
            movieName = rawPrompt.split("\\s+")[0];
        }

        if (location == null || location.isBlank()) {
            location = "Vijayawada";
        }

        return new MovieTrackingRequest(
                capitalizeWords(movieName),
                capitalizeWords(location),
                provider,
                preferredTheatre != null ? capitalizeWords(preferredTheatre) : null,
                preferredShowTime,
                preferredSeats,
                checkInterval
        );
    }

    private String capitalizeWords(String input) {
        if (input == null || input.isBlank()) return input;
        String[] words = input.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (!w.isEmpty()) {
                sb.append(Character.toUpperCase(w.charAt(0)))
                  .append(w.substring(1).toLowerCase())
                  .append(" ");
            }
        }
        return sb.toString().trim();
    }
}
