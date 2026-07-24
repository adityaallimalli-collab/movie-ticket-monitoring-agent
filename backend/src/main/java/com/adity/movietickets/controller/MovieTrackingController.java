package com.adity.movietickets.controller;

import com.adity.movietickets.dto.AiPromptRequest;
import com.adity.movietickets.dto.MovieTrackingRequest;
import com.adity.movietickets.dto.MovieTrackingResponse;
import com.adity.movietickets.service.MovieTrackingService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/trackings")
public class MovieTrackingController {

    private final MovieTrackingService movieTrackingService;

    public MovieTrackingController(MovieTrackingService movieTrackingService) {
        this.movieTrackingService = movieTrackingService;
    }

    @PostMapping
    ResponseEntity<MovieTrackingResponse> create(@Valid @RequestBody MovieTrackingRequest request) {
        MovieTrackingResponse response = movieTrackingService.create(request);
        return ResponseEntity
                .created(URI.create("/api/trackings/" + response.id()))
                .body(response);
    }

    @PostMapping("/ai-parse")
    MovieTrackingRequest parseAiPrompt(@Valid @RequestBody AiPromptRequest promptRequest) {
        return movieTrackingService.parsePrompt(promptRequest);
    }

    @PostMapping("/ai-create")
    ResponseEntity<MovieTrackingResponse> createFromAiPrompt(@Valid @RequestBody AiPromptRequest promptRequest) {
        MovieTrackingResponse response = movieTrackingService.createFromPrompt(promptRequest);
        return ResponseEntity
                .created(URI.create("/api/trackings/" + response.id()))
                .body(response);
    }

    @GetMapping
    List<MovieTrackingResponse> findAll() {
        return movieTrackingService.findAll();
    }

    @GetMapping("/{id}")
    MovieTrackingResponse findById(@PathVariable Long id) {
        return movieTrackingService.findById(id);
    }

    @PutMapping("/{id}")
    MovieTrackingResponse update(@PathVariable Long id, @Valid @RequestBody MovieTrackingRequest request) {
        return movieTrackingService.update(id, request);
    }

    @PatchMapping("/{id}/pause")
    MovieTrackingResponse pause(@PathVariable Long id) {
        return movieTrackingService.pause(id);
    }

    @PatchMapping("/{id}/resume")
    MovieTrackingResponse resume(@PathVariable Long id) {
        return movieTrackingService.resume(id);
    }

    @PatchMapping("/{id}/cancel")
    MovieTrackingResponse cancel(@PathVariable Long id) {
        return movieTrackingService.cancel(id);
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@PathVariable Long id) {
        movieTrackingService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
