package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Server-side identity guard for mobile parent requests.
 *
 * <p>Từ 21/09/2026 chỉ là lớp mỏng trên {@link CallerContextService} (persona PARENT):
 * quyền của phụ huynh đi qua đứa con, không qua tenant. Giữ chữ ký cũ cho các controller
 * app đang gọi; sẽ gỡ khi các controller đó chuyển thẳng sang {@code CallerContext} (Lô 5).</p>
 */
@Component
@RequiredArgsConstructor
public class AppIdentityGuard {

    private final CallerContextService callerContextService;
    private final ParentRepository parentRepository;

    public Parent requireParent(User user, Integer requestedParentId) {
        if (user == null) {
            throw new ForbiddenException("Authenticated parent is required.");
        }
        CallerContext ctx = callerContextService.resolve(user);
        Integer parentId = callerContextService.requireParent(ctx, requestedParentId);
        return parentRepository.findById(parentId)
                .orElseThrow(() -> new ForbiddenException("Only parents may access this resource."));
    }

    public Student requireChild(Parent parent, Integer studentId) {
        CallerContext ctx = new CallerContext(CallerContext.Persona.PARENT, null, null, false,
                null, null, false, null, null, null, null, parent.getId(), null);
        return callerContextService.requireChild(ctx, studentId);
    }
}
