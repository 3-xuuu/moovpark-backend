package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AppIdentityGuardTest {

    private ParentRepository parentRepository;
    private StudentRepository studentRepository;
    private AppIdentityGuard guard;

    @BeforeEach
    void setUp() {
        parentRepository = mock(ParentRepository.class);
        studentRepository = mock(StudentRepository.class);
        guard = new AppIdentityGuard(parentRepository, studentRepository);
    }

    @Test
    void rejectsClientSuppliedParentIdThatDoesNotMatchPrincipal() {
        User user = User.builder().id(7).build();
        Parent parent = Parent.builder().id(11).userId(7).build();
        when(parentRepository.findByUserId(7)).thenReturn(Optional.of(parent));

        assertThrows(ForbiddenException.class, () -> guard.requireParent(user, 99));
    }

    @Test
    void acceptsOnlyAStudentOwnedByTheAuthenticatedParent() {
        Parent parent = Parent.builder().id(11).build();
        Student ownChild = Student.builder().id(21).parentId(11).build();
        Student otherChild = Student.builder().id(22).parentId(12).build();
        when(studentRepository.findById(21)).thenReturn(Optional.of(ownChild));
        when(studentRepository.findById(22)).thenReturn(Optional.of(otherChild));

        assertEquals(ownChild, guard.requireChild(parent, 21));
        assertThrows(ForbiddenException.class, () -> guard.requireChild(parent, 22));
    }
}
