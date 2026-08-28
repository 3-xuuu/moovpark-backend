package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Server-side identity guard for mobile parent requests. */
@Component
@RequiredArgsConstructor
public class AppIdentityGuard {

    private final ParentRepository parentRepository;
    private final StudentRepository studentRepository;

    public Parent requireParent(User user, Integer requestedParentId) {
        if (user == null) {
            throw new ForbiddenException("Authenticated parent is required.");
        }
        Parent parent = parentRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ForbiddenException("Only parents may access this resource."));
        if (requestedParentId != null && !parent.getId().equals(requestedParentId)) {
            throw new ForbiddenException("Parents may only access their own data.");
        }
        return parent;
    }

    public Student requireChild(Parent parent, Integer studentId) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ForbiddenException("Student is outside the caller's scope."));
        if (student.getParentId() == null || !student.getParentId().equals(parent.getId())) {
            throw new ForbiddenException("Parents may only access their own children.");
        }
        return student;
    }
}
