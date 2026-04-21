package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.EventRequests.*;
import com.moovpark.moovparkbackend.models.Event;

import java.util.List;

public interface EventService {
    List<Event> getPartnerEvents(Integer partnerId);
    Event createEvent(Integer partnerId, CreateEventRequest request);
    Event updateEvent(Integer eventId, UpdateEventRequest request);
    void deleteEvent(Integer eventId);
    void toggleActive(Integer eventId);
}
