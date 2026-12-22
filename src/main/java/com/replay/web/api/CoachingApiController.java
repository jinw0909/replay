package com.replay.web.api;

import com.replay.domain.coaching.dto.CoachingDtos.*;
import com.replay.domain.coaching.service.CoachingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/me/coaching")
public class CoachingApiController {

    private final CoachingService coachingService;

    @GetMapping
    public MyCoachingResponse getMyCoaching(
            Principal principal
    ) {
        return coachingService.getMyCoaching(
                principal.getName()
        );
    }

    @PostMapping("/requests")
    @ResponseStatus(HttpStatus.CREATED)
    public RequestResponse request(
            Principal principal,
            @Valid @RequestBody CreateRequest request
    ) {
        return coachingService.request(
                principal.getName(),
                request
        );
    }

    @GetMapping("/requests/received")
    public List<RequestResponse> getReceived(
            Principal principal
    ) {
        return coachingService.getReceived(
                principal.getName()
        );
    }

    @GetMapping("/requests/sent")
    public List<RequestResponse> getSent(
            Principal principal
    ) {
        return coachingService.getSent(
                principal.getName()
        );
    }

    @GetMapping("/requests/pending-count")
    public CountResponse getPendingCount(
            Principal principal
    ) {
        return coachingService.getPendingCount(
                principal.getName()
        );
    }

    @PostMapping("/requests/{requestId}/accept")
    public RequestResponse accept(
            Principal principal,
            @PathVariable("requestId") Long requestId
    ) {
        return coachingService.accept(
                principal.getName(),
                requestId
        );
    }

    @PostMapping("/requests/{requestId}/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reject(
            Principal principal,
            @PathVariable("requestId") Long requestId
    ) {
        coachingService.reject(
                principal.getName(),
                requestId
        );
    }

    @DeleteMapping("/requests/{requestId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(
            Principal principal,
            @PathVariable("requestId") Long requestId
    ) {
        coachingService.cancel(
                principal.getName(),
                requestId
        );
    }

    @DeleteMapping("/{relationshipId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void end(
            Principal principal,
            @PathVariable("relationshipId") Long relationshipId
    ) {
        coachingService.end(
                principal.getName(),
                relationshipId
        );
    }
}
