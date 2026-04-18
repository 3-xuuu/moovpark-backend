package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.ComplexShowcaseRequests.CreateEventRequest;
import com.moovpark.moovparkbackend.dto.request.ComplexShowcaseRequests.ReorderRequest;
import com.moovpark.moovparkbackend.dto.request.ComplexShowcaseRequests.UpdateEventRequest;
import com.moovpark.moovparkbackend.dto.response.TenantResponses.AdminComplexEventResponse;

import java.util.List;

/**
 * ComplexEventService — CRUD showcase events cho Complex admin.
 */
public interface ComplexEventService {

    List<AdminComplexEventResponse> listByAuthUser(Integer authUserId);

    AdminComplexEventResponse create(Integer authUserId, CreateEventRequest req);

    AdminComplexEventResponse update(Integer authUserId, Integer id, UpdateEventRequest req);

    void delete(Integer authUserId, Integer id);

    void reorder(Integer authUserId, ReorderRequest req);
}
